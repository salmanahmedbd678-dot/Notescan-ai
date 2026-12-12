package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.PointF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.engine.QuadPoints
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun CropInteractiveView(
    bitmap: Bitmap,
    currentQuad: QuadPoints,
    onQuadChanged: (QuadPoints) -> Unit,
    modifier: Modifier = Modifier
) {
    // Local drag quad decouples high-frequency pointer moves from parent recomposition lag
    var localQuad by remember(bitmap) { mutableStateOf(currentQuad) }
    var activeCorner by remember(bitmap) { mutableStateOf<Int?>(null) } // 0: TL, 1: TR, 2: BR, 3: BL

    // Sync external quad changes (e.g., Auto Detect, Full Page) when user is not dragging
    LaunchedEffect(currentQuad) {
        if (activeCorner == null) {
            localQuad = currentQuad
        }
    }

    val latestOnQuadChanged by rememberUpdatedState(onQuadChanged)

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val density = LocalDensity.current
        val canvasWidth = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val canvasHeight = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        val bmpWidth = bitmap.width.toFloat().coerceAtLeast(1f)
        val bmpHeight = bitmap.height.toFloat().coerceAtLeast(1f)

        // Aspect-fit scale and image viewport offsets
        val scale = min(canvasWidth / bmpWidth, canvasHeight / bmpHeight)
        val drawnW = bmpWidth * scale
        val drawnH = bmpHeight * scale
        val offsetX = (canvasWidth - drawnW) / 2f
        val offsetY = (canvasHeight - drawnH) / 2f

        val latestDrawnW by rememberUpdatedState(drawnW)
        val latestDrawnH by rememberUpdatedState(drawnH)
        val latestOffsetX by rememberUpdatedState(offsetX)
        val latestOffsetY by rememberUpdatedState(offsetY)

        // Reuse ImageBitmap & Path instances to eliminate per-frame allocations during dragging
        val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
        val quadPath = remember { Path() }
        val loupeClipPath = remember { Path() }

        val handleRadiusPx = with(density) { 15.dp.toPx() }
        val touchHitRadiusPx = with(density) { 58.dp.toPx() }

        fun toScreen(normPt: PointF): Offset = Offset(
            x = offsetX + normPt.x * drawnW,
            y = offsetY + normPt.y * drawnH
        )

        fun toNormalized(screenPt: Offset, ox: Float, oy: Float, dw: Float, dh: Float): PointF {
            val nx = ((screenPt.x - ox) / dw).coerceIn(0f, 1f)
            val ny = ((screenPt.y - oy) / dh).coerceIn(0f, 1f)
            return PointF(nx, ny)
        }

        fun updateCornerSafely(baseQuad: QuadPoints, cornerIdx: Int, targetNorm: PointF): QuadPoints {
            fun withCorner(pt: PointF): QuadPoints = when (cornerIdx) {
                0 -> baseQuad.copy(topLeft = pt)
                1 -> baseQuad.copy(topRight = pt)
                2 -> baseQuad.copy(bottomRight = pt)
                3 -> baseQuad.copy(bottomLeft = pt)
                else -> baseQuad
            }

            val direct = withCorner(targetNorm)
            if (direct.isValidConvexQuad(minArea = 0.01f, minEdgeLength = 0.04f, minAngleDeg = 18f, maxAngleDeg = 165f)) {
                return direct
            }

            // Slide smoothly along valid axis if dragging rapidly tries to cross an edge
            val prevPt = baseQuad.asList()[cornerIdx]
            val tryX = withCorner(PointF(targetNorm.x, prevPt.y))
            if (tryX.isValidConvexQuad(minArea = 0.01f, minEdgeLength = 0.04f, minAngleDeg = 18f, maxAngleDeg = 165f)) {
                return tryX
            }
            val tryY = withCorner(PointF(prevPt.x, targetNorm.y))
            if (tryY.isValidConvexQuad(minArea = 0.01f, minEdgeLength = 0.04f, minAngleDeg = 18f, maxAngleDeg = 165f)) {
                return tryY
            }
            return baseQuad
        }

        val screenTL = toScreen(localQuad.topLeft)
        val screenTR = toScreen(localQuad.topRight)
        val screenBR = toScreen(localQuad.bottomRight)
        val screenBL = toScreen(localQuad.bottomLeft)

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                // Key ONLY on bitmap so active drag coroutines never restart mid-gesture!
                .pointerInput(bitmap) {
                    var grabOffset = Offset.Zero

                    detectDragGestures(
                        onDragStart = { startOffset ->
                            val ox = latestOffsetX
                            val oy = latestOffsetY
                            val dw = latestDrawnW
                            val dh = latestDrawnH

                            val pts = localQuad.asList().map { p ->
                                Offset(ox + p.x * dw, oy + p.y * dh)
                            }
                            val nearestIdx = pts.indices.minByOrNull { idx ->
                                hypot(
                                    (pts[idx].x - startOffset.x).toDouble(),
                                    (pts[idx].y - startOffset.y).toDouble()
                                )
                            }
                            if (nearestIdx != null) {
                                val dist = hypot(
                                    (pts[nearestIdx].x - startOffset.x).toDouble(),
                                    (pts[nearestIdx].y - startOffset.y).toDouble()
                                )
                                if (dist <= touchHitRadiusPx) {
                                    activeCorner = nearestIdx
                                    // Preserve finger-to-handle delta so handle never jumps under thumb
                                    grabOffset = pts[nearestIdx] - startOffset
                                }
                            }
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val corner = activeCorner ?: return@detectDragGestures
                            val adjustedScreenPos = change.position + grabOffset
                            val normPt = toNormalized(
                                screenPt = adjustedScreenPos,
                                ox = latestOffsetX,
                                oy = latestOffsetY,
                                dw = latestDrawnW,
                                dh = latestDrawnH
                            )

                            val nextQuad = updateCornerSafely(localQuad, corner, normPt)
                            if (nextQuad !== localQuad) {
                                localQuad = nextQuad
                                latestOnQuadChanged(nextQuad)
                            }
                        },
                        onDragEnd = {
                            activeCorner = null
                            grabOffset = Offset.Zero
                            latestOnQuadChanged(localQuad)
                        },
                        onDragCancel = {
                            activeCorner = null
                            grabOffset = Offset.Zero
                        }
                    )
                }
        ) {
            val drawnWInt = drawnW.roundToInt().coerceAtLeast(1)
            val drawnHInt = drawnH.roundToInt().coerceAtLeast(1)
            val offsetXInt = offsetX.roundToInt()
            val offsetYInt = offsetY.roundToInt()

            // 1. Draw base photo
            drawImage(
                image = imageBitmap,
                dstOffset = IntOffset(offsetXInt, offsetYInt),
                dstSize = IntSize(drawnWInt, drawnHInt)
            )

            // 2. Build quad boundary path
            quadPath.reset()
            quadPath.moveTo(screenTL.x, screenTL.y)
            quadPath.lineTo(screenTR.x, screenTR.y)
            quadPath.lineTo(screenBR.x, screenBR.y)
            quadPath.lineTo(screenBL.x, screenBL.y)
            quadPath.close()

            // Dim region outside the selected crop quad so paper boundary stands out
            clipPath(path = quadPath, clipOp = ClipOp.Difference) {
                drawRect(
                    color = Color(0x66000000),
                    topLeft = Offset(offsetX, offsetY),
                    size = androidx.compose.ui.geometry.Size(drawnW, drawnH)
                )
            }

            // Crisp crop border connecting all 4 corners
            drawPath(
                path = quadPath,
                color = Color(0xFF3B82F6),
                style = Stroke(width = with(density) { 2.5.dp.toPx() })
            )

            // 3. Draw Corner Handles
            val corners = listOf(screenTL, screenTR, screenBR, screenBL)
            corners.forEachIndexed { index, pt ->
                val isActive = activeCorner == index
                val outerR = if (isActive) handleRadiusPx * 1.25f else handleRadiusPx
                // Subtle dark halo for visibility on white paper
                drawCircle(
                    color = Color(0x55000000),
                    radius = outerR + with(density) { 2.dp.toPx() },
                    center = pt
                )
                // Primary blue ring
                drawCircle(
                    color = if (isActive) Color(0xFF1D4ED8) else Color(0xFF2563EB),
                    radius = outerR,
                    center = pt
                )
                // White center dot
                drawCircle(
                    color = Color.White,
                    radius = with(density) { 5.5.dp.toPx() },
                    center = pt
                )
            }

            // 4. Zero-lag GPU-accelerated Magnifying Loupe synchronized to exact active corner position
            val cornerIndex = activeCorner
            if (cornerIndex != null) {
                val cornerScreenPos = corners[cornerIndex]
                drawMagnifyingLens(
                    cornerScreenPos = cornerScreenPos,
                    imageBitmap = imageBitmap,
                    offsetX = offsetX,
                    offsetY = offsetY,
                    drawnW = drawnW,
                    drawnH = drawnH,
                    quadCorners = corners,
                    loupeClipPath = loupeClipPath,
                    density = density
                )
            }
        }
    }
}

