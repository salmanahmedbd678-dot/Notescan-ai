package com.example.ui.components

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.DocumentEntity
import com.example.engine.PdfManager
import com.example.ui.theme.Blue400
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Slate400
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun DocumentViewerModal(
    document: DocumentEntity,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var renderedPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(document.pdfPath) {
        isLoading = true
        val path = document.pdfPath
        renderedPages = if (path != null && File(path).exists()) {
            PdfManager.renderPdfPages(File(path), maxPages = 30)
        } else {
            emptyList()
        }
        isLoading = false
    }

    val pagerState = rememberPagerState(pageCount = { maxOf(1, renderedPages.size) })
    val pdfFile = remember(document.pdfPath) {
        document.pdfPath?.let { File(it) }?.takeIf { it.exists() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        LiquidGlassBackground(
            darkTone = true,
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
                        onClick = onDismiss,
                        icon = Icons.Default.Close,
                        contentDescription = "Close viewer",
                        darkTone = true,
                        modifier = Modifier.testTag("viewer_close_btn")
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = document.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${document.folder} • Page ${pagerState.currentPage + 1} of ${maxOf(1, renderedPages.size)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate400,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    LiquidGlassIconButton(
                        onClick = {
                            if (pdfFile != null) {
                                PdfManager.sharePdf(context, pdfFile, document.title)
                            } else {
                                Toast.makeText(context, "PDF file not found", Toast.LENGTH_SHORT).show()
                            }
                        },
                        icon = Icons.Default.Share,
                        contentDescription = "Share PDF",
                        darkTone = true,
                        accent = true,
                        enabled = pdfFile != null,
                        modifier = Modifier.testTag("viewer_top_share_btn")
                    )
                }

                // Page Viewer
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isLoading) {
                        LiquidGlassSurface(
                            tone = GlassTone.DARK,
                            shape = RoundedCornerShape(22.dp)
                        ) {
                            CircularProgressIndicator(
                                color = Blue400,
                                modifier = Modifier.padding(24.dp)
                            )
                        }
                    } else if (renderedPages.isNotEmpty()) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize()
                        ) { pageIdx ->
                            val bmp = renderedPages[pageIdx]
                            val img = remember(bmp) { bmp.asImageBitmap() }

                            LiquidGlassSurface(
                                tone = GlassTone.DARK_SUBTLE,
                                shape = RoundedCornerShape(20.dp),
                                shadowElevation = 18.dp,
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
                                        bitmap = img,
                                        contentDescription = "Page ${pageIdx + 1}",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    } else {
                        LiquidGlassSurface(
                            tone = GlassTone.DARK,
                            shape = RoundedCornerShape(24.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 32.dp, vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = null,
                                    tint = Blue400,
                                    modifier = Modifier.size(56.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = if (pdfFile != null) "PDF Ready" else "PDF unavailable",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PureWhite,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // Floating Bottom Liquid Glass Dock
                LiquidGlassSurface(
                    tone = GlassTone.DARK,
                    shape = RoundedCornerShape(26.dp),
                    shadowElevation = 20.dp,
                    borderWidth = 1.2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiquidGlassButton(
                            enabled = pdfFile != null,
                            accent = false,
                            darkTone = true,
                            shape = RoundedCornerShape(16.dp),
                            onClick = {
                                if (pdfFile != null) {
                                    scope.launch {
                                        val ok = PdfManager.exportPdfToDownloads(context, pdfFile, document.title)
                                        val msg = if (ok) "Saved to Downloads/NoteScan" else "Failed to export PDF"
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("viewer_download_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Save to Files",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = PureWhite
                            )
                        }

                        LiquidGlassButton(
                            enabled = pdfFile != null,
                            accent = true,
                            darkTone = true,
                            shape = RoundedCornerShape(16.dp),
                            onClick = {
                                if (pdfFile != null) {
                                    PdfManager.sharePdf(context, pdfFile, document.title)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("viewer_share_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Share PDF",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = PureWhite
                            )
                        }
                    }
                }
            }
        }
    }
}
