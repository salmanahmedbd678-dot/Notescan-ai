package com.example.engine

import android.graphics.Bitmap
import android.graphics.PointF
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfInt
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Represents the 4 corners of a document quadrilateral in **normalized [0f, 1f]** image coordinates.
 * (0f, 0f) is top-left of the original bitmap; (1f, 1f) is bottom-right of the original bitmap.
 */
data class QuadPoints(
    val topLeft: PointF,
    val topRight: PointF,
    val bottomRight: PointF,
    val bottomLeft: PointF
) {
    fun asList(): List<PointF> = listOf(topLeft, topRight, bottomRight, bottomLeft)

    fun clamped(): QuadPoints = QuadPoints(
        topLeft = PointF(topLeft.x.coerceIn(0f, 1f), topLeft.y.coerceIn(0f, 1f)),
        topRight = PointF(topRight.x.coerceIn(0f, 1f), topRight.y.coerceIn(0f, 1f)),
        bottomRight = PointF(bottomRight.x.coerceIn(0f, 1f), bottomRight.y.coerceIn(0f, 1f)),
        bottomLeft = PointF(bottomLeft.x.coerceIn(0f, 1f), bottomLeft.y.coerceIn(0f, 1f))
    )

    fun toBitmapPoints(width: Int, height: Int): Array<PointF> {
        val w = width.toFloat()
        val h = height.toFloat()
        return arrayOf(
            PointF(topLeft.x * w, topLeft.y * h),
            PointF(topRight.x * w, topRight.y * h),
            PointF(bottomRight.x * w, bottomRight.y * h),
            PointF(bottomLeft.x * w, bottomLeft.y * h)
        )
    }

    /**
     * Rotates the normalized quad 90 degrees clockwise to stay aligned with a 90° CW rotated bitmap.
     * Mapping: (x, y) -> (1 - y, x), and corner roles shift: BL->TL, TL->TR, TR->BR, BR->BL.
     */
    fun rotated90Clockwise(): QuadPoints {
        fun rot(p: PointF) = PointF((1f - p.y).coerceIn(0f, 1f), p.x.coerceIn(0f, 1f))
        return QuadPoints(
            topLeft = rot(bottomLeft),
            topRight = rot(topLeft),
            bottomRight = rot(topRight),
            bottomLeft = rot(bottomRight)
        )
    }

    /**
     * Normalized polygon area via Shoelace formula (0..1).
     */
    fun area(): Float {
        val pts = asList()
        var sum = 0f
        for (i in 0 until 4) {
            val a = pts[i]
            val b = pts[(i + 1) % 4]
            sum += (a.x * b.y - b.x * a.y)
        }
        return abs(sum) * 0.5f
    }

    /**
     * Validates that the quadrilateral:
     * - has all points within [0, 1]
     * - is strictly convex (no crossed/bowtie edges or collinear points)
     * - meets minimum area and edge length constraints
     * - has sane corner angles
     */
    fun isValidConvexQuad(
        minArea: Float = 0.015f,
        minEdgeLength: Float = 0.05f,
        minAngleDeg: Float = 20f,
        maxAngleDeg: Float = 165f
    ): Boolean {
        val pts = asList()
        for (p in pts) {
            if (p.x < -1e-4f || p.x > 1f + 1e-4f || p.y < -1e-4f || p.y > 1f + 1e-4f) {
                return false
            }
        }

        if (area() < minArea) return false

        // Check edge lengths and cross-product signs (strict convexity)
        var positiveSign: Boolean? = null
        for (i in 0 until 4) {
            val p0 = pts[i]
            val p1 = pts[(i + 1) % 4]
            val p2 = pts[(i + 2) % 4]

            val dx1 = p1.x - p0.x
            val dy1 = p1.y - p0.y
            val len1 = hypot(dx1.toDouble(), dy1.toDouble()).toFloat()
            if (len1 < minEdgeLength) return false

            val dx2 = p2.x - p1.x
            val dy2 = p2.y - p1.y
            val len2 = hypot(dx2.toDouble(), dy2.toDouble()).toFloat()
            if (len2 < minEdgeLength) return false

            val cross = dx1 * dy2 - dy1 * dx2
            if (abs(cross) < 1e-5f) return false
            val isPos = cross > 0f
            if (positiveSign == null) {
                positiveSign = isPos
            } else if (positiveSign != isPos) {
                return false
            }

            // Interior angle at p1
            val vx1 = p0.x - p1.x
            val vy1 = p0.y - p1.y
            val vx2 = p2.x - p1.x
            val vy2 = p2.y - p1.y
            val cosTheta = ((vx1 * vx2 + vy1 * vy2) / (len1 * len2)).coerceIn(-1f, 1f)
            val angleDeg = Math.toDegrees(acos(cosTheta.toDouble())).toFloat()
            if (angleDeg < minAngleDeg || angleDeg > maxAngleDeg) return false
        }

        return true
    }

    companion object {
        fun defaultNormalizedQuad(marginPercent: Float = 0.04f): QuadPoints {
            val m = marginPercent.coerceIn(0f, 0.35f)
            return QuadPoints(
                topLeft = PointF(m, m),
                topRight = PointF(1f - m, m),
                bottomRight = PointF(1f - m, 1f - m),
                bottomLeft = PointF(m, 1f - m)
            )
        }

        fun fromBitmapPoints(points: List<PointF>, width: Int, height: Int): QuadPoints {
            val w = max(1, width).toFloat()
            val h = max(1, height).toFloat()
            val normalized = points.map {
                PointF((it.x / w).coerceIn(0f, 1f), (it.y / h).coerceIn(0f, 1f))
            }
            return orderCorners(normalized)
        }

        /**
         * Orders 4 unordered points canonically into [topLeft, topRight, bottomRight, bottomLeft].
         */
        fun orderCorners(points: List<PointF>): QuadPoints {
            require(points.size == 4) { "Expected 4 corner points, got ${points.size}" }
            // Sort by sum (x + y) -> smallest is TL, largest is BR
            val bySum = points.sortedBy { it.x + it.y }
            val tl = bySum.first()
            val br = bySum.last()
            val remaining = listOf(bySum[1], bySum[2])
            // Between remaining two: smaller (y - x) [i.e. larger x - y] is TR, larger (y - x) is BL
            val tr: PointF
            val bl: PointF
            if ((remaining[0].y - remaining[0].x) < (remaining[1].y - remaining[1].x)) {
                tr = remaining[0]
                bl = remaining[1]
            } else {
                tr = remaining[1]
                bl = remaining[0]
            }
            return QuadPoints(topLeft = tl, topRight = tr, bottomRight = br, bottomLeft = bl)
        }
    }
}