/**
 * Renders a GPU-accelerated, zero-lag 2.5x magnifying lens centered EXACTLY on [cornerScreenPos].
 * Because it uses canvas matrix transforms over the cached [imageBitmap], there are zero bitmap
 * allocations during dragging and zero edge-clamping crosshair drift near any image border.
 */
private fun DrawScope.drawMagnifyingLens(
    cornerScreenPos: Offset,
    imageBitmap: ImageBitmap,
    offsetX: Float,
    offsetY: Float,
    drawnW: Float,
    drawnH: Float,
    quadCorners: List<Offset>,
    loupeClipPath: Path,
    density: androidx.compose.ui.unit.Density
) {
    val loupeRadius = with(density) { 58.dp.toPx() }
    val margin = with(density) { 16.dp.toPx() }
    val fingerClearance = with(density) { 74.dp.toPx() }

    // Smart edge positioning: above handle by default; flip below if near top edge
    val preferredAboveY = cornerScreenPos.y - loupeRadius - fingerClearance
    val preferredBelowY = cornerScreenPos.y + loupeRadius + fingerClearance
    val loupeY = if (preferredAboveY >= loupeRadius + margin) {
        preferredAboveY
    } else {
        preferredBelowY.coerceAtMost(size.height - loupeRadius - margin)
    }
    val loupeX = cornerScreenPos.x.coerceIn(loupeRadius + margin, max(loupeRadius + margin, size.width - loupeRadius - margin))
    val loupeCenter = Offset(loupeX, loupeY)

    val zoomFactor = 2.5f

    loupeClipPath.reset()
    loupeClipPath.addOval(Rect(center = loupeCenter, radius = loupeRadius))

    // Drop shadow behind loupe
    drawCircle(
        color = Color(0x77000000),
        radius = loupeRadius + with(density) { 4.dp.toPx() },
        center = loupeCenter + Offset(0f, with(density) { 3.dp.toPx() })
    )

    // Clipped zoomed view: cornerScreenPos is mathematically guaranteed to land at loupeCenter
    clipPath(loupeClipPath) {
        // Dark background when peeking past image borders
        drawRect(
            color = Color(0xFF0B192C),
            topLeft = Offset(loupeCenter.x - loupeRadius, loupeCenter.y - loupeRadius),
            size = androidx.compose.ui.geometry.Size(loupeRadius * 2f, loupeRadius * 2f)
        )

        withTransform({
            translate(left = loupeCenter.x, top = loupeCenter.y)
            scale(scaleX = zoomFactor, scaleY = zoomFactor, pivot = Offset.Zero)
            translate(left = offsetX - cornerScreenPos.x, top = offsetY - cornerScreenPos.y)
        }) {
            drawImage(
                image = imageBitmap,
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(drawnW.roundToInt().coerceAtLeast(1), drawnH.roundToInt().coerceAtLeast(1))
            )

            // Draw faint zoomed crop lines in local image coordinates so user aligns exact corner
            val strokeW = with(density) { 1.2.dp.toPx() }
            for (i in 0 until 4) {
                val a = quadCorners[i] - Offset(offsetX, offsetY)
                val b = quadCorners[(i + 1) % 4] - Offset(offsetX, offsetY)
                drawLine(
                    color = Color(0xAA60A5FA),
                    start = a,
                    end = b,
                    strokeWidth = strokeW
                )
            }
        }
    }

    // Outer white + blue ring
    drawCircle(
        color = Color.White,
        radius = loupeRadius + with(density) { 1.5.dp.toPx() },
        center = loupeCenter,
        style = Stroke(width = with(density) { 3.dp.toPx() })
    )
    drawCircle(
        color = Color(0xFF2563EB),
        radius = loupeRadius,
        center = loupeCenter,
        style = Stroke(width = with(density) { 3.dp.toPx() })
    )

    // Precision Crosshair at exact loupeCenter (synchronized with active corner pixel)
    val crosshairLen = with(density) { 14.dp.toPx() }
    val crosshairStroke = with(density) { 1.8.dp.toPx() }
    drawLine(
        color = Color(0xFFEF4444),
        start = Offset(loupeCenter.x - crosshairLen, loupeCenter.y),
        end = Offset(loupeCenter.x + crosshairLen, loupeCenter.y),
        strokeWidth = crosshairStroke
    )
    drawLine(
        color = Color(0xFFEF4444),
        start = Offset(loupeCenter.x, loupeCenter.y - crosshairLen),
        end = Offset(loupeCenter.x, loupeCenter.y + crosshairLen),
        strokeWidth = crosshairStroke
    )
    drawCircle(
        color = Color(0xFFEF4444),
        radius = with(density) { 2.5.dp.toPx() },
        center = loupeCenter
    )
}
