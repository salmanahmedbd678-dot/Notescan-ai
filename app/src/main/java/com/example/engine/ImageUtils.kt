package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import kotlin.math.max

object ImageUtils {

    private const val MAX_HIGH_RES_DIMENSION = 2048

    /**
     * Decodes a Uri into a properly EXIF-oriented, high-resolution Bitmap on Dispatchers.IO.
     * Caps max side at [MAX_HIGH_RES_DIMENSION] to preserve crisp text quality while staying
     * safely within GPU texture limits.
     */
    suspend fun decodeUriWithExif(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext null
            decodeBytesWithExif(bytes)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Decodes encoded JPEG/PNG bytes with EXIF orientation correction and safe high-res subsampling.
     */
    fun decodeBytesWithExif(bytes: ByteArray, extraRotationDegrees: Int = 0): Bitmap? {
        val orientation = try {
            ByteArrayInputStream(bytes).use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        // Probe bounds first
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)

        val maxSide = max(boundsOpts.outWidth, boundsOpts.outHeight)
        var sampleSize = 1
        while (maxSide / (sampleSize * 2) >= MAX_HIGH_RES_DIMENSION) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts) ?: return null

        val matrix = Matrix()
        var needsTransform = false

        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> { matrix.postRotate(90f); needsTransform = true }
            ExifInterface.ORIENTATION_ROTATE_180 -> { matrix.postRotate(180f); needsTransform = true }
            ExifInterface.ORIENTATION_ROTATE_270 -> { matrix.postRotate(270f); needsTransform = true }
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> { matrix.postScale(-1f, 1f); needsTransform = true }
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> { matrix.postScale(1f, -1f); needsTransform = true }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
                needsTransform = true
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
                needsTransform = true
            }
        }

        if (extraRotationDegrees != 0) {
            // Only apply CameraX imageInfo rotation if EXIF wasn't already baked into orientation
            if (orientation == ExifInterface.ORIENTATION_UNDEFINED || orientation == ExifInterface.ORIENTATION_NORMAL) {
                matrix.postRotate(extraRotationDegrees.toFloat())
                needsTransform = true
            }
        }

        val currentMax = max(raw.width, raw.height)
        if (currentMax > MAX_HIGH_RES_DIMENSION) {
            val scale = MAX_HIGH_RES_DIMENSION.toFloat() / currentMax.toFloat()
            matrix.postScale(scale, scale)
            needsTransform = true
        }

        return if (needsTransform) {
            val transformed = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
            if (transformed !== raw) raw.recycle()
            transformed
        } else {
            raw
        }
    }

    /**
     * Generates a memory-friendly aspect-preserving thumbnail for batch strips and organizer grids
     * without duplicating full-resolution GPU textures.
     */
    fun createThumbnail(source: Bitmap, maxDim: Int = 380): Bitmap {
        val w = source.width
        val h = source.height
        val longest = max(w, h)
        if (longest <= maxDim || w <= 0 || h <= 0) {
            return source
        }
        val scale = maxDim.toFloat() / longest.toFloat()
        val targetW = max(1, (w * scale).toInt())
        val targetH = max(1, (h * scale).toInt())
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }
}
