package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val folder: String = "Lecture Notes",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val pageCount: Int = 1,
    val thumbnailPath: String? = null,
    val pdfPath: String? = null,
    val fileSizeBytes: Long = 0L
)

@Entity(tableName = "pages")
data class PageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val documentId: Long,
    val pageIndex: Int,
    val originalImagePath: String,
    val enhancedImagePath: String,
    val rotationDegrees: Int = 0,
    val filterMode: String = "COLOR",
    val brightness: Float = 0f,
    val contrast: Float = 1.0f,
    val sharpness: Float = 0.5f,
    val isAutoEnhanced: Boolean = true
)

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val iconName: String = "folder",
    val colorHex: String = "#2563EB"
)
