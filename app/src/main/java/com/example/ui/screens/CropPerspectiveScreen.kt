package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.QuadPoints
import com.example.ui.components.CropInteractiveView
import com.example.ui.components.GlassTone
import com.example.ui.components.LiquidGlassBackground
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassOverlayScrim
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.theme.Amber500
import com.example.ui.theme.Blue400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Slate400
import com.example.ui.viewmodel.ScanSessionViewModel

@Composable
fun CropPerspectiveScreen(
    viewModel: ScanSessionViewModel,
    onBack: () -> Unit,
    onRetakePage: (Int) -> Unit,
    onConfirmCrop: () -> Unit,
    onProceedToEnhance: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val pageIndex = uiState.currentEditingIndex
    val page = uiState.pages.getOrNull(pageIndex)

    LiquidGlassBackground(
        darkTone = true,
        modifier = modifier.fillMaxSize()
    ) {
        if (page == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Blue400)
            }
            return@LiquidGlassBackground
        }

        var localQuad by remember(page.id, page.quad) { mutableStateOf(page.quad) }
        val busy = uiState.isProcessing || page.isProcessing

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
                    contentDescription = "Back to pages",
                    darkTone = true,
                    modifier = Modifier.testTag("crop_back_btn")
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp)
                ) {
                    Text(
                        text = "Adjust Corners",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Page ${pageIndex + 1} of ${uiState.pages.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate400
                    )
                }

                LiquidGlassIconButton(
                    onClick = { onRetakePage(pageIndex) },
                    icon = Icons.Default.Replay,
                    contentDescription = "Retake page",
                    darkTone = true,
                    enabled = !busy,
                    modifier = Modifier.testTag("retake_page_btn")
                )
            }

            // Interactive Crop View Canvas (preserved precision drag & GPU magnifier)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                CropInteractiveView(
                    bitmap = page.rawBitmap,
                    currentQuad = localQuad,
                    onQuadChanged = { newQuad ->
                        localQuad = newQuad
                    }
                )

                // Detection confidence indicator pill
                LiquidGlassPill(
                    darkTone = true,
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (page.isAutoDetected) Emerald500 else Amber500)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (page.isAutoDetected) {
                            "Auto edges found — drag to refine"
                        } else {
                            "Manual mode — drag corners to edges"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (busy) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(LiquidGlassOverlayScrim),
                        contentAlignment = Alignment.Center
                    ) {
                        LiquidGlassSurface(
                            tone = GlassTone.DARK,
                            shape = RoundedCornerShape(20.dp),
                            shadowElevation = 16.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = Blue400,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = "Processing page...",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = PureWhite
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Liquid Glass Action Dock
            LiquidGlassSurface(
                tone = GlassTone.DARK,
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
                ) {
                    // Secondary actions: Auto Detect, Full Page, Rotate
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiquidGlassButton(
                            enabled = !busy,
                            accent = false,
                            darkTone = true,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                            onClick = {
                                viewModel.reRunAutoDetect(pageIndex) { detected ->
                                    val msg = if (detected) {
                                        "Paper boundaries detected"
                                    } else {
                                        "No clear boundary found — please adjust manually"
                                    }
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("auto_detect_corners_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = Blue400,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Auto",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = PureWhite,
                                maxLines = 1
                            )
                        }

                        LiquidGlassButton(
                            enabled = !busy,
                            accent = false,
                            darkTone = true,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                            onClick = {
                                localQuad = QuadPoints.defaultNormalizedQuad(0.0f)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("reset_bounds_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CropFree,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Full Page",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = PureWhite,
                                maxLines = 1
                            )
                        }

                        LiquidGlassButton(
                            enabled = !busy,
                            accent = false,
                            darkTone = true,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                            onClick = {
                                viewModel.rotateRawPageInCrop(pageIndex)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("rotate_page_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.RotateRight,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Rotate",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = PureWhite,
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Primary Save / Enhance Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiquidGlassButton(
                            enabled = !busy,
                            accent = false,
                            darkTone = true,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            onClick = {
                                viewModel.updateCrop(pageIndex, localQuad) {
                                    onProceedToEnhance()
                                }
                            },
                            modifier = Modifier
                                .weight(0.95f)
                                .height(52.dp)
                                .testTag("crop_and_enhance_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoFixHigh,
                                contentDescription = null,
                                tint = Blue400,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Enhance",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = PureWhite,
                                maxLines = 1
                            )
                        }

                        LiquidGlassButton(
                            enabled = !busy,
                            accent = true,
                            darkTone = true,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            onClick = {
                                viewModel.updateCrop(pageIndex, localQuad) {
                                    onConfirmCrop()
                                }
                            },
                            modifier = Modifier
                                .weight(1.3f)
                                .height(52.dp)
                                .testTag("confirm_crop_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(7.dp))
                            Text(
                                text = "Apply Crop",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = PureWhite,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
