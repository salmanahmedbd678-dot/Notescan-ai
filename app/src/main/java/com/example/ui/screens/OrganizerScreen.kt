package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.ui.components.GlassTone
import com.example.ui.components.LiquidGlassBackground
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.theme.Blue400
import com.example.ui.theme.Blue500
import com.example.ui.theme.Blue600
import com.example.ui.theme.Navy900
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Rose500
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate500
import com.example.ui.viewmodel.ScanSessionViewModel

@Composable
fun OrganizerScreen(
    viewModel: ScanSessionViewModel,
    onBackToCamera: () -> Unit,
    onAddMoreFromCamera: () -> Unit,
    onAddMoreFromGallery: () -> Unit,
    onEditCrop: (Int) -> Unit,
    onEditEnhance: (Int) -> Unit,
    onProceedToPdf: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBackToCamera() }

    val darkTheme = isSystemInDarkTheme()
    val uiState by viewModel.uiState.collectAsState()
    val gridState = rememberLazyGridState()
    var showAddMenu by remember { mutableStateOf(false) }

    // Long-press drag-and-drop reorder state tracked by stable page ID
    var draggedPageId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }

    // If the user removes the last page in the batch, smoothly return to camera scanner
    LaunchedEffect(uiState.pages.size) {
        if (uiState.pages.isEmpty() && !uiState.isImportingGallery) {
            onBackToCamera()
        }
    }

    val titleColor = if (darkTheme) PureWhite else Navy900
    val subtitleColor = if (darkTheme) Slate400 else Slate500
    val iconNeutral = if (darkTheme) Slate200 else Navy900.copy(alpha = 0.8f)

    LiquidGlassBackground(
        darkTone = darkTheme,
        modifier = modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Floating Liquid Glass App Bar
            LiquidGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                shape = RoundedCornerShape(24.dp),
                tone = if (darkTheme) GlassTone.DARK else GlassTone.LIGHT,
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidGlassIconButton(
                        onClick = onBackToCamera,
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Camera",
                        darkTone = darkTheme,
                        size = 44.dp
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Page Organizer",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = titleColor
                        )
                        Text(
                            text = if (uiState.pendingProcessingCount > 0) {
                                "${uiState.pages.size} pages • Processing ${uiState.pendingProcessingCount}..."
                            } else {
                                "${uiState.pages.size} page${if (uiState.pages.size == 1) "" else "s"} • Hold & drag to reorder"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = subtitleColor
                        )
                    }

                    Box {
                        LiquidGlassIconButton(
                            onClick = { showAddMenu = true },
                            icon = Icons.Default.Add,
                            contentDescription = "Add more pages",
                            darkTone = darkTheme,
                            tint = if (darkTheme) Blue400 else Blue600,
                            size = 44.dp,
                            modifier = Modifier.testTag("add_page_top_btn")
                        )

                        DropdownMenu(
                            expanded = showAddMenu,
                            onDismissRequest = { showAddMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Scan with Camera") },
                                leadingIcon = { Icon(Icons.Default.CameraAlt, contentDescription = null) },
                                onClick = {
                                    showAddMenu = false
                                    onAddMoreFromCamera()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Import from Gallery") },
                                leadingIcon = { Icon(Icons.Default.Collections, contentDescription = null) },
                                onClick = {
                                    showAddMenu = false
                                    onAddMoreFromGallery()
                                }
                            )
                        }
                    }
                }
            }

            // Responsive Drag-and-Drop Page Grid
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(minSize = 158.dp),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { startOffset ->
                                val hit = gridState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                                    item.index in uiState.pages.indices &&
                                        startOffset.x >= item.offset.x &&
                                        startOffset.x <= item.offset.x + item.size.width &&
                                        startOffset.y >= item.offset.y &&
                                        startOffset.y <= item.offset.y + item.size.height
                                }
                                if (hit != null) {
                                    draggedPageId = uiState.pages.getOrNull(hit.index)?.id
                                    dragOffset = Offset.Zero
                                }
                            },
                            onDrag = { change, amount ->
                                val activeId = draggedPageId ?: return@detectDragGesturesAfterLongPress
                                change.consume()
                                dragOffset += amount

                                val currentIdx = uiState.pages.indexOfFirst { it.id == activeId }
                                if (currentIdx == -1) return@detectDragGesturesAfterLongPress
                                val draggedInfo = gridState.layoutInfo.visibleItemsInfo
                                    .firstOrNull { it.index == currentIdx }
                                    ?: return@detectDragGesturesAfterLongPress

                                val centerX = draggedInfo.offset.x + draggedInfo.size.width / 2f + dragOffset.x
                                val centerY = draggedInfo.offset.y + draggedInfo.size.height / 2f + dragOffset.y

                                val target = gridState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                                    item.index != currentIdx &&
                                        item.index in uiState.pages.indices &&
                                        centerX >= item.offset.x &&
                                        centerX <= item.offset.x + item.size.width &&
                                        centerY >= item.offset.y &&
                                        centerY <= item.offset.y + item.size.height
                                }
                                if (target != null) {
                                    val deltaX = (target.offset.x - draggedInfo.offset.x).toFloat()
                                    val deltaY = (target.offset.y - draggedInfo.offset.y).toFloat()
                                    viewModel.movePage(currentIdx, target.index)
                                    dragOffset -= Offset(deltaX, deltaY)
                                }
                            },
                            onDragEnd = {
                                draggedPageId = null
                                dragOffset = Offset.Zero
                            },
                            onDragCancel = {
                                draggedPageId = null
                                dragOffset = Offset.Zero
                            }
                        )
                    }
                    .testTag("organizer_pages_grid")
            ) {
                itemsIndexed(uiState.pages, key = { _, page -> page.id }) { index, page ->
                    val imageBitmap = remember(page.thumbnailBitmap) { page.thumbnailBitmap.asImageBitmap() }
                    val isDragging = draggedPageId == page.id
                    val scale by animateFloatAsState(
                        targetValue = if (isDragging) 1.045f else 1f,
                        label = "drag_scale"
                    )
                    val elevation by animateDpAsState(
                        targetValue = if (isDragging) 24.dp else 8.dp,
                        label = "drag_elevation"
                    )
                    val activeBorder = if (isDragging) {
                        Brush.linearGradient(listOf(Blue400, Blue600))
                    } else null

                    LiquidGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        tone = if (darkTheme) GlassTone.DARK else GlassTone.LIGHT,
                        shadowElevation = elevation,
                        borderWidth = if (isDragging) 2.dp else 1.dp,
                        borderBrushOverride = activeBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDragging) 10f else 0f)
                            .graphicsLayer {
                                translationX = if (isDragging) dragOffset.x else 0f
                                translationY = if (isDragging) dragOffset.y else 0f
                                scaleX = scale
                                scaleY = scale
                                alpha = if (isDragging) 0.96f else 1f
                            }
                            .testTag("organizer_page_card_$index")
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            // Thumbnail Preview with page badge & drag indicator
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(172.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (darkTheme) Color(0xFF0A1426) else Color(0xFFEFF4FB))
                                    .border(
                                        0.75.dp,
                                        if (darkTheme) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.9f),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable(enabled = !page.isProcessing) {
                                        viewModel.setCurrentEditingIndex(index)
                                        onEditEnhance(index)
                                    }
                            ) {
                                Image(
                                    bitmap = imageBitmap,
                                    contentDescription = "Page ${index + 1}",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(4.dp)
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
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }

                                // Page number glass badge
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xCC0B1526))
                                        .border(0.75.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "Page ${index + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = PureWhite
                                    )
                                }

                                // Subtle drag grip badge
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .clip(CircleShape)
                                        .background(Color(0x880B1526))
                                        .padding(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DragIndicator,
                                        contentDescription = "Long press to reorder page ${index + 1}",
                                        tint = PureWhite.copy(alpha = 0.9f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Compact icon row: Left, Rotate, Duplicate, Right, Delete
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { viewModel.movePage(index, index - 1) },
                                    enabled = index > 0,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ArrowBackIosNew,
                                        contentDescription = "Move Left",
                                        tint = if (index > 0) Blue500 else subtitleColor.copy(alpha = 0.35f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }

                                IconButton(
                                    onClick = { viewModel.rotatePage(index, 90f) },
                                    enabled = !page.isProcessing,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.RotateRight,
                                        contentDescription = "Rotate Page ${index + 1}",
                                        tint = iconNeutral,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                IconButton(
                                    onClick = { viewModel.duplicatePage(index) },
                                    enabled = !page.isProcessing,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Duplicate Page ${index + 1}",
                                        tint = iconNeutral,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                IconButton(
                                    onClick = { viewModel.movePage(index, index + 1) },
                                    enabled = index < uiState.pages.size - 1,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ArrowForwardIos,
                                        contentDescription = "Move Right",
                                        tint = if (index < uiState.pages.size - 1) Blue500 else subtitleColor.copy(alpha = 0.35f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }

                                IconButton(
                                    onClick = { viewModel.deletePage(index) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete Page ${index + 1}",
                                        tint = Rose500,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // Independent Crop & Filter pill buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                LiquidGlassPill(
                                    darkTone = darkTheme,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 7.dp),
                                    onClick = if (!page.isProcessing) {
                                        {
                                            viewModel.setCurrentEditingIndex(index)
                                            onEditCrop(index)
                                        }
                                    } else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("edit_crop_page_$index")
                                ) {
                                    Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Crop", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                }

                                LiquidGlassPill(
                                    darkTone = darkTheme,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 7.dp),
                                    onClick = if (!page.isProcessing) {
                                        {
                                            viewModel.setCurrentEditingIndex(index)
                                            onEditEnhance(index)
                                        }
                                    } else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("edit_filter_page_$index")
                                ) {
                                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Filter", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                // Add More Pages Glass Tile (Camera + Gallery)
                item(key = "add_more_pages_tile") {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        tone = if (darkTheme) GlassTone.DARK_SUBTLE else GlassTone.LIGHT_SUBTLE,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(254.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Blue600.copy(alpha = 0.15f))
                                    .border(1.dp, Blue500.copy(alpha = 0.4f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = if (darkTheme) Blue400 else Blue600,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Add More Pages",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = titleColor
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            LiquidGlassButton(
                                onClick = onAddMoreFromCamera,
                                accent = true,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, tint = PureWhite, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Camera", style = MaterialTheme.typography.labelMedium, color = PureWhite, fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LiquidGlassButton(
                                onClick = onAddMoreFromGallery,
                                accent = false,
                                darkTone = darkTheme,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("organizer_add_gallery_btn")
                            ) {
                                Icon(Icons.Default.Collections, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Gallery", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Bottom Floating Liquid Glass Action Dock: "Generate PDF"
            val canGeneratePdf = uiState.pages.isNotEmpty() && uiState.pendingProcessingCount == 0
            LiquidGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                shape = RoundedCornerShape(26.dp),
                tone = if (darkTheme) GlassTone.DARK else GlassTone.LIGHT,
                shadowElevation = 18.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${uiState.pages.size} page${if (uiState.pages.size == 1) "" else "s"} ready",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = titleColor
                        )
                        Text(
                            text = if (uiState.pendingProcessingCount > 0) {
                                "Finishing auto-crop & enhance..."
                            } else {
                                "Standard A4 layout • Same document"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = subtitleColor
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    LiquidGlassButton(
                        onClick = {
                            viewModel.buildPdfAndPreview()
                            onProceedToPdf()
                        },
                        enabled = canGeneratePdf,
                        accent = true,
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("create_pdf_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = null,
                            tint = PureWhite,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Generate PDF",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite
                        )
                    }
                }
            }
        }
    }
}
