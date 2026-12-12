package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.engine.ImageUtils
import com.example.ui.components.GlassTone
import com.example.ui.components.LiquidGlassBackground
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassDialog
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.theme.Amber500
import com.example.ui.theme.Blue400
import com.example.ui.theme.Blue500
import com.example.ui.theme.Blue600
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Rose500
import com.example.ui.theme.Slate400
import com.example.ui.viewmodel.ScanSessionViewModel
import com.example.ui.viewmodel.ScannedPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.Executors

@Composable
fun CameraScanScreen(
    viewModel: ScanSessionViewModel,
    onCancelAndExit: () -> Unit,
    onFinishScanning: () -> Unit,
    onOpenGalleryPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsState()

    var showDiscardDialog by remember { mutableStateOf(false) }
    var inspectingPageIndex by remember { mutableStateOf<Int?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val handleCancelRequest = {
        when {
            uiState.retakingPageIndex != null && uiState.newlyAddedCount == 0 && uiState.sessionBaselinePageIds.isNotEmpty() -> {
                viewModel.cancelRetakingPage()
                onCancelAndExit()
            }
            uiState.newlyAddedCount > 0 -> {
                showDiscardDialog = true
            }
            else -> {
                viewModel.cancelRetakingPage()
                onCancelAndExit()
            }
        }
    }

    BackHandler { handleCancelRequest() }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasCameraPermission = isGranted
    }

    // Flash mode: 0: Auto, 1: On, 2: Off
    var flashMode by remember { mutableIntStateOf(0) }
    var imageCapture: ImageCapture? by remember { mutableStateOf(null) }
    var camera: Camera? by remember { mutableStateOf(null) }
    var isTakingShutterFrame by remember { mutableStateOf(false) }
    val captureExecutor = remember { Executors.newSingleThreadExecutor() }
    val shutterFlashAlpha = remember { Animatable(0f) }
    val stripListState = rememberLazyListState()

    DisposableEffect(Unit) {
        onDispose {
            captureExecutor.shutdown()
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Smoothly auto-scroll batch thumbnail strip to the newest captured page
    LaunchedEffect(uiState.pages.size) {
        if (uiState.pages.isNotEmpty()) {
            stripListState.animateScrollToItem(uiState.pages.size - 1)
        }
    }

    // Scanner beam animation
    val transition = rememberInfiniteTransition(label = "scanner_beam")
    val beamProgress by transition.animateFloat(
        initialValue = 0.12f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "beam_pos"
    )

    val retakingIdx = uiState.retakingPageIndex

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (hasCameraPermission) {
            // Live full-bleed CameraX Preview
            AndroidView(
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }

                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        try {
                            val cameraProvider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }

                            val capture = ImageCapture.Builder()
                                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                .setJpegQuality(92)
                                .setFlashMode(
                                    when (flashMode) {
                                        1 -> ImageCapture.FLASH_MODE_ON
                                        2 -> ImageCapture.FLASH_MODE_OFF
                                        else -> ImageCapture.FLASH_MODE_AUTO
                                    }
                                )
                                .build()
                            imageCapture = capture

                            cameraProvider.unbindAll()
                            camera = cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                capture
                            )
                            cameraError = null
                        } catch (e: Exception) {
                            cameraError = "Unable to start camera preview. Try importing photos from your gallery."
                        }
                    }, ContextCompat.getMainExecutor(ctx))

                    previewView
                },
                modifier = Modifier.fillMaxSize()
            )

            // Document Guideline Overlay with offscreen clear cutout & soft laser beam
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            ) {
                val canvasW = size.width
                val canvasH = size.height

                val frameW = canvasW * 0.84f
                val maxFrameH = canvasH * (if (uiState.pages.isNotEmpty()) 0.48f else 0.58f)
                val frameH = (frameW * 1.36f).coerceAtMost(maxFrameH)
                val frameLeft = (canvasW - frameW) / 2f
                val frameTop = (canvasH - frameH) * 0.34f

                drawRect(color = Color(0x59040B16), size = size)

                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = Offset(frameLeft, frameTop),
                    size = Size(frameW, frameH),
                    cornerRadius = CornerRadius(20.dp.toPx()),
                    blendMode = BlendMode.Clear
                )

                val strokeW = 3.5.dp.toPx()
                val cornerLen = 28.dp.toPx()
                val bracketColor = if (retakingIdx != null) Amber500 else Blue400

                // Top-Left
                drawLine(bracketColor, Offset(frameLeft, frameTop), Offset(frameLeft + cornerLen, frameTop), strokeW)
                drawLine(bracketColor, Offset(frameLeft, frameTop), Offset(frameLeft, frameTop + cornerLen), strokeW)
                // Top-Right
                drawLine(bracketColor, Offset(frameLeft + frameW, frameTop), Offset(frameLeft + frameW - cornerLen, frameTop), strokeW)
                drawLine(bracketColor, Offset(frameLeft + frameW, frameTop), Offset(frameLeft + frameW, frameTop + cornerLen), strokeW)
                // Bottom-Right
                drawLine(bracketColor, Offset(frameLeft + frameW, frameTop + frameH), Offset(frameLeft + frameW - cornerLen, frameTop + frameH), strokeW)
                drawLine(bracketColor, Offset(frameLeft + frameW, frameTop + frameH), Offset(frameLeft + frameW, frameTop + frameH - cornerLen), strokeW)
                // Bottom-Left
                drawLine(bracketColor, Offset(frameLeft, frameTop + frameH), Offset(frameLeft + cornerLen, frameTop + frameH), strokeW)
                drawLine(bracketColor, Offset(frameLeft, frameTop + frameH), Offset(frameLeft, frameTop + frameH - cornerLen), strokeW)

                val beamY = frameTop + frameH * beamProgress
                drawLine(
                    color = bracketColor.copy(alpha = 0.72f),
                    start = Offset(frameLeft + 10.dp.toPx(), beamY),
                    end = Offset(frameLeft + frameW - 10.dp.toPx(), beamY),
                    strokeWidth = 2.5.dp.toPx()
                )
            }

            // Crisp instantaneous shutter flash feedback
            if (shutterFlashAlpha.value > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = shutterFlashAlpha.value))
                )
            }

            // Camera initialization error fallback pill
            cameraError?.let { errorMsg ->
                LiquidGlassSurface(
                    tone = GlassTone.DARK,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 28.dp)
                ) {
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PureWhite,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }

            // Top Floating Liquid Glass Control Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassIconButton(
                    onClick = handleCancelRequest,
                    icon = if (uiState.newlyAddedCount > 0) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = if (uiState.newlyAddedCount > 0) "Cancel Scanning" else "Back",
                    darkTone = true,
                    modifier = Modifier.testTag("camera_cancel_btn")
                )

                LiquidGlassPill(
                    darkTone = true,
                    selected = retakingIdx != null,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp)
                ) {
                    if (retakingIdx != null) {
                        Text(
                            text = "Retaking Page ${retakingIdx + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Amber500,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Cancel",
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.16f))
                                .clickable { viewModel.cancelRetakingPage() }
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    } else {
                        Text(
                            text = if (uiState.pages.isEmpty()) "Batch Scan Ready"
                            else "Batch Mode • ${uiState.pages.size} page${if (uiState.pages.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = PureWhite,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("camera_batch_count_badge")
                        )
                    }
                }

                LiquidGlassIconButton(
                    onClick = {
                        flashMode = (flashMode + 1) % 3
                        imageCapture?.flashMode = when (flashMode) {
                            1 -> ImageCapture.FLASH_MODE_ON
                            2 -> ImageCapture.FLASH_MODE_OFF
                            else -> ImageCapture.FLASH_MODE_AUTO
                        }
                    },
                    icon = when (flashMode) {
                        1 -> Icons.Default.FlashOn
                        2 -> Icons.Default.FlashOff
                        else -> Icons.Default.FlashAuto
                    },
                    contentDescription = "Toggle Flash",
                    darkTone = true,
                    tint = if (flashMode == 1) Amber500 else PureWhite,
                    modifier = Modifier.testTag("camera_flash_btn")
                )
            }

            // Bottom Floating Continuous Batch Strip + Controls Dock
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Live Batch Thumbnail Strip
                AnimatedVisibility(
                    visible = uiState.pages.isNotEmpty(),
                    enter = fadeIn() + expandVertically(animationSpec = spring()),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    LiquidGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        shape = RoundedCornerShape(24.dp),
                        tone = GlassTone.DARK,
                        shadowElevation = 18.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${uiState.pages.size} Page${if (uiState.pages.size == 1) "" else "s"} Captured",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = PureWhite
                                    )
                                    if (uiState.pendingProcessingCount > 0) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        CircularProgressIndicator(
                                            color = Blue400,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = "Tap page to retake",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Slate400
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            LazyRow(
                                state = stripListState,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("batch_thumbnail_strip")
                            ) {
                                itemsIndexed(
                                    items = uiState.pages,
                                    key = { _, page -> page.id }
                                ) { index, page ->
                                    BatchThumbnailTile(
                                        index = index,
                                        page = page,
                                        isRetaking = retakingIdx == index,
                                        onInspect = { inspectingPageIndex = index },
                                        onDelete = { viewModel.deletePage(index) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Camera Dock: Gallery | Shutter | Finish Scanning
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(30.dp),
                    tone = GlassTone.DARK,
                    shadowElevation = 20.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Multi-select Gallery button
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(88.dp)
                        ) {
                            LiquidGlassIconButton(
                                onClick = onOpenGalleryPicker,
                                icon = Icons.Default.Collections,
                                contentDescription = "Import Photos from Gallery",
                                darkTone = true,
                                size = 50.dp,
                                iconSize = 24.dp,
                                modifier = Modifier.testTag("gallery_import_btn")
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "Gallery",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.82f)
                            )
                        }

                        // Continuous Shutter Capture Button
                        Box(
                            modifier = Modifier
                                .size(78.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .border(
                                    width = 3.5.dp,
                                    color = if (retakingIdx != null) Amber500 else PureWhite,
                                    shape = CircleShape
                                )
                                .clickable(enabled = !isTakingShutterFrame && cameraError == null) {
                                    val capture = imageCapture ?: return@clickable
                                    isTakingShutterFrame = true
                                    val captureToken = UUID.randomUUID().toString()

                                    // Brief shutter flash immediately on trigger
                                    scope.launch {
                                        shutterFlashAlpha.snapTo(0.55f)
                                        shutterFlashAlpha.animateTo(0f, animationSpec = tween(160))
                                    }

                                    capture.takePicture(
                                        captureExecutor,
                                        object : ImageCapture.OnImageCapturedCallback() {
                                            override fun onCaptureSuccess(image: ImageProxy) {
                                                val bmp = try {
                                                    imageProxyToBitmap(image)
                                                } finally {
                                                    image.close()
                                                }
                                                scope.launch(Dispatchers.Main) {
                                                    if (bmp != null) {
                                                        // Always add continuously to session & stay on live camera preview
                                                        viewModel.addCapturedImage(
                                                            bitmap = bmp,
                                                            proceedToCrop = false,
                                                            captureToken = captureToken
                                                        )
                                                    } else {
                                                        Toast.makeText(
                                                            context,
                                                            "Could not read captured image. Please try again.",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                    isTakingShutterFrame = false
                                                }
                                            }

                                            override fun onError(exception: ImageCaptureException) {
                                                scope.launch(Dispatchers.Main) {
                                                    isTakingShutterFrame = false
                                                    Toast.makeText(
                                                        context,
                                                        "Capture failed. Hold steady and retry.",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                        }
                                    )
                                }
                                .testTag("camera_shutter_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isTakingShutterFrame) {
                                CircularProgressIndicator(
                                    color = if (retakingIdx != null) Amber500 else Blue400,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(36.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(CircleShape)
                                        .background(if (retakingIdx != null) Amber500 else PureWhite)
                                )
                            }
                        }

                        // Clear Finish Scanning action
                        Box(
                            modifier = Modifier.width(88.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (uiState.pages.isNotEmpty()) {
                                LiquidGlassButton(
                                    onClick = {
                                        viewModel.cancelRetakingPage()
                                        onFinishScanning()
                                    },
                                    accent = true,
                                    shape = RoundedCornerShape(20.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("finish_scanning_btn")
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = PureWhite,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Finish",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PureWhite,
                                            maxLines = 1
                                        )
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.size(50.dp))
                            }
                        }
                    }
                }

                // Explicit accessible full-label "Finish Scanning" pill once pages are queued
                AnimatedVisibility(
                    visible = uiState.pages.isNotEmpty(),
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    LiquidGlassButton(
                        onClick = {
                            viewModel.cancelRetakingPage()
                            onFinishScanning()
                        },
                        accent = true,
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .height(48.dp)
                            .testTag("finish_scanning_primary_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = PureWhite,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Finish Scanning (${uiState.pages.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite
                        )
                    }
                }
            }
        } else {
            // Permission Request Liquid Glass Screen
            LiquidGlassBackground(darkTone = true, modifier = Modifier.fillMaxSize()) {
                LiquidGlassIconButton(
                    onClick = handleCancelRequest,
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    darkTone = true,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .padding(16.dp)
                )

                LiquidGlassSurface(
                    tone = GlassTone.DARK,
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(28.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(28.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(Blue500.copy(alpha = 0.22f))
                                .border(1.dp, Blue400.copy(alpha = 0.5f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoCamera,
                                contentDescription = null,
                                tint = Blue400,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(18.dp))
                        Text(
                            text = "Camera Permission Required",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "NoteScan AI uses your camera to continuously scan and perspective-correct notes, textbooks, and documents.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate400,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(22.dp))
                        LiquidGlassButton(
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            accent = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Grant Permission", fontWeight = FontWeight.Bold, color = PureWhite)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        LiquidGlassButton(
                            onClick = onOpenGalleryPicker,
                            accent = false,
                            darkTone = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.Collections, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Pick Photos from Gallery", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    // Batch Thumbnail Quick Preview Dialog (Retake / Delete)
    val inspectedIdx = inspectingPageIndex
    val inspectedPage = inspectedIdx?.let { uiState.pages.getOrNull(it) }
    if (inspectedIdx != null && inspectedPage != null) {
        val imgBmp = remember(inspectedPage.enhancedBitmap) { inspectedPage.enhancedBitmap.asImageBitmap() }
        LiquidGlassDialog(
            onDismissRequest = { inspectingPageIndex = null },
            darkTone = true
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Page ${inspectedIdx + 1} of ${uiState.pages.size}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite
                    )
                    LiquidGlassIconButton(
                        onClick = { inspectingPageIndex = null },
                        icon = Icons.Default.Close,
                        contentDescription = "Close preview",
                        darkTone = true,
                        size = 40.dp,
                        iconSize = 18.dp
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF0A1426))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = imgBmp,
                        contentDescription = "Page ${inspectedIdx + 1} preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                    )
                    if (inspectedPage.isProcessing) {
                        CircularProgressIndicator(color = Blue400)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidGlassButton(
                        onClick = {
                            viewModel.deletePage(inspectedIdx)
                            inspectingPageIndex = null
                        },
                        accent = false,
                        darkTone = true,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("batch_preview_delete_btn")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = Rose500, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete", color = Rose500, fontWeight = FontWeight.SemiBold)
                    }
                    LiquidGlassButton(
                        onClick = {
                            viewModel.startRetakingPage(inspectedIdx)
                            inspectingPageIndex = null
                        },
                        accent = true,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("batch_preview_retake_btn")
                    ) {
                        Icon(Icons.Default.Replay, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Retake", color = PureWhite, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // Cancel Batch Confirmation Dialog
    if (showDiscardDialog) {
        val countToDiscard = uiState.newlyAddedCount
        val isAppendingVisit = uiState.sessionBaselinePageIds.isNotEmpty()
        LiquidGlassDialog(
            onDismissRequest = { showDiscardDialog = false },
            darkTone = true
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(Rose500.copy(alpha = 0.2f))
                        .border(1.dp, Rose500.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = Rose500,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = if (isAppendingVisit) "Discard New Pages?" else "Discard Scanning Session?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = PureWhite,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "You have $countToDiscard unsaved page${if (countToDiscard == 1) "" else "s"} captured in this batch. Discarding cannot be undone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate400,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidGlassButton(
                        onClick = { showDiscardDialog = false },
                        accent = false,
                        darkTone = true,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("discard_cancel_btn")
                    ) {
                        Text("Keep Scanning", fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Rose500)
                            .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                            .clickable {
                                showDiscardDialog = false
                                viewModel.discardCameraVisitPages()
                                onCancelAndExit()
                            }
                            .testTag("discard_confirm_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Discard", fontWeight = FontWeight.Bold, color = PureWhite)
                    }
                }
            }
        }
    }
}

@Composable
private fun BatchThumbnailTile(
    index: Int,
    page: ScannedPage,
    isRetaking: Boolean,
    onInspect: () -> Unit,
    onDelete: () -> Unit
) {
    val thumbBmp = remember(page.thumbnailBitmap) { page.thumbnailBitmap.asImageBitmap() }

    Box(
        modifier = Modifier
            .size(width = 62.dp, height = 78.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0A1426))
            .border(
                width = if (isRetaking) 2.2.dp else 1.2.dp,
                color = if (isRetaking) Amber500 else Color.White.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onInspect)
            .testTag("batch_thumb_$index")
    ) {
        Image(
            bitmap = thumbBmp,
            contentDescription = "Captured page ${index + 1}",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        if (page.isProcessing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x66060E1B)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = Blue400,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Page number badge
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(4.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (isRetaking) Amber500 else Color(0xCC060E1B))
                .padding(horizontal = 5.dp, vertical = 1.dp)
        ) {
            Text(
                text = "${index + 1}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = PureWhite
            )
        }

        // Quick delete badge
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(3.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(Color(0xCC0F172A))
                .border(0.8.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                .clickable(onClick = onDelete)
                .testTag("batch_thumb_delete_$index"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Remove page ${index + 1}",
                tint = PureWhite,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

/**
 * Converts CameraX ImageProxy to a properly EXIF/rotation-oriented high-resolution Bitmap.
 */
private fun imageProxyToBitmap(image: ImageProxy): Bitmap? {
    val plane = image.planes[0]
    val buffer = plane.buffer
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    return ImageUtils.decodeBytesWithExif(bytes, extraRotationDegrees = image.imageInfo.rotationDegrees)
}
