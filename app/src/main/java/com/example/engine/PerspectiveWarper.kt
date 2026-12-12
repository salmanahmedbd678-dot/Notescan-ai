package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

object PerspectiveWarper {

    private const val MAX_OUTPUT_DIMENSION = 3200

    /**
     * Warps the quadrilateral region defined by normalized [quad] from [sourceBitmap]
     * into an upright, perspective-corrected rectangular document bitmap.
     *
     * Uses OpenCV's 4-point projective transform (`getPerspectiveTransform` + `warpPerspective`
     * with cubic interpolation) on the original high-resolution bitmap.
     */
    fun warpPerspective(sourceBitmap: Bitmap, quad: QuadPoints): Bitmap {
        val pts = quad.clamped().toBitmapPoints(sourceBitmap.width, sourceBitmap.height)
        val tl = pts[0]
        val tr = pts[1]
        val br = pts[2]
        val bl = pts[3]

        // Compute natural output dimensions preserving document aspect ratio (portrait or landscape)
        val topWidth = hypot((tr.x - tl.x).toDouble(), (tr.y - tl.y).toDouble())
        val bottomWidth = hypot((br.x - bl.x).toDouble(), (br.y - bl.y).toDouble())
        val leftHeight = hypot((bl.x - tl.x).toDouble(), (bl.y - tl.y).toDouble())
        val rightHeight = hypot((br.x - tr.x).toDouble(), (br.y - tr.y).toDouble())

        var targetWidth = max(topWidth, bottomWidth).roundToInt().coerceAtLeast(100)
        var targetHeight = max(leftHeight, rightHeight).roundToInt().coerceAtLeast(100)

        // Cap extreme output dimensions proportionally to preserve aspect ratio without OOM
        val maxTarget = max(targetWidth, targetHeight)
        if (maxTarget > MAX_OUTPUT_DIMENSION) {
            val scale = MAX_OUTPUT_DIMENSION.toDouble() / maxTarget.toDouble()
            targetWidth = max(100, (targetWidth * scale).roundToInt())
            targetHeight = max(100, (targetHeight * scale).roundToInt())
        }

        if (OpenCvInitializer.ensureInitialized()) {
            val openCvResult = warpWithOpenCv(sourceBitmap, tl, tr, br, bl, targetWidth, targetHeight)
            if (openCvResult != null) return openCvResult
        }

        return warpWithProjectiveMatrixFallback(sourceBitmap, tl, tr, br, bl, targetWidth, targetHeight)
    }

    private fun warpWithOpenCv(
        sourceBitmap: Bitmap,
        tl: PointF,
        tr: PointF,
        br: PointF,
        bl: PointF,
        targetWidth: Int,
        targetHeight: Int
    ): Bitmap? {
        val workingBitmap = if (sourceBitmap.config == Bitmap.Config.ARGB_8888) {
            sourceBitmap
        } else {
            sourceBitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return null
        }

        val srcMat = Mat()
        val dstMat = Mat()
        var srcPts: MatOfPoint2f? = null
        var dstPts: MatOfPoint2f? = null
        var transformMat: Mat? = null

        return try {
            Utils.bitmapToMat(workingBitmap, srcMat)
            srcPts = MatOfPoint2f(
                Point(tl.x.toDouble(), tl.y.toDouble()),
                Point(tr.x.toDouble(), tr.y.toDouble()),
                Point(br.x.toDouble(), br.y.toDouble()),
                Point(bl.x.toDouble(), bl.y.toDouble())
            )
            dstPts = MatOfPoint2f(
                Point(0.0, 0.0),
                Point((targetWidth - 1).toDouble(), 0.0),
                Point((targetWidth - 1).toDouble(), (targetHeight - 1).toDouble()),
                Point(0.0, (targetHeight - 1).toDouble())
            )

            transformMat = Imgproc.getPerspectiveTransform(srcPts, dstPts)
            Imgproc.warpPerspective(
                srcMat,
                dstMat,
                transformMat,
                Size(targetWidth.toDouble(), targetHeight.toDouble()),
                Imgproc.INTER_CUBIC,
                Core.BORDER_REPLICATE
            )

            val outputBitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(dstMat, outputBitmap)
            outputBitmap
        } catch (_: Throwable) {
            null
        } finally {
            srcMat.release()
            dstMat.release()
            srcPts?.release()
            dstPts?.release()
            transformMat?.release()
            if (workingBitmap !== sourceBitmap) {
                workingBitmap.recycle()
            }
        }
    }

    /**
     * Pure Android/Kotlin projective homography fallback when native OpenCV is not loaded (e.g. JVM unit tests).
     * Uses Android's 4-point projective Matrix (`setPolyToPoly`), which computes an exact 3x3 homography.
     */
    private fun warpWithProjectiveMatrixFallback(
        sourceBitmap: Bitmap,
        tl: PointF,
        tr: PointF,
        br: PointF,
        bl: PointF,
        targetWidth: Int,
        targetHeight: Int
    ): Bitmap {
        val srcPoints = floatArrayOf(
            tl.x, tl.y,
            tr.x, tr.y,
            br.x, br.y,
            bl.x, bl.y
        )
        val dstPoints = floatArrayOf(
            0f, 0f,
            targetWidth.toFloat(), 0f,
            targetWidth.toFloat(), targetHeight.toFloat(),
            0f, targetHeight.toFloat()
        )

        val matrix = Matrix()
        val success = matrix.setPolyToPoly(srcPoints, 0, dstPoints, 0, 4)

        val resultBitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(resultBitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (success) {
            canvas.drawBitmap(sourceBitmap, matrix, paint)
        } else {
            canvas.drawBitmap(
                sourceBitmap,
                android.graphics.Rect(0, 0, sourceBitmap.width, sourceBitmap.height),
                android.graphics.Rect(0, 0, targetWidth, targetHeight),
                paint
            )
        }
        return resultBitmap
    }

    /**
     * Rotates a bitmap by 90-degree increments.
     */
    fun rotateBitmap(bitmap: Bitmap, degrees: Float): Bitmap {
        if (degrees % 360f == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
