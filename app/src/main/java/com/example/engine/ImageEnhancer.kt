package com.example.engine

import android.graphics.Bitmap
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc
import kotlin.math.max

enum class FilterMode(val displayName: String) {
    ORIGINAL("Original"),
    COLOR("Color Doc"),
    GRAYSCALE("Grayscale"),
    BLACK_WHITE("Clean B&W")
}

data class EnhancementParams(
    val mode: FilterMode = FilterMode.COLOR,
    val brightness: Float = 0f, // -100 to 100
    val contrast: Float = 1.0f, // 0.5 to 2.0
    val sharpness: Float = 0.5f, // 0.0 to 2.0
    val isAutoEnhanced: Boolean = true
)

object ImageEnhancer {

    /**
     * Applies full document image enhancement pipeline:
     * - Auto background shadow reduction
     * - Filter mode (Original, Color Doc, Grayscale, Clean B&W)
     * - Manual Brightness (-100 to 100)
     * - Manual Contrast (0.5 to 2.0)
     * - Text Sharpness / Unsharp Mask (0.0 to 2.0)
     *
     * Uses vectorized native OpenCV C++ operations when loaded, with a fast LUT-optimized
     * Kotlin fallback for JVM unit tests.
     */
    fun enhance(source: Bitmap, params: EnhancementParams): Bitmap {
        if (params.mode == FilterMode.ORIGINAL &&
            params.brightness == 0f &&
            params.contrast == 1.0f &&
            params.sharpness == 0f &&
            !params.isAutoEnhanced
        ) {
            return source.copy(Bitmap.Config.ARGB_8888, true)
        }

        if (OpenCvInitializer.ensureInitialized()) {
            val openCvResult = enhanceWithOpenCv(source, params)
            if (openCvResult != null) return openCvResult
        }

        return enhanceWithKotlinFallback(source, params)
    }

