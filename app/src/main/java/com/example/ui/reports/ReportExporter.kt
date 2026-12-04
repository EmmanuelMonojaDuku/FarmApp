package com.example.ui.reports

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class ExportFormat(val label: String, val extension: String, val mime: String) {
    CSV("CSV", "csv", "text/csv"),
    EXCEL("Excel", "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
    PDF("PDF", "pdf", "application/pdf")
}

object ReportFormats {
    private val NUMBER = Regex("^-?\\d+(\\.\\d+)?$")

    private fun grid(t: ReportTable): List<List<String>> =
        buildList {
            add(listOf(t.title)); add(listOf(t.subtitle)); add(emptyList())
            t.summary.forEach { add(listOf(it.first, it.second)) }
            if (t.summary.isNotEmpty()) add(emptyList())
            add(t.headers); addAll(t.rows)
        }

    fun csv(t: ReportTable): String {
        fun cell(s: String): String {
            // Neutralise spreadsheet formula injection, then quote per RFC 4180.
            val safe = if (s.isNotEmpty() && s[0] in "=+-@\t\r" && s.toDoubleOrNull() == null) "'$s" else s
            return if (safe.any { it in ",\"\n\r" }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
        }
        return grid(t).joinToString("\r\n") { row -> row.joinToString(",", transform = ::cell) } + "\r\n"
    }

    private fun xmlEscape(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        .filter { it.code >= 32 || it == '\n' || it == '\t' }

    private fun colName(i: Int): String { var n = i; var s = ""; do { s = ('A' + n % 26) + s; n = n / 26 - 1 } while (n >= 0); return s }

    /** Minimal valid .xlsx (single sheet, inline strings; numeric-looking cells stored as numbers). */
    fun xlsx(t: ReportTable): ByteArray {
        val sheet = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        grid(t).forEachIndexed { r, row ->
            sheet.append("<row r=\"${r + 1}\">")
            row.forEachIndexed { c, v ->
                val ref = "${colName(c)}${r + 1}"
                val plain = v.replace(",", "")
                val isNumber = NUMBER.matches(plain) && !(plain.length > 1 && plain.startsWith("0") && !plain.startsWith("0."))
                if (isNumber) sheet.append("<c r=\"$ref\"><v>$plain</v></c>")
                else sheet.append("<c r=\"$ref\" t=\"inlineStr\"><is><t xml:space=\"preserve\">${xmlEscape(v)}</t></is></c>")
            }
            sheet.append("</row>")
        }
        sheet.append("</sheetData></worksheet>")
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            fun put(name: String, body: String) { z.putNextEntry(ZipEntry(name)); z.write(body.toByteArray(Charsets.UTF_8)); z.closeEntry() }
            put("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/></Types>""")
            put("_rels/.rels", """<?xml version="1.0" encoding="UTF-8"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
            put("xl/workbook.xml", """<?xml version="1.0" encoding="UTF-8"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Report" sheetId="1" r:id="rId1"/></sheets></workbook>""")
            put("xl/_rels/workbook.xml.rels", """<?xml version="1.0" encoding="UTF-8"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/></Relationships>""")
            put("xl/worksheets/sheet1.xml", sheet.toString())
        }
        return out.toByteArray()
    }

    /** Simple paginated A4 table PDF using the platform PdfDocument. */
    fun pdf(t: ReportTable): ByteArray {
        val doc = PdfDocument()
        val w = 595; val h = 842; val margin = 36f
        val body = Paint().apply { textSize = 8f }
        val bold = Paint(body).apply { typeface = Typeface.DEFAULT_BOLD }
        val title = Paint().apply { textSize = 15f; typeface = Typeface.DEFAULT_BOLD }
        val cols = t.headers.size.coerceAtLeast(1)
        val colW = (w - 2 * margin) / cols
        fun fit(s: String, p: Paint): String {
            var x = s.replace('\n', ' ')
            while (x.length > 1 && p.measureText(x) > colW - 4) x = x.dropLast(1)
            return if (x.length < s.length) x.dropLast(1) + "…" else x
        }
        var pageNo = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, pageNo).create())
        var canvas = page.canvas
        var y = margin + 14
        canvas.drawText(t.title, margin, y, title); y += 16
        canvas.drawText(t.subtitle, margin, y, body); y += 16
        t.summary.forEach { (k, v) -> canvas.drawText("$k: $v", margin, y, bold); y += 12 }
        y += 8
        fun header() { t.headers.forEachIndexed { i, hd -> canvas.drawText(fit(hd, bold), margin + i * colW, y, bold) }; y += 12 }
        header()
        t.rows.forEach { row ->
            if (y > h - margin) {
                doc.finishPage(page); pageNo++
                page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, pageNo).create()); canvas = page.canvas
                y = margin + 10; header()
            }
            row.forEachIndexed { i, c -> canvas.drawText(fit(c, body), margin + i * colW, y, body) }
            y += 11
        }
        doc.finishPage(page)
        val out = ByteArrayOutputStream(); doc.writeTo(out); doc.close()
        return out.toByteArray()
    }

    fun bytes(t: ReportTable, format: ExportFormat): ByteArray = when (format) {
        ExportFormat.CSV -> ("﻿" + csv(t)).toByteArray(Charsets.UTF_8)
        ExportFormat.EXCEL -> xlsx(t)
        ExportFormat.PDF -> pdf(t)
    }
}

object ReportSharer {
    /** Writes the export to app cache and opens the system share sheet via FileProvider. */
    fun share(context: Context, table: ReportTable, format: ExportFormat) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = table.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
        val file = File(dir, "shambahub_${safeName}.${format.extension}")
        file.writeBytes(ReportFormats.bytes(table, format))
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = format.mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, table.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Export ${table.title}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