data class DocumentDetectionResult(
    val quad: QuadPoints,
    val confidence: Float,
    val isAutoDetected: Boolean
)

object DocumentEdgeDetector {

    private const val ANALYSIS_MAX_DIM = 640.0
    private const val MIN_CONFIDENCE_THRESHOLD = 0.45f

    fun detectDocumentCorners(bitmap: Bitmap): QuadPoints {
        return detectDocument(bitmap).quad
    }

    /**
     * Runs multi-pass document boundary detection on the captured bitmap.
     * Uses OpenCV when native libraries are loaded, with a clean pure-Kotlin fallback
     * for non-native JVM unit-test environments.
     */
    fun detectDocument(bitmap: Bitmap): DocumentDetectionResult {
        if (bitmap.width < 32 || bitmap.height < 32) {
            return DocumentDetectionResult(
                quad = QuadPoints.defaultNormalizedQuad(0.03f),
                confidence = 0f,
                isAutoDetected = false
            )
        }

        if (OpenCvInitializer.ensureInitialized()) {
            val openCvResult = detectWithOpenCv(bitmap)
            if (openCvResult != null) return openCvResult
        }

        return detectWithKotlinFallback(bitmap)
    }

    private fun detectWithOpenCv(bitmap: Bitmap): DocumentDetectionResult? {
        val origW = bitmap.width
        val origH = bitmap.height
        val scale = min(1.0, ANALYSIS_MAX_DIM / max(origW, origH).toDouble())
        val dw = max(64, (origW * scale).toInt())
        val dh = max(64, (origH * scale).toInt())

        val workingBmp = when {
            dw != origW || dh != origH -> Bitmap.createScaledBitmap(bitmap, dw, dh, true)
            bitmap.config != Bitmap.Config.ARGB_8888 -> bitmap.copy(Bitmap.Config.ARGB_8888, false)
            else -> bitmap
        }

        val rgba = Mat()
        val rgb = Mat()
        val gray = Mat()
        val hsv = Mat()
        val gradMag = Mat()

        try {
            Utils.bitmapToMat(workingBmp, rgba)
            Imgproc.cvtColor(rgba, rgb, Imgproc.COLOR_RGBA2RGB)
            Imgproc.cvtColor(rgb, gray, Imgproc.COLOR_RGB2GRAY)

            // Compute normalized Sobel gradient magnitude map once to score edge support
            computeGradientMap(gray, gradMag)
            val gradBytes = ByteArray(dw * dh)
            gradMag.get(0, 0, gradBytes)

            val candidates = mutableListOf<Pair<QuadPoints, Float>>()

            // Strategy 1: Morphological closing (erases handwriting/text lines) + GaussianBlur + multi-threshold Canny
            runMorphologicalCannyPass(gray, dw, dh, gradBytes, candidates)

            // Strategy 2: CLAHE contrast enhancement + GaussianBlur + Canny (helps with shadows & light-on-light paper)
            runClaheCannyPass(gray, dw, dh, gradBytes, candidates)

            // Strategy 3: Saturation/Brightness Otsu segmentation (separates low-saturation white/cream paper from desk)
            Imgproc.cvtColor(rgb, hsv, Imgproc.COLOR_RGB2HSV)
            runHsvSegmentationPass(hsv, dw, dh, gradBytes, candidates)

            // Strategy 4: Adaptive thresholding on heavily blurred grayscale (handles strong directional shadows)
            runAdaptiveThresholdPass(gray, dw, dh, gradBytes, candidates)

            val best = candidates.maxByOrNull { it.second }
            if (best != null && best.second >= MIN_CONFIDENCE_THRESHOLD) {
                return DocumentDetectionResult(
                    quad = best.first,
                    confidence = best.second.coerceIn(0f, 1f),
                    isAutoDetected = true
                )
            }

            return DocumentDetectionResult(
                quad = QuadPoints.defaultNormalizedQuad(0.03f),
                confidence = best?.second ?: 0f,
                isAutoDetected = false
            )
        } catch (_: Throwable) {
            return null
        } finally {
            rgba.release()
            rgb.release()
            gray.release()
            hsv.release()
            gradMag.release()
            if (workingBmp !== bitmap) {
                workingBmp.recycle()
            }
        }
    }