    private fun enhanceWithOpenCv(source: Bitmap, params: EnhancementParams): Bitmap? {
        val workingSource = if (source.config == Bitmap.Config.ARGB_8888) {
            source
        } else {
            source.copy(Bitmap.Config.ARGB_8888, false) ?: return null
        }

        val rgba = Mat()
        val rgb = Mat()
        val gray = Mat()
        val boost = Mat()
        val boostRgb = Mat()
        val boosted = Mat()
        val outRgb = Mat()
        val sharpRgb = Mat()
        val outRgba = Mat()
        var kernel: Mat? = null

        return try {
            Utils.bitmapToMat(workingSource, rgba)
            Imgproc.cvtColor(rgba, rgb, Imgproc.COLOR_RGBA2RGB)

            val needGray = params.isAutoEnhanced || params.mode != FilterMode.ORIGINAL
            if (needGray) {
                Imgproc.cvtColor(rgb, gray, Imgproc.COLOR_RGB2GRAY)
            }

            var autoBrightnessBonus = 0f
            var autoContrastMultiplier = 1.0f
            if (params.isAutoEnhanced) {
                val meanLum = Core.mean(gray).`val`[0].toFloat()
                if (meanLum < 160f) {
                    autoBrightnessBonus = (160f - meanLum) * 0.45f
                    autoContrastMultiplier = 1.25f
                } else {
                    autoBrightnessBonus = 15f
                    autoContrastMultiplier = 1.1f
                }
            }

            val finalBrightness = params.brightness + autoBrightnessBonus
            val finalContrast = params.contrast * autoContrastMultiplier
            val alpha = finalContrast.toDouble()
            val beta = (128.0 * (1.0 - alpha) + finalBrightness.toDouble())

            when (params.mode) {
                FilterMode.ORIGINAL -> {
                    rgb.convertTo(outRgb, -1, alpha, beta)
                }

                FilterMode.COLOR -> {
                    Core.subtract(gray, Scalar(140.0), boost)
                    Core.multiply(boost, Scalar(0.5), boost)
                    Imgproc.cvtColor(boost, boostRgb, Imgproc.COLOR_GRAY2RGB)
                    Core.add(rgb, boostRgb, boosted)
                    boosted.convertTo(outRgb, -1, alpha, beta)
                }

                FilterMode.GRAYSCALE -> {
                    Core.subtract(gray, Scalar(145.0), boost)
                    Core.multiply(boost, Scalar(0.4), boost)
                    Core.add(gray, boost, boosted)
                    boosted.convertTo(boosted, -1, alpha, beta)
                    Imgproc.cvtColor(boosted, outRgb, Imgproc.COLOR_GRAY2RGB)
                }

                FilterMode.BLACK_WHITE -> {
                    val threshold = (128.0 - finalBrightness * 0.5).coerceIn(40.0, 210.0)
                    Imgproc.threshold(gray, boost, threshold - 0.5, 255.0, Imgproc.THRESH_BINARY)
                    Imgproc.cvtColor(boost, outRgb, Imgproc.COLOR_GRAY2RGB)
                }
            }

            val finalRgb = if (params.sharpness > 0.05f &&
                params.mode != FilterMode.BLACK_WHITE &&
                workingSource.width > 2 &&
                workingSource.height > 2
            ) {
                val s = (params.sharpness * 0.7f).coerceIn(0.1f, 1.5f).toFloat()
                val negQuarter = -s / 4f
                kernel = Mat(3, 3, CvType.CV_32F).apply {
                    put(
                        0, 0,
                        0.0, negQuarter.toDouble(), 0.0,
                        negQuarter.toDouble(), (1f + s).toDouble(), negQuarter.toDouble(),
                        0.0, negQuarter.toDouble(), 0.0
                    )
                }
                Imgproc.filter2D(outRgb, sharpRgb, -1, kernel)
                sharpRgb
            } else {
                outRgb
            }

            Imgproc.cvtColor(finalRgb, outRgba, Imgproc.COLOR_RGB2RGBA)
            val result = Bitmap.createBitmap(workingSource.width, workingSource.height, Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(outRgba, result)
            result
        } catch (_: Throwable) {
            null
        } finally {
            rgba.release()
            rgb.release()
            gray.release()
            boost.release()
            boostRgb.release()
            boosted.release()
            outRgb.release()
            sharpRgb.release()
            outRgba.release()
            kernel?.release()
            if (workingSource !== source) {
                workingSource.recycle()
            }
        }
    }

    private fun enhanceWithKotlinFallback(source: Bitmap, params: EnhancementParams): Bitmap {
        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)

        val outPixels = IntArray(width * height)

        var autoBrightnessBonus = 0f
        var autoContrastMultiplier = 1.0f
        if (params.isAutoEnhanced) {
            var totalLum = 0L
            val step = max(1, (width * height) / 5000)
            var sampleCount = 0
            for (i in pixels.indices step step) {
                val p = pixels[i]
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                totalLum += (r * 77 + g * 150 + b * 29) shr 8
                sampleCount++
            }
            val meanLum = if (sampleCount > 0) totalLum.toFloat() / sampleCount else 128f
            if (meanLum < 160f) {
                autoBrightnessBonus = (160f - meanLum) * 0.45f
                autoContrastMultiplier = 1.25f
            } else {
                autoBrightnessBonus = 15f
                autoContrastMultiplier = 1.1f
            }
        }

        val finalBrightness = params.brightness + autoBrightnessBonus
        val finalContrast = params.contrast * autoContrastMultiplier

        // Precompute 256-entry lookup table for brightness + contrast
        val lut = IntArray(256) { v ->
            ((v - 128f) * finalContrast + 128f + finalBrightness).coerceIn(0f, 255f).toInt()
        }

        when (params.mode) {
            FilterMode.ORIGINAL -> {
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val a = p and -0x1000000
                    val r = lut[(p shr 16) and 0xFF]
                    val g = lut[(p shr 8) and 0xFF]
                    val b = lut[p and 0xFF]
                    outPixels[i] = a or (r shl 16) or (g shl 8) or b
                }
            }

            FilterMode.COLOR -> {
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val a = p and -0x1000000
                    val r = (p shr 16) and 0xFF
                    val g = (p shr 8) and 0xFF
                    val b = p and 0xFF

                    val lum = (r * 77 + g * 150 + b * 29) shr 8
                    val bgBoost = if (lum > 140) (lum - 140) shr 1 else 0

                    val nr = lut[(r + bgBoost).coerceAtMost(255)]
                    val ng = lut[(g + bgBoost).coerceAtMost(255)]
                    val nb = lut[(b + bgBoost).coerceAtMost(255)]

                    outPixels[i] = a or (nr shl 16) or (ng shl 8) or nb
                }
            }

