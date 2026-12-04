package com.example.market

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage

/** Thumbnails shown on a listing card; tapping one opens the full-screen viewer. */
@Composable
fun PhotoStrip(urls: List<String>, onOpen: (Int) -> Unit, modifier: Modifier = Modifier) {
    if (urls.isEmpty()) return
    LazyRow(modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        itemsIndexed(urls) { i, url ->
            AsyncImage(
                model = url, contentDescription = "Listing photo ${i + 1} of ${urls.size}", contentScale = ContentScale.Crop,
                modifier = Modifier.size(width = 120.dp, height = 90.dp).clip(RoundedCornerShape(8.dp)).clickable { onOpen(i) }
            )
        }
    }
}

/** Full-screen swipeable photo gallery. */
@Composable
fun PhotoViewer(urls: List<String>, startIndex: Int, onDismiss: () -> Unit) {
    if (urls.isEmpty()) return
    val pager = rememberPagerState(initialPage = startIndex.coerceIn(0, urls.lastIndex)) { urls.size }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.scrim) {
            Box(Modifier.fillMaxSize()) {
                HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                    AsyncImage(urls[page], "Listing photo ${page + 1} of ${urls.size}", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                }
                IconButton(onClick = onDismiss, Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                    Icon(Icons.Default.Close, "Close photos", tint = MaterialTheme.colorScheme.surface)
                }
                Text("${pager.currentPage + 1} / ${urls.size}", color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/**
 * Photo section of the listing form: already-uploaded photos ([kept]) plus freshly picked, compressed ones ([added]).
 * Picking is handed to [onPicked] as URIs so the view model can compress them off the main thread.
 */
@Composable
fun PhotoEditor(
    kept: List<String>, added: List<ByteArray>,
    onRemoveKept: (String) -> Unit, onRemoveAdded: (ByteArray) -> Unit,
    onPicked: (List<android.net.Uri>) -> Unit
) {
    val slots = MarketListing.MAX_PHOTOS - kept.size - added.size
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MarketListing.MAX_PHOTOS)) { uris ->
        if (uris.isNotEmpty()) onPicked(uris.take(slots.coerceAtLeast(0)))
    }
    Text("Photos (${kept.size + added.size}/${MarketListing.MAX_PHOTOS})", style = MaterialTheme.typography.labelMedium)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        itemsIndexed(kept) { i, url -> Thumb(url, "Photo ${i + 1}") { onRemoveKept(url) } }
        itemsIndexed(added) { i, bytes -> Thumb(bytes, "New photo ${i + 1}") { onRemoveAdded(bytes) } }
    }
    OutlinedButton(
        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        enabled = slots > 0
    ) {
        Icon(Icons.Default.AddPhotoAlternate, null); Spacer(Modifier.width(8.dp))
        Text(if (slots > 0) "Add photos" else "Photo limit reached")
    }
}

@Composable
private fun Thumb(model: Any, description: String, onRemove: () -> Unit) {
    Box(Modifier.size(84.dp)) {
        AsyncImage(model, description, Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
        IconButton(onClick = onRemove, Modifier.align(Alignment.TopEnd).size(28.dp)) {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)) {
                Icon(Icons.Default.Close, "Remove $description", Modifier.padding(4.dp))
            }
        }
    }
}