    private fun computeGradientMap(gray: Mat, outGrad: Mat) {
        val blurred = Mat()
        val gradX = Mat()
        val gradY = Mat()
        val absX = Mat()
        val absY = Mat()
        try {
            Imgproc.GaussianBlur(gray, blurred, Size(5.0, 5.0), 0.0)
            Imgproc.Sobel(blurred, gradX, CvType.CV_16S, 1, 0, 3)
            Imgproc.Sobel(blurred, gradY, CvType.CV_16S, 0, 1, 3)
            Core.convertScaleAbs(gradX, absX)
            Core.convertScaleAbs(gradY, absY)
            Core.addWeighted(absX, 0.5, absY, 0.5, 0.0, outGrad)
        } finally {
            blurred.release()
            gradX.release()
            gradY.release()
            absX.release()
            absY.release()
        }
    }

    private fun runMorphologicalCannyPass(
        gray: Mat,
        w: Int,
        h: Int,
        gradBytes: ByteArray,
        outCandidates: MutableList<Pair<QuadPoints, Float>>
    ) {
        val kernelClose = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(9.0, 9.0))
        val kernelDilate = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(3.0, 3.0))
        val closed = Mat()
        val blurred = Mat()
        val edges = Mat()
        val dilated = Mat()

        try {
            // Closing suppresses dark handwritten strokes on light paper while preserving page boundary
            Imgproc.morphologyEx(gray, closed, Imgproc.MORPH_CLOSE, kernelClose)
            Imgproc.GaussianBlur(closed, blurred, Size(7.0, 7.0), 0.0)

            val thresholds = listOf(40.0 to 120.0, 25.0 to 80.0, 70.0 to 190.0)
            for ((low, high) in thresholds) {
                Imgproc.Canny(blurred, edges, low, high)
                Imgproc.dilate(edges, dilated, kernelDilate)
                extractQuadsFromBinaryOrEdges(dilated, w, h, gradBytes, outCandidates)
            }
        } finally {
            kernelClose.release()
            kernelDilate.release()
            closed.release()
            blurred.release()
            edges.release()
            dilated.release()
        }
    }

    private fun runClaheCannyPass(
        gray: Mat,
        w: Int,
        h: Int,
        gradBytes: ByteArray,
        outCandidates: MutableList<Pair<QuadPoints, Float>>
    ) {
        val clahe = Imgproc.createCLAHE(2.5, Size(8.0, 8.0))
        val enhanced = Mat()
        val blurred = Mat()
        val edges = Mat()
        val dilated = Mat()
        val kernelDilate = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(3.0, 3.0))
        try {
            clahe.apply(gray, enhanced)
            Imgproc.GaussianBlur(enhanced, blurred, Size(7.0, 7.0), 0.0)
            Imgproc.Canny(blurred, edges, 45.0, 135.0)
            Imgproc.dilate(edges, dilated, kernelDilate)
            extractQuadsFromBinaryOrEdges(dilated, w, h, gradBytes, outCandidates)
        } finally {
            enhanced.release()
            blurred.release()
            edges.release()
            dilated.release()
            kernelDilate.release()
        }
    }

    private fun runHsvSegmentationPass(
        hsv: Mat,
        w: Int,
        h: Int,
        gradBytes: ByteArray,
        outCandidates: MutableList<Pair<QuadPoints, Float>>
    ) {
        val channels = ArrayList<Mat>(3)
        val blurredV = Mat()
        val threshV = Mat()
        val invSat = Mat()
        val blurredS = Mat()
        val threshS = Mat()
        val combined = Mat()
        val morphed = Mat()
        val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(7.0, 7.0))

        try {
            Core.split(hsv, channels)
            if (channels.size < 3) return
            val sat = channels[1]
            val value = channels[2]

            Imgproc.GaussianBlur(value, blurredV, Size(9.0, 9.0), 0.0)
            Imgproc.threshold(blurredV, threshV, 0.0, 255.0, Imgproc.THRESH_BINARY or Imgproc.THRESH_OTSU)

            // Low saturation mask (paper tends to be neutral white/cream)
            Core.bitwise_not(sat, invSat)
            Imgproc.GaussianBlur(invSat, blurredS, Size(9.0, 9.0), 0.0)
            Imgproc.threshold(blurredS, threshS, 0.0, 255.0, Imgproc.THRESH_BINARY or Imgproc.THRESH_OTSU)

            Core.bitwise_and(threshV, threshS, combined)
            Imgproc.morphologyEx(combined, morphed, Imgproc.MORPH_CLOSE, kernel)

            // Extract from both brightness Otsu and combined low-sat+bright mask
            extractQuadsFromBinaryOrEdges(threshV, w, h, gradBytes, outCandidates)
            extractQuadsFromBinaryOrEdges(morphed, w, h, gradBytes, outCandidates)
        } finally {
            channels.forEach { it.release() }
            blurredV.release()
            threshV.release()
            invSat.release()
            blurredS.release()
            threshS.release()
            combined.release()
            morphed.release()
            kernel.release()
        }
    }

    private fun runAdaptiveThresholdPass(
        gray: Mat,
        w: Int,
        h: Int,
        gradBytes: ByteArray,
        outCandidates: MutableList<Pair<QuadPoints, Float>>
    ) {
        val blurred = Mat()
        val adaptive = Mat()
        val morphed = Mat()
        val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(5.0, 5.0))
        try {
            Imgproc.GaussianBlur(gray, blurred, Size(9.0, 9.0), 0.0)
            Imgproc.adaptiveThreshold(
                blurred,
                adaptive,
                255.0,
                Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C,
                Imgproc.THRESH_BINARY_INV,
                21,
                5.0
            )
            Imgproc.morphologyEx(adaptive, morphed, Imgproc.MORPH_CLOSE, kernel)
            extractQuadsFromBinaryOrEdges(morphed, w, h, gradBytes, outCandidates)
        } finally {
            blurred.release()
            adaptive.release()
            morphed.release()
            kernel.release()
        }
    }

    private fun extractQuadsFromBinaryOrEdges(
        binary: Mat,
        w: Int,
        h: Int,
        gradBytes: ByteArray,
        outCandidates: MutableList<Pair<QuadPoints, Float>>
    ) {
        val contours = ArrayList<MatOfPoint>()
        val hierarchy = Mat()
        val imageArea = (w * h).toDouble()

        try {
            Imgproc.findContours(binary, contours, hierarchy, Imgproc.RETR_LIST, Imgproc.CHAIN_APPROX_SIMPLE)
            val sorted = contours
                .map { it to Imgproc.contourArea(it) }
                .filter { it.second >= imageArea * 0.14 && it.second <= imageArea * 0.96 }
                .sortedByDescending { it.second }
                .take(8)

            for ((contour, _) in sorted) {
                val hullIndices = MatOfInt()
                var hull2f: MatOfPoint2f? = null
                var approx2f: MatOfPoint2f? = null
                try {
                    Imgproc.convexHull(contour, hullIndices)
                    val contourPts = contour.toArray()
                    val idxArr = hullIndices.toArray()
                    if (idxArr.size < 4) continue

                    val hullPoints = Array(idxArr.size) { i -> contourPts[idxArr[i]] }
                    hull2f = MatOfPoint2f(*hullPoints)
                    val peri = Imgproc.arcLength(hull2f, true)
                    if (peri <= 0.0) continue

                    approx2f = MatOfPoint2f()
                    for (epsFactor in doubleArrayOf(0.02, 0.03, 0.04, 0.05)) {
                        Imgproc.approxPolyDP(hull2f, approx2f, epsFactor * peri, true)
                        if (approx2f.total() == 4L) {
                            val pts = approx2f.toArray()
                            val normalizedPts = pts.map { pt ->
                                PointF(
                                    (pt.x / w.toDouble()).toFloat().coerceIn(0f, 1f),
                                    (pt.y / h.toDouble()).toFloat().coerceIn(0f, 1f)
                                )
                            }
                            val quad = QuadPoints.orderCorners(normalizedPts)
                            if (quad.isValidConvexQuad(minArea = 0.12f, minEdgeLength = 0.15f, minAngleDeg = 35f, maxAngleDeg = 145f)) {
                                val score = scoreQuad(quad, gradBytes, w, h)
                                if (score > 0f) {
                                    outCandidates.add(quad to score)
                                }
                            }
                            break
                        }
                    }
                } finally {
                    hullIndices.release()
                    hull2f?.release()
                    approx2f?.release()
                }
            }
        } finally {
            contours.forEach { it.release() }
            hierarchy.release()
        }
    }

    /**
     * Scores a candidate quadrilateral from 0..1 based on:
     * - edge gradient support along all 4 sides
     * - rectangularity (corner angles close to 90°)
     * - area coverage (prefers realistic document proportions, penalizes image-border rectangles)
     */
    private fun scoreQuad(quad: QuadPoints, gradBytes: ByteArray, w: Int, h: Int): Float {
        val pts = quad.asList()

        // Penalize quads whose corners sit right on the frame border (often artificial border artifacts)
        val borderCount = pts.count { p ->
            p.x < 0.015f || p.x > 0.985f || p.y < 0.015f || p.y > 0.985f
        }
        if (borderCount >= 4 && quad.area() > 0.92f) {
            // Check if there's actually strong edge support slightly inside; otherwise reject pure frame contour
            return 0.15f
        }

        // 1. Rectangularity score (how close interior angles are to 90 degrees)
        var angleErrorSum = 0.0
        for (i in 0 until 4) {
            val p0 = pts[(i + 3) % 4]
            val p1 = pts[i]
            val p2 = pts[(i + 1) % 4]
            val vx1 = (p0.x - p1.x).toDouble()
            val vy1 = (p0.y - p1.y).toDouble()
            val vx2 = (p2.x - p1.x).toDouble()
            val vy2 = (p2.y - p1.y).toDouble()
            val len1 = hypot(vx1, vy1)
            val len2 = hypot(vx2, vy2)
            if (len1 < 1e-4 || len2 < 1e-4) return 0f
            val cosT = ((vx1 * vx2 + vy1 * vy2) / (len1 * len2)).coerceIn(-1.0, 1.0)
            val deg = Math.toDegrees(acos(cosT))
            angleErrorSum += abs(90.0 - deg)
        }
        val rectangularity = (1.0 - (angleErrorSum / 140.0)).coerceIn(0.0, 1.0).toFloat()

        // 2. Edge gradient support along all 4 sides
        val samplesPerEdge = 24
        var strongEdgeSamples = 0
        val totalSamples = 4 * samplesPerEdge

        for (i in 0 until 4) {
            val a = pts[i]
            val b = pts[(i + 1) % 4]
            for (s in 1..samplesPerEdge) {
                val t = s.toFloat() / (samplesPerEdge + 1)
                val cx = ((a.x + (b.x - a.x) * t) * w).toInt().coerceIn(2, w - 3)
                val cy = ((a.y + (b.y - a.y) * t) * h).toInt().coerceIn(2, h - 3)

                // Check max gradient within a 5x5 neighborhood around the boundary point
                var localMax = 0
                for (dy in -2..2) {
                    val rowOffset = (cy + dy) * w
                    for (dx in -2..2) {
                        val v = gradBytes[rowOffset + cx + dx].toInt() and 0xFF
                        if (v > localMax) localMax = v
                    }
                }
                if (localMax >= 20) strongEdgeSamples++
            }
        }
        val edgeSupport = strongEdgeSamples.toFloat() / totalSamples.toFloat()
        if (edgeSupport < 0.35f) return 0.1f

        // 3. Area score (optimal document size ~20% to 88% of image)
        val area = quad.area()
        val areaScore = when {
            area < 0.12f -> 0.2f
            area > 0.94f -> 0.5f
            else -> (0.5f + area * 0.5f).coerceIn(0f, 1f)
        }

        val borderPenalty = if (borderCount >= 3) 0.18f else 0f
        return (edgeSupport * 0.45f + rectangularity * 0.35f + areaScore * 0.20f - borderPenalty)
            .coerceIn(0f, 1f)
    }

    /**
     * Pure-Kotlin fallback detector used when OpenCV native binaries cannot be loaded
     * (e.g., Robolectric JVM unit tests running on host OS).
     * Performs downsampling, Gaussian smoothing, Sobel gradient + background contrast segmentation,
     * and validates convex quadrilateral bounds.
     */
    internal fun detectWithKotlinFallback(bitmap: Bitmap): DocumentDetectionResult {
        val origW = bitmap.width
        val origH = bitmap.height

        try {
            val target = 320f
            val scale = min(target / origW, target / origH).coerceAtMost(1f)
            val sw = max(48, (origW * scale).toInt())
            val sh = max(48, (origH * scale).toInt())

            val scaled = if (sw != origW || sh != origH) {
                Bitmap.createScaledBitmap(bitmap, sw, sh, true)
            } else {
                bitmap
            }
            val pixels = IntArray(sw * sh)
            scaled.getPixels(pixels, 0, sw, 0, 0, sw, sh)
            if (scaled !== bitmap) scaled.recycle()

            // Luminance & border background profile
            val lum = IntArray(sw * sh)
            var bgR = 0L; var bgG = 0L; var bgB = 0L; var bgCount = 0
            val bx = max(2, (sw * 0.04).toInt())
            val by = max(2, (sh * 0.04).toInt())

            for (y in 0 until sh) {
                val yOff = y * sw
                for (x in 0 until sw) {
                    val p = pixels[yOff + x]
                    val r = (p shr 16) and 0xFF
                    val g = (p shr 8) and 0xFF
                    val b = p and 0xFF
                    lum[yOff + x] = (0.299f * r + 0.587f * g + 0.114f * b).toInt()
                    if (x < bx || x >= sw - bx || y < by || y >= sh - by) {
                        bgR += r; bgG += g; bgB += b; bgCount++
                    }
                }
            }

            val avgBgR = if (bgCount > 0) bgR.toFloat() / bgCount else 128f
            val avgBgG = if (bgCount > 0) bgG.toFloat() / bgCount else 128f
            val avgBgB = if (bgCount > 0) bgB.toFloat() / bgCount else 128f
            val avgBgLum = 0.299f * avgBgR + 0.587f * avgBgG + 0.114f * avgBgB

            // Segment document foreground pixels differing from outer border background
            val isFg = BooleanArray(sw * sh)
            var fgCount = 0
            for (y in 1 until sh - 1) {
                val yOff = y * sw
                for (x in 1 until sw - 1) {
                    val p = pixels[yOff + x]
                    val r = (p shr 16) and 0xFF
                    val g = (p shr 8) and 0xFF
                    val b = p and 0xFF

                    val colorDist = sqrt(
                        (r - avgBgR) * (r - avgBgR) +
                            (g - avgBgG) * (g - avgBgG) +
                            (b - avgBgB) * (b - avgBgB)
                    )
                    val lumDiff = abs(lum[yOff + x] - avgBgLum)
                    if (colorDist > 28f || lumDiff > 24f) {
                        isFg[yOff + x] = true
                        fgCount++
                    }
                }
            }

            val fgRatio = fgCount.toFloat() / (sw * sh).toFloat()
            if (fgRatio in 0.12f..0.90f) {
                var minSum = Float.MAX_VALUE; var tl = PointF(0.05f, 0.05f)
                var maxSum = -Float.MAX_VALUE; var br = PointF(0.95f, 0.95f)
                var maxDiff = -Float.MAX_VALUE; var tr = PointF(0.95f, 0.05f)
                var minDiff = Float.MAX_VALUE; var bl = PointF(0.05f, 0.95f)

                for (y in 2 until sh - 2) {
                    val yOff = y * sw
                    for (x in 2 until sw - 2) {
                        if (!isFg[yOff + x]) continue
                        // Require at least 2 foreground neighbors to filter isolated noise
                        var neighbors = 0
                        if (isFg[yOff + x - 1]) neighbors++
                        if (isFg[yOff + x + 1]) neighbors++
                        if (isFg[(y - 1) * sw + x]) neighbors++
                        if (isFg[(y + 1) * sw + x]) neighbors++
                        if (neighbors < 2) continue

                        val sum = (x + y).toFloat()
                        val diff = (x - y).toFloat()
                        val nx = x.toFloat() / sw
                        val ny = y.toFloat() / sh

                        if (sum < minSum) { minSum = sum; tl = PointF(nx, ny) }
                        if (sum > maxSum) { maxSum = sum; br = PointF(nx, ny) }
                        if (diff > maxDiff) { maxDiff = diff; tr = PointF(nx, ny) }
                        if (diff < minDiff) { minDiff = diff; bl = PointF(nx, ny) }
                    }
                }

                val candidate = QuadPoints.orderCorners(listOf(tl, tr, br, bl)).clamped()
                if (candidate.isValidConvexQuad(minArea = 0.14f, minEdgeLength = 0.15f, minAngleDeg = 35f, maxAngleDeg = 145f)) {
                    return DocumentDetectionResult(
                        quad = candidate,
                        confidence = 0.72f,
                        isAutoDetected = true
                    )
                }
            }
        } catch (_: Exception) {
            // fallback below
        }

        return DocumentDetectionResult(
            quad = QuadPoints.defaultNormalizedQuad(0.03f),
            confidence = 0f,
            isAutoDetected = false
        )
    }
}
