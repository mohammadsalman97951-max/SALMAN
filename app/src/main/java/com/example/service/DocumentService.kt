package com.example.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

data class LoadedDocumentInfo(
    val displayName: String,
    val isPdf: Boolean,
    val textContent: String = "",
    val pdfPagePreview: Bitmap? = null,
    val pageCount: Int = 0
)

class DocumentService(private val context: Context) {

    suspend fun readDocumentFromUri(uri: Uri): LoadedDocumentInfo = withContext(Dispatchers.IO) {
        val fileName = getDisplayName(uri)
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
        val isPdf = mime.contains("pdf") || fileName.lowercase().endsWith(".pdf")

        if (isPdf) {
            var pageCount = 0
            var firstPageBitmap: Bitmap? = null
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    pageCount = renderer.pageCount
                    if (pageCount > 0) {
                        renderer.openPage(0).use { page ->
                            val targetW = minOf(page.width * 2, 1080)
                            val scale = targetW.toFloat() / page.width.coerceAtLeast(1)
                            val targetH = (page.height * scale).toInt().coerceAtLeast(1)
                            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            firstPageBitmap = bmp
                        }
                    }
                }
            }
            LoadedDocumentInfo(
                displayName = fileName,
                isPdf = true,
                pdfPagePreview = firstPageBitmap,
                pageCount = pageCount
            )
        } else {
            val content = StringBuilder()
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BufferedReader(InputStreamReader(stream)).use { reader ->
                    var line = reader.readLine()
                    var count = 0
                    while (line != null && count < 400 && content.length < 24_000) {
                        content.appendLine(line)
                        line = reader.readLine()
                        count++
                    }
                }
            }
            LoadedDocumentInfo(
                displayName = fileName,
                isPdf = false,
                textContent = content.toString()
            )
        }
    }

    suspend fun writeTextToUri(uri: Uri, content: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            true
        }.getOrDefault(false)
    }

    suspend fun writePdfToUri(uri: Uri, title: String, bodyText: String): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                val pdfDoc = PdfDocument()
                val pageWidth = 595 // A4 width in points
                val pageHeight = 842 // A4 height in points
                val margin = 42f
                val maxWidth = pageWidth - margin * 2

                val titlePaint = Paint().apply {
                    color = Color.BLACK
                    textSize = 18f
                    isFakeBoldText = true
                    isAntiAlias = true
                }
                val bodyPaint = Paint().apply {
                    color = Color.DKGRAY
                    textSize = 11.5f
                    isAntiAlias = true
                }

                val lines = wrapText(bodyText, bodyPaint, maxWidth)
                var lineIndex = 0
                var pageNumber = 1

                while (lineIndex < lines.size || pageNumber == 1) {
                    val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                    val page = pdfDoc.startPage(pageInfo)
                    val canvas = page.canvas
                    var y = margin + 20f

                    if (pageNumber == 1 && title.isNotBlank()) {
                        canvas.drawText(title.take(65), margin, y, titlePaint)
                        y += 28f
                    }

                    while (lineIndex < lines.size && y < pageHeight - margin) {
                        canvas.drawText(lines[lineIndex], margin, y, bodyPaint)
                        y += 17f
                        lineIndex++
                    }
                    pdfDoc.finishPage(page)
                    pageNumber++
                    if (lineIndex >= lines.size) break
                }

                context.contentResolver.openOutputStream(uri)?.use { out ->
                    pdfDoc.writeTo(out)
                    out.flush()
                }
                pdfDoc.close()
                true
            }.getOrDefault(false)
        }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val result = mutableListOf<String>()
        text.lines().forEach { paragraph ->
            if (paragraph.isBlank()) {
                result.add("")
            } else {
                val words = paragraph.split(" ")
                var currentLine = StringBuilder()
                for (word in words) {
                    val candidate = if (currentLine.isEmpty()) word else "$currentLine $word"
                    if (paint.measureText(candidate) <= maxWidth) {
                        currentLine = StringBuilder(candidate)
                    } else {
                        if (currentLine.isNotEmpty()) result.add(currentLine.toString())
                        currentLine = StringBuilder(word)
                    }
                }
                if (currentLine.isNotEmpty()) result.add(currentLine.toString())
            }
        }
        return result
    }

    private fun getDisplayName(uri: Uri): String {
        var name = "document"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                name = cursor.getString(idx) ?: "document"
            }
        }
        return name
    }
}
