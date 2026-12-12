package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DocumentEntity
import com.example.engine.PdfManager
import com.example.ui.components.CreateFolderDialog
import com.example.ui.components.DocumentCard
import com.example.ui.components.GlassTone
import com.example.ui.components.LiquidGlassBackground
import com.example.ui.components.LiquidGlassBottomNavBar
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.RenameDocumentDialog
import com.example.ui.theme.Blue400
import com.example.ui.theme.Blue500
import com.example.ui.theme.Blue600
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Navy900
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate500
import com.example.ui.theme.Violet500
import com.example.ui.viewmodel.DocumentViewModel
import java.io.File
import java.util.Locale

@Composable
fun HomeScreen(
    viewModel: DocumentViewModel,
    onStartScan: () -> Unit,
    onOpenGalleryScan: () -> Unit,
    onViewDocument: (DocumentEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val darkTheme = isSystemInDarkTheme()

    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var editingDoc by remember { mutableStateOf<DocumentEntity?>(null) }
    var currentNavTab by remember { mutableIntStateOf(0) } // 0: Documents, 1: Folders

    val titleColor = if (darkTheme) PureWhite else Navy900
    val subtitleColor = if (darkTheme) Slate400 else Slate500
    val primaryAccent = if (darkTheme) Blue400 else Blue600

    LiquidGlassBackground(
        darkTone = darkTheme,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "NoteScan AI",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = titleColor
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        LiquidGlassPill(
                            selected = true,
                            darkTone = darkTheme,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "Student Pro",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Intelligent document scanner & PDF creator",
                        style = MaterialTheme.typography.bodySmall,
                        color = subtitleColor
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Gallery multi-select import quick button
                LiquidGlassIconButton(
                    onClick = onOpenGalleryScan,
                    icon = Icons.Default.Collections,
                    contentDescription = "Import Photos from Gallery",
                    darkTone = darkTheme,
                    tint = primaryAccent,
                    size = 48.dp,
                    modifier = Modifier.testTag("gallery_quick_import_btn")
                )
            }

            // Frosted Capsule Search Bar
            LiquidGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(52.dp)
                    .testTag("search_input"),
                shape = RoundedCornerShape(18.dp),
                tone = if (darkTheme) GlassTone.DARK_SUBTLE else GlassTone.LIGHT,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = subtitleColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (uiState.searchQuery.isEmpty()) {
                            Text(
                                text = "Search course notes, assignments, exams...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = subtitleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = uiState.searchQuery,
                            onValueChange = { viewModel.setSearchQuery(it) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = titleColor),
                            cursorBrush = SolidColor(primaryAccent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { viewModel.setSearchQuery("") },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Clear search",
                                tint = subtitleColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Layered Liquid Glass Statistics Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatGlassCard(
                    title = "Documents",
                    value = "${uiState.totalDocuments}",
                    accentColor = primaryAccent,
                    darkTheme = darkTheme,
                    modifier = Modifier.weight(1f)
                )
                StatGlassCard(
                    title = "Pages Scanned",
                    value = "${uiState.totalPages}",
                    accentColor = Emerald500,
                    darkTheme = darkTheme,
                    modifier = Modifier.weight(1f)
                )
                StatGlassCard(
                    title = "Saved to PDF",
                    value = formatKbMb(uiState.totalSizeBytes),
                    accentColor = Violet500,
                    darkTheme = darkTheme,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            AnimatedContent(
                targetState = currentNavTab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "home_tab_transition",
                modifier = Modifier.weight(1f)
            ) { tab ->
                if (tab == 0) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Folder Pills Carousel
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item {
                                val isAllSelected = uiState.selectedFolder == null
                                LiquidGlassPill(
                                    selected = isAllSelected,
                                    darkTone = darkTheme,
                                    onClick = { viewModel.selectFolder(null) }
                                ) {
                                    Text(
                                        text = "All Docs",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isAllSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (isAllSelected) Blue600 else subtitleColor.copy(alpha = 0.35f))
                                            .padding(horizontal = 6.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = "${uiState.totalDocuments}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PureWhite,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            items(uiState.folders, key = { it.id }) { folder ->
                                val isSelected = uiState.selectedFolder.equals(folder.name, ignoreCase = true)
                                LiquidGlassPill(
                                    selected = isSelected,
                                    darkTone = darkTheme,
                                    onClick = { viewModel.selectFolder(folder.name) }
                                ) {
                                    val dotColor = remember(folder.colorHex) {
                                        runCatching { Color(android.graphics.Color.parseColor(folder.colorHex)) }
                                            .getOrDefault(Blue500)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = folder.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }

                            item {
                                LiquidGlassPill(
                                    darkTone = darkTheme,
                                    onClick = { showCreateFolderDialog = true }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        tint = primaryAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "New Folder",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = primaryAccent,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Document List / Frosted Empty State
                        if (uiState.documents.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 24.dp)
                                    .padding(bottom = 112.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                LiquidGlassSurface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(28.dp),
                                    tone = if (darkTheme) GlassTone.DARK else GlassTone.LIGHT,
                                    shadowElevation = 14.dp
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 28.dp, vertical = 34.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(78.dp)
                                                .clip(CircleShape)
                                                .background(Blue600.copy(alpha = 0.14f))
                                                .border(1.25.dp, Blue400.copy(alpha = 0.45f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.PictureAsPdf,
                                                contentDescription = null,
                                                tint = primaryAccent,
                                                modifier = Modifier.size(38.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(18.dp))
                                        Text(
                                            text = if (uiState.searchQuery.isNotBlank()) {
                                                "No matching documents"
                                            } else if (uiState.selectedFolder != null) {
                                                "No scans in ${uiState.selectedFolder} yet"
                                            } else {
                                                "No saved documents yet"
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = titleColor,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "Batch-scan multiple pages continuously or import several photos at once into a crisp A4 PDF.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = subtitleColor,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(22.dp))
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            LiquidGlassButton(
                                                onClick = onStartScan,
                                                accent = true,
                                                shape = RoundedCornerShape(16.dp),
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("fab_scan_notes")
                                            ) {
                                                Icon(Icons.Default.CameraAlt, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Start Scanning", fontWeight = FontWeight.Bold, color = PureWhite)
                                            }
                                            LiquidGlassButton(
                                                onClick = onOpenGalleryScan,
                                                accent = false,
                                                darkTone = darkTheme,
                                                shape = RoundedCornerShape(16.dp),
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Icon(Icons.Default.Collections, contentDescription = null, tint = primaryAccent, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Import", fontWeight = FontWeight.SemiBold, color = primaryAccent)
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(
                                    start = 20.dp,
                                    end = 20.dp,
                                    top = 4.dp,
                                    bottom = 120.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(uiState.documents, key = { it.id }) { doc ->
                                    DocumentCard(
                                        document = doc,
                                        onClick = { onViewDocument(doc) },
                                        onShare = {
                                            doc.pdfPath?.let { path ->
                                                val f = File(path)
                                                if (f.exists()) {
                                                    PdfManager.sharePdf(context, f, doc.title)
                                                }
                                            }
                                        },
                                        onEdit = { editingDoc = doc },
                                        onDelete = { viewModel.deleteDocument(doc.id) }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Folders Grid View (live interactive tab)
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 156.dp),
                        contentPadding = PaddingValues(
                            start = 20.dp,
                            end = 20.dp,
                            top = 4.dp,
                            bottom = 120.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(uiState.folders, key = { it.id }) { folder ->
                            val accent = remember(folder.colorHex) {
                                runCatching { Color(android.graphics.Color.parseColor(folder.colorHex)) }
                                    .getOrDefault(Blue600)
                            }
                            LiquidGlassSurface(
                                shape = RoundedCornerShape(22.dp),
                                tone = if (darkTheme) GlassTone.DARK else GlassTone.LIGHT,
                                shadowElevation = 10.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(126.dp)
                                    .clickable {
                                        viewModel.selectFolder(folder.name)
                                        currentNavTab = 0
                                    }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(accent.copy(alpha = 0.16f))
                                            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Folder,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = folder.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = titleColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Tap to open",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = subtitleColor
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "create_folder_card") {
                            LiquidGlassSurface(
                                shape = RoundedCornerShape(22.dp),
                                tone = if (darkTheme) GlassTone.DARK_SUBTLE else GlassTone.LIGHT_SUBTLE,
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(126.dp)
                                    .clickable { showCreateFolderDialog = true }
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        tint = primaryAccent,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "New Folder",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = primaryAccent
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating Liquid Glass Capsule Bottom Navigation Bar
        LiquidGlassBottomNavBar(
            selectedTab = currentNavTab,
            onSelectTab = { currentNavTab = it },
            onStartScan = onStartScan,
            documentsIcon = Icons.Default.Description,
            scanIcon = Icons.Default.CameraAlt,
            foldersIcon = Icons.Default.Folder,
            darkTone = darkTheme,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        )
    }

    // Dialogs
    if (showCreateFolderDialog) {
        CreateFolderDialog(
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { name, colorHex ->
                viewModel.createFolder(name, colorHex)
                showCreateFolderDialog = false
            }
        )
    }

    editingDoc?.let { doc ->
        val folderNames = uiState.folders.map { it.name }
        RenameDocumentDialog(
            initialTitle = doc.title,
            initialFolder = doc.folder,
            availableFolders = folderNames,
            onDismiss = { editingDoc = null },
            onConfirm = { newTitle, newFolder ->
                viewModel.updateDocument(doc.id, newTitle, newFolder)
                editingDoc = null
            }
        )
    }
}

@Composable
private fun StatGlassCard(
    title: String,
    value: String,
    accentColor: Color,
    darkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    LiquidGlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        tone = if (darkTheme) GlassTone.DARK else GlassTone.LIGHT,
        shadowElevation = 8.dp
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = accentColor,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = if (darkTheme) Slate400 else Slate500,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatKbMb(bytes: Long): String {
    val kb = bytes / 1024.0
    return if (kb > 1024.0) {
        String.format(Locale.US, "%.1f MB", kb / 1024.0)
    } else {
        String.format(Locale.US, "%.0f KB", kb)
    }
}
