package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.FilterMode
import com.example.ui.components.GlassTone
import com.example.ui.components.LiquidGlassBackground
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.theme.Amber500
import com.example.ui.theme.Blue400
import com.example.ui.theme.Blue500
import com.example.ui.theme.Blue600
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Navy700
import com.example.ui.theme.Navy900
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate500
import com.example.ui.viewmodel.ScanSessionViewModel
import java.util.Locale

@Composable
fun EnhanceScreen(
    viewModel: ScanSessionViewModel,
    onBack: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val uiState by viewModel.uiState.collectAsState()
    val pageIndex = uiState.currentEditingIndex
    val page = uiState.pages.getOrNull(pageIndex)

    val titleColor = if (isDark) PureWhite else Navy900
    val subtitleColor = if (isDark) Slate400 else Slate500
    val labelColor = if (isDark) PureWhite.copy(alpha = 0.88f) else Navy700
    val accentColor = if (isDark) Blue400 else Blue600

    LiquidGlassBackground(
        darkTone = isDark,
        modifier = modifier.fillMaxSize()
    ) {
        if (page == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accentColor)
            }
            return@LiquidGlassBackground
        }

        var localParams by remember(page.id) { mutableStateOf(page.params) }
        var showFineTuneSliders by remember { mutableStateOf(false) }
        val busy = uiState.isProcessing || page.isProcessing

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Floating Glass Bar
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
                    contentDescription = "Back",
                    darkTone = isDark,
                    modifier = Modifier.testTag("enhance_back_btn")
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp)
                ) {
                    Text(
                        text = "Enhance Page",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Page ${pageIndex + 1} of ${uiState.pages.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = subtitleColor
                    )
                }

                LiquidGlassIconButton(
                    onClick = { showFineTuneSliders = !showFineTuneSliders },
                    icon = Icons.Default.Tune,
                    contentDescription = "Fine-tune sliders",
                    darkTone = isDark,
                    accent = showFineTuneSliders,
                    modifier = Modifier.testTag("fine_tune_toggle_btn")
                )
            }

            // Live Document Preview Container
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                val imgBitmap = remember(page.enhancedBitmap) { page.enhancedBitmap.asImageBitmap() }

                LiquidGlassSurface(
                    tone = if (isDark) GlassTone.DARK_SUBTLE else GlassTone.LIGHT,
                    shape = RoundedCornerShape(22.dp),
                    shadowElevation = 14.dp,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(PureWhite)
                    ) {
                        Image(
                            bitmap = imgBitmap,
                            contentDescription = "Enhanced Document Page ${pageIndex + 1}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Auto-enhance indicator badge
                if (localParams.isAutoEnhanced) {
                    LiquidGlassPill(
                        darkTone = true,
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = Emerald500,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Shadows Cleared",
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (busy) {
                    LiquidGlassSurface(
                        tone = GlassTone.DARK,
                        shape = RoundedCornerShape(18.dp),
                        shadowElevation = 12.dp,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                color = Blue400,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Updating filter...",
                                style = MaterialTheme.typography.labelMedium,
                                color = PureWhite
                            )
                        }
                    }
                }
            }

            // Frosted Enhancement Controls Panel
            LiquidGlassSurface(
                tone = if (isDark) GlassTone.DARK else GlassTone.LIGHT,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                shadowElevation = 20.dp,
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
                    Text(
                        text = "Enhancement Mode",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = subtitleColor
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterMode.entries.forEach { mode ->
                            val isSelected = localParams.mode == mode
                            LiquidGlassPill(
                                selected = isSelected,
                                darkTone = isDark,
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 12.dp),
                                onClick = {
                                    val updated = localParams.copy(mode = mode)
                                    localParams = updated
                                    viewModel.updateEnhancement(pageIndex, updated)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("filter_mode_${mode.name.lowercase(Locale.US)}")
                            ) {
                                Text(
                                    text = mode.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Auto-Enhance Toggle Card
                    LiquidGlassSurface(
                        tone = if (isDark) GlassTone.DARK_SUBTLE else GlassTone.LIGHT_SUBTLE,
                        shape = RoundedCornerShape(18.dp),
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "AI Auto-Optimize",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = titleColor
                                    )
                                    Text(
                                        text = "Equalize lighting & improve text contrast",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = subtitleColor
                                    )
                                }
                            }

                            Switch(
                                checked = localParams.isAutoEnhanced,
                                onCheckedChange = { checked ->
                                    val updated = localParams.copy(isAutoEnhanced = checked)
                                    localParams = updated
                                    viewModel.updateEnhancement(pageIndex, updated)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = PureWhite,
                                    checkedTrackColor = Blue600
                                ),
                                modifier = Modifier.testTag("auto_enhance_switch")
                            )
                        }
                    }

                    // Expandable Fine-Tuning Sliders
                    AnimatedVisibility(
                        visible = showFineTuneSliders,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            EnhanceSliderRow(
                                label = "Brightness",
                                valueText = "${localParams.brightness.toInt()}",
                                icon = Icons.Default.LightMode,
                                iconTint = Amber500,
                                value = localParams.brightness,
                                valueRange = -80f..80f,
                                labelColor = labelColor,
                                subtitleColor = subtitleColor,
                                onValueChange = { localParams = localParams.copy(brightness = it) },
                                onValueChangeFinished = { viewModel.updateEnhancement(pageIndex, localParams) }
                            )

                            EnhanceSliderRow(
                                label = "Contrast",
                                valueText = String.format(Locale.US, "%.1fx", localParams.contrast),
                                icon = Icons.Default.Contrast,
                                iconTint = Blue500,
                                value = localParams.contrast,
                                valueRange = 0.5f..2.0f,
                                labelColor = labelColor,
                                subtitleColor = subtitleColor,
                                onValueChange = { localParams = localParams.copy(contrast = it) },
                                onValueChangeFinished = { viewModel.updateEnhancement(pageIndex, localParams) }
                            )

                            EnhanceSliderRow(
                                label = "Text Clarity / Sharpness",
                                valueText = "${(localParams.sharpness * 50).toInt()}%",
                                icon = Icons.Default.HighQuality,
                                iconTint = Emerald500,
                                value = localParams.sharpness,
                                valueRange = 0f..2f,
                                labelColor = labelColor,
                                subtitleColor = subtitleColor,
                                onValueChange = { localParams = localParams.copy(sharpness = it) },
                                onValueChangeFinished = { viewModel.updateEnhancement(pageIndex, localParams) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Bottom Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (uiState.pages.size > 1) {
                            LiquidGlassButton(
                                enabled = !busy,
                                accent = false,
                                darkTone = isDark,
                                shape = RoundedCornerShape(16.dp),
                                onClick = {
                                    viewModel.applyEnhancementToAll(localParams)
                                    Toast.makeText(
                                        context,
                                        "Applied filter to all ${uiState.pages.size} pages",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("apply_all_pages_btn")
                            ) {
                                Text(
                                    text = "Apply to All",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accentColor,
                                    maxLines = 1
                                )
                            }
                        }

                        LiquidGlassButton(
                            accent = true,
                            darkTone = isDark,
                            shape = RoundedCornerShape(16.dp),
                            onClick = onDone,
                            modifier = Modifier
                                .weight(1.15f)
                                .height(50.dp)
                                .testTag("save_and_organize_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Done",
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

@Composable
private fun EnhanceSliderRow(
    label: String,
    valueText: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    labelColor: Color,
    subtitleColor: Color,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = labelColor
                )
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                color = subtitleColor,
                fontWeight = FontWeight.Medium
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = Blue600,
                activeTrackColor = Blue600
            )
        )
    }
}
