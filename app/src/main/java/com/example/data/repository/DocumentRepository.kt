package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.data.local.AppDatabase
import com.example.data.model.DocumentEntity
import com.example.data.model.FolderEntity
import com.example.data.model.PageEntity
import com.example.engine.PdfManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class DocumentRepository(private val context: Context) {

    private val db = AppDatabase.getInstance(context)
    private val docDao = db.documentDao()
    private val pageDao = db.pageDao()
    private val folderDao = db.folderDao()

    fun getAllDocuments(): Flow<List<DocumentEntity>> = docDao.getAllDocuments()
    fun getDocumentsByFolder(folder: String): Flow<List<DocumentEntity>> = docDao.getDocumentsByFolder(folder)
    fun searchDocuments(query: String): Flow<List<DocumentEntity>> = docDao.searchDocuments(query)
    fun getAllFolders(): Flow<List<FolderEntity>> = folderDao.getAllFolders()
    fun getPagesForDocument(docId: Long): Flow<List<PageEntity>> = pageDao.getPagesForDocument(docId)

    suspend fun getDocumentById(id: Long): DocumentEntity? = docDao.getDocumentById(id)
    suspend fun getPagesList(docId: Long): List<PageEntity> = pageDao.getPagesListForDocument(docId)

    suspend fun addFolder(name: String, colorHex: String = "#2563EB") {
        folderDao.insertFolder(FolderEntity(name = name.trim(), colorHex = colorHex))
    }

    suspend fun saveBitmapToFile(bitmap: Bitmap, prefix: String = "scan"): String = withContext(Dispatchers.IO) {
        val scansDir = File(context.filesDir, "scans").apply { if (!exists()) mkdirs() }
        val file = File(scansDir, "${prefix}_${UUID.randomUUID()}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }
        file.absolutePath
    }

    suspend fun loadBitmapFromFile(path: String): Bitmap? = withContext(Dispatchers.IO) {
        val file = File(path)
        if (file.exists()) {
            BitmapFactory.decodeFile(file.absolutePath)
        } else {
            null
        }
    }

    /**
     * Saves a complete document with pages and creates its PDF.
     */
    suspend fun saveScannedDocument(
        title: String,
        folder: String,
        pages: List<Pair<Bitmap, Bitmap>> // Pair of (originalBitmap, enhancedBitmap)
    ): Long = withContext(Dispatchers.IO) {
        if (pages.isEmpty()) return@withContext 0L

        // Generate PDF
        val enhancedBitmaps = pages.map { it.second }
        val pdfFile = PdfManager.createPdf(context, enhancedBitmaps, title)

        // Save thumbnail from page 1
        val thumbPath = saveBitmapToFile(pages.first().second, "thumb")

        val docEntity = DocumentEntity(
            title = title,
            folder = folder,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            pageCount = pages.size,
            thumbnailPath = thumbPath,
            pdfPath = pdfFile.absolutePath,
            fileSizeBytes = pdfFile.length()
        )

        val docId = docDao.insertDocument(docEntity)

        // Save pages
        val pageEntities = mutableListOf<PageEntity>()
        pages.forEachIndexed { index, (orig, enh) ->
            val origPath = saveBitmapToFile(orig, "orig_p${index + 1}")
            val enhPath = if (orig === enh) origPath else saveBitmapToFile(enh, "enh_p${index + 1}")

            pageEntities.add(
                PageEntity(
                    documentId = docId,
                    pageIndex = index,
                    originalImagePath = origPath,
                    enhancedImagePath = enhPath,
                    rotationDegrees = 0,
                    filterMode = "COLOR",
                    brightness = 0f,
                    contrast = 1.0f,
                    sharpness = 0.5f,
                    isAutoEnhanced = true
                )
            )
        }

        pageDao.insertPages(pageEntities)
        docId
    }

    suspend fun updateDocumentTitleAndFolder(id: Long, newTitle: String, newFolder: String) = withContext(Dispatchers.IO) {
        val doc = docDao.getDocumentById(id) ?: return@withContext
        docDao.updateDocument(
            doc.copy(
                title = newTitle,
                folder = newFolder,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteDocument(docId: Long) = withContext(Dispatchers.IO) {
        val doc = docDao.getDocumentById(docId) ?: return@withContext
        // Remove PDF
        doc.pdfPath?.let { File(it).delete() }
        doc.thumbnailPath?.let { File(it).delete() }

        // Remove page files
        val pages = pageDao.getPagesListForDocument(docId)
        pages.forEach { p ->
            File(p.originalImagePath).delete()
            File(p.enhancedImagePath).delete()
        }
        pageDao.deletePagesForDocument(docId)
        docDao.deleteDocument(doc)
    }
}