            FilterMode.GRAYSCALE -> {
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val a = p and -0x1000000
                    val r = (p shr 16) and 0xFF
                    val g = (p shr 8) and 0xFF
                    val b = p and 0xFF
                    var gray = (r * 77 + g * 150 + b * 29) shr 8

                    if (gray > 145) {
                        gray = (gray + (((gray - 145) * 2) / 5)).coerceAtMost(255)
                    }

                    val gInt = lut[gray]
                    outPixels[i] = a or (gInt shl 16) or (gInt shl 8) or gInt
                }
            }

            FilterMode.BLACK_WHITE -> {
                val threshold = (128f - finalBrightness * 0.5f).coerceIn(40f, 210f).toInt()
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val a = p and -0x1000000
                    val r = (p shr 16) and 0xFF
                    val g = (p shr 8) and 0xFF
                    val b = p and 0xFF
                    val lum = (r * 77 + g * 150 + b * 29) shr 8

                    val value = if (lum < threshold) 0 else 255
                    outPixels[i] = a or (value shl 16) or (value shl 8) or value
                }
            }
        }

        if (params.sharpness > 0.05f && params.mode != FilterMode.BLACK_WHITE && width > 2 && height > 2) {
            applySharpnessInPlace(outPixels, width, height, params.sharpness)
        }

        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        result.setPixels(outPixels, 0, width, 0, 0, width, height)
        return result
    }

    private fun applySharpnessInPlace(pixels: IntArray, width: Int, height: Int, sharpness: Float) {
        val w = width
        val h = height
        val temp = pixels.clone()
        val sFixed = ((sharpness * 0.7f).coerceIn(0.1f, 1.5f) * 256f).toInt()

        for (y in 1 until h - 1) {
            val yOffset = y * w
            for (x in 1 until w - 1) {
                val idx = yOffset + x
                val center = temp[idx]

                val ca = center and -0x1000000
                val cr = (center shr 16) and 0xFF
                val cg = (center shr 8) and 0xFF
                val cb = center and 0xFF

                val top = temp[idx - w]
                val bottom = temp[idx + w]
                val left = temp[idx - 1]
                val right = temp[idx + 1]

                val avgR = (((top shr 16) and 0xFF) + ((bottom shr 16) and 0xFF) + ((left shr 16) and 0xFF) + ((right shr 16) and 0xFF)) shr 2
                val avgG = (((top shr 8) and 0xFF) + ((bottom shr 8) and 0xFF) + ((left shr 8) and 0xFF) + ((right shr 8) and 0xFF)) shr 2
                val avgB = ((top and 0xFF) + (bottom and 0xFF) + (left and 0xFF) + (right and 0xFF)) shr 2

                val newR = (cr + (((cr - avgR) * sFixed) shr 8)).coerceIn(0, 255)
                val newG = (cg + (((cg - avgG) * sFixed) shr 8)).coerceIn(0, 255)
                val newB = (cb + (((cb - avgB) * sFixed) shr 8)).coerceIn(0, 255)

                pixels[idx] = ca or (newR shl 16) or (newG shl 8) or newB
            }
        }
    }
}
