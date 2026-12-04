package com.example.market

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.ByteArrayOutputStream

/** Shrinks phone photos before upload so listings load fast on mobile data and stay under the storage size limit. */
object ImageCompressor {
    const val MAX_EDGE = 1280
    const val MAX_BYTES = 800_000
    private const val START_QUALITY = 82
    private const val MIN_QUALITY = 50

    /** Power-of-two decode factor that keeps the longest side at or above [maxEdge]. */
    fun sampleSize(width: Int, height: Int, maxEdge: Int = MAX_EDGE): Int {
        var sample = 1
        var longest = maxOf(width, height)
        while (longest / 2 >= maxEdge) { longest /= 2; sample *= 2 }
        return sample
    }

    /** Final pixel size with the longest side capped at [maxEdge], never upscaling. */
    fun targetSize(width: Int, height: Int, maxEdge: Int = MAX_EDGE): Pair<Int, Int> {
        val longest = maxOf(width, height)
        if (longest <= maxEdge) return width to height
        val f = maxEdge.toDouble() / longest
        return maxOf(1, Math.round(width * f).toInt()) to maxOf(1, Math.round(height * f).toInt())
    }

    fun compress(resolver: ContentResolver, uri: Uri): Result<ByteArray> = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        (resolver.openInputStream(uri) ?: error("Could not open the photo")).use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "That file is not a readable image" }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight) }
        val decoded = (resolver.openInputStream(uri) ?: error("Could not open the photo")).use { BitmapFactory.decodeStream(it, null, opts) }
            ?: error("Could not decode the photo")
        val rotation = runCatching {
            resolver.openInputStream(uri)?.use {
                when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)
        encode(decoded, rotation)
    }

    fun encode(source: Bitmap, rotationDegrees: Float = 0f): ByteArray {
        val (w, h) = targetSize(source.width, source.height)
        var bmp = if (w != source.width || h != source.height) Bitmap.createScaledBitmap(source, w, h, true) else source
        if (rotationDegrees != 0f) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(rotationDegrees) }, true)
        var quality = START_QUALITY
        while (true) {
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, quality, out)
            val bytes = out.toByteArray()
            if (bytes.size <= MAX_BYTES || quality <= MIN_QUALITY) {
                if (bytes.size > MAX_BYTES) {
                    // Still too big at minimum quality: halve the pixel count once and retry.
                    bmp = Bitmap.createScaledBitmap(bmp, maxOf(1, bmp.width * 3 / 4), maxOf(1, bmp.height * 3 / 4), true)
                    quality = START_QUALITY
                    continue
                }
                return bytes
            }
            quality -= 8
        }
    }
}
