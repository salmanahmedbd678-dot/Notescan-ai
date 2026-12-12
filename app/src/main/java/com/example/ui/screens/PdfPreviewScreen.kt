package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.PdfManager
import com.example.ui.components.GlassTone
import com.example.ui.components.LiquidGlassBackground
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.theme.Blue400
import com.example.ui.theme.Blue600
import com.example.ui.theme.Navy900
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate500
import com.example.ui.viewmodel.ScanSessionViewModel
import kotlinx.coroutines.launch

@Composable
fun PdfPreviewScreen(
    viewModel: ScanSessionViewModel,
    availableFolders: List<String>,
    onBack: () -> Unit,
    onFinishToHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDark = isSystemInDarkTheme()
    val uiState by viewModel.uiState.collectAsState()

    var docTitle by remember { mutableStateOf(uiState.suggestedDocTitle) }
    var selectedFolder by remember { mutableStateOf(uiState.selectedFolder) }
    val folderChoices = remember(availableFolders, selectedFolder) {
        val base = availableFolders.ifEmpty {
            listOf("Lecture Notes", "Assignments", "Exams & Cheatsheets", "Lab Reports", "Research Papers")
        }
        if (base.any { it.equals(selectedFolder, ignoreCase = true) }) base else listOf(selectedFolder) + base
    }

    val renderedPages = uiState.renderedPdfPages
    val pagerState = rememberPagerState(pageCount = { maxOf(1, renderedPages.size) })
    val titleColor = if (isDark) PureWhite else Navy900
    val subtitleColor = if (isDark) Slate400 else Slate500
    val accentColor = if (isDark) Blue400 else Blue600
    val pdfReady = uiState.generatedPdfFile != null && !uiState.isProcessing

    LiquidGlassBackground(
        darkTone = isDark,
        modifier = modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Floating Liquid Glass Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassIconButton(
                    onClick = onBack,
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to organizer",
                    darkTone = isDark,
                    modifier = Modifier.testTag("pdf_back_btn")
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp)
                ) {
                    Text(
                        text = "PDF Preview & Export",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Page ${pagerState.currentPage + 1} of ${maxOf(1, renderedPages.size)} • Standard A4",
                        style = MaterialTheme.typography.bodySmall,
                        color = subtitleColor
                    )
                }

                LiquidGlassIconButton(
                    onClick = {
                        uiState.generatedPdfFile?.let { file ->
                            PdfManager.sharePdf(context, file, docTitle)
                        }
                    },
                    icon = Icons.Default.Share,
                    contentDescription = "Share PDF",
                    darkTone = isDark,
                    accent = true,
                    enabled = pdfReady,
                    modifier = Modifier.testTag("top_bar_share_pdf_btn")
                )
            }

            if (uiState.isProcessing) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LiquidGlassSurface(
                        tone = if (isDark) GlassTone.DARK else GlassTone.LIGHT,
                        shape = RoundedCornerShape(24.dp),
                        shadowElevation = 16.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(color = accentColor)
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Rendering high-resolution A4 PDF...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = titleColor,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
                return@LiquidGlassBackground
            }

            // Live PDF Page Horizontal Pager
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    if (renderedPages.isNotEmpty()) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize()
                        ) { pageIdx ->
                            val pageBitmap = renderedPages[pageIdx]
                            val imgBitmap = remember(pageBitmap) { pageBitmap.asImageBitmap() }

                            LiquidGlassSurface(
                                tone = if (isDark) GlassTone.DARK_SUBTLE else GlassTone.LIGHT,
                                shape = RoundedCornerShape(20.dp),
                                shadowElevation = 14.dp,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(8.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(PureWhite)
                                ) {
                                    Image(
                                        bitmap = imgBitmap,
                                        contentDescription = "PDF Page ${pageIdx + 1}",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    } else {
                        LiquidGlassSurface(
                            tone = if (isDark) GlassTone.DARK_SUBTLE else GlassTone.LIGHT,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier
                                    .size(64.dp)
                                    .align(Alignment.Center)
                            )
                        }
                    }
                }

                if (renderedPages.size > 1) {
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val visibleDots = renderedPages.size.coerceAtMost(10)
                        repeat(visibleDots) { idx ->
                            val active = idx == pagerState.currentPage % visibleDots
                            Box(
                                modifier = Modifier
                                    .height(6.dp)
                                    .width(if (active) 18.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) accentColor
                                        else subtitleColor.copy(alpha = 0.35f)
                                    )
                            )
                        }
                    }
                }
            }

            // Bottom Frosted Metadata & Export Dock
            LiquidGlassSurface(
                tone = if (isDark) GlassTone.DARK else GlassTone.LIGHT,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                shadowElevation = 22.dp,
                borderWidth = 1.2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    OutlinedTextField(
                        value = docTitle,
                        onValueChange = {
                            docTitle = it
                            viewModel.setDocTitle(it)
                        },
                        label = { Text("File Name (.pdf)") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.DriveFileRenameOutline,
                                contentDescription = null,
                                tint = accentColor
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = if (isDark) Color(0x55091426) else Color(0xCCFFFFFF),
                            unfocusedContainerColor = if (isDark) Color(0x40091426) else Color(0x99FFFFFF),
                            focusedBorderColor = accentColor,
                            unfocusedBorderColor = if (isDark) Color.White.copy(alpha = 0.22f) else Color.White,
                            focusedTextColor = titleColor,
                            unfocusedTextColor = titleColor
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pdf_file_name_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Save to Folder",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = subtitleColor
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(folderChoices) { folder ->
                            val isSelected = selectedFolder.equals(folder, ignoreCase = true)
                            LiquidGlassPill(
                                selected = isSelected,
                                darkTone = isDark,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                onClick = {
                                    selectedFolder = folder
                                    viewModel.setFolder(folder)
                                }
                            ) {
                                Text(
                                    text = folder,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Download & Share Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiquidGlassButton(
                            enabled = pdfReady,
                            accent = false,
                            darkTone = isDark,
                            shape = RoundedCornerShape(16.dp),
                            onClick = {
                                uiState.generatedPdfFile?.let { file ->
                                    scope.launch {
                                        val ok = PdfManager.exportPdfToDownloads(context, file, docTitle)
                                        val msg = if (ok) "Saved to Downloads/NoteScan" else "Failed to export PDF"
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("download_pdf_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = null,
                                tint = titleColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Download",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = titleColor
                            )
                        }

                        LiquidGlassButton(
                            enabled = pdfReady,
                            accent = false,
                            darkTone = isDark,
                            shape = RoundedCornerShape(16.dp),
                            onClick = {
                                uiState.generatedPdfFile?.let { file ->
                                    PdfManager.sharePdf(context, file, docTitle)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_pdf_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Share",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = accentColor
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Primary Save & Finish Button
                    LiquidGlassButton(
                        enabled = pdfReady,
                        accent = true,
                        darkTone = isDark,
                        shape = RoundedCornerShape(16.dp),
                        onClick = {
                            viewModel.finalizeAndSaveDocument {
                                Toast.makeText(context, "Document saved", Toast.LENGTH_SHORT).show()
                                onFinishToHome()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_finish_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = PureWhite
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Save to My Documents",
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
