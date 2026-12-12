package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.math.min

object PdfManager {

    // Standard A4 dimensions in points (72 points per inch)
    const val A4_WIDTH_POINTS = 595
    const val A4_HEIGHT_POINTS = 842

    /**
     * Combines a list of enhanced page bitmaps into a multi-page A4 PDF file.
     */
    suspend fun createPdf(
        context: Context,
        pageBitmaps: List<Bitmap>,
        fileName: String
    ): File = withContext(Dispatchers.IO) {
        val sanitizedName = if (fileName.endsWith(".pdf", ignoreCase = true)) fileName else "$fileName.pdf"
        val outputDir = File(context.filesDir, "documents").apply { if (!exists()) mkdirs() }
        val outputFile = File(outputDir, sanitizedName)

        val document = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        try {
            for (index in pageBitmaps.indices) {
                val bitmap = pageBitmaps[index]
                val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH_POINTS, A4_HEIGHT_POINTS, index + 1).create()
                val page = document.startPage(pageInfo)
                val canvas: Canvas = page.canvas

                // Fill clean white background
                canvas.drawColor(android.graphics.Color.WHITE)

                val margin = 24f
                val availableW = A4_WIDTH_POINTS - 2 * margin
                val availableH = A4_HEIGHT_POINTS - 2 * margin

                // Fit bitmap within available A4 bounds keeping aspect ratio
                val scale = min(availableW / bitmap.width.toFloat(), availableH / bitmap.height.toFloat())
                val drawnW = bitmap.width * scale
                val drawnH = bitmap.height * scale

                val left = margin + (availableW - drawnW) / 2f
                val top = margin + (availableH - drawnH) / 2f
                val destRect = RectF(left, top, left + drawnW, top + drawnH)

                canvas.drawBitmap(bitmap, null, destRect, paint)

                document.finishPage(page)
            }

            FileOutputStream(outputFile).use { out ->
                document.writeTo(out)
            }
        } finally {
            document.close()
        }

        outputFile
    }

    /**
     * Renders pages of an existing PDF file into Bitmaps for live in-app preview.
     */
    suspend fun renderPdfPages(pdfFile: File, maxPages: Int = 10): List<Bitmap> = withContext(Dispatchers.IO) {
        val result = mutableListOf<Bitmap>()
        if (!pdfFile.exists() || pdfFile.length() == 0L) return@withContext result

        var fileDescriptor: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        try {
            fileDescriptor = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(fileDescriptor)
            val count = min(renderer.pageCount, maxPages)

            for (i in 0 until count) {
                val page = renderer.openPage(i)
                // Render at high preview resolution (1.5x A4)
                val previewWidth = (A4_WIDTH_POINTS * 1.5).toInt()
                val previewHeight = (A4_HEIGHT_POINTS * 1.5).toInt()

                val bitmap = Bitmap.createBitmap(previewWidth, previewHeight, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                canvas.drawColor(android.graphics.Color.WHITE)

                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                page.close()
                result.add(bitmap)
            }
        } catch (_: Exception) {
            // handle preview error gracefully
        } finally {
            renderer?.close()
            fileDescriptor?.close()
        }

        result
    }

    /**
     * Shares the PDF using Android Intent and FileProvider.
     */
    fun sharePdf(context: Context, pdfFile: File, title: String) {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, "Scanned with NoteScan AI: $title")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        context.startActivity(Intent.createChooser(shareIntent, "Share Document PDF"))
    }

    /**
     * Saves/downloads a copy of the PDF into the public device Downloads folder.
     */
    suspend fun exportPdfToDownloads(context: Context, pdfFile: File, displayName: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val fileName = if (displayName.endsWith(".pdf", ignoreCase = true)) displayName else "$displayName.pdf"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/NoteScan")
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        FileInputStream(pdfFile).use { input -> input.copyTo(out) }
                    }
                    return@withContext true
                }
            } else {
                val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                val targetDir = File(downloadsDir, "NoteScan").apply { if (!exists()) mkdirs() }
                val targetFile = File(targetDir, fileName)
                FileInputStream(pdfFile).use { input ->
                    FileOutputStream(targetFile).use { output -> input.copyTo(output) }
                }
                return@withContext true
            }
        } catch (_: Exception) {
            // fallback
        }
        false
    }
}
