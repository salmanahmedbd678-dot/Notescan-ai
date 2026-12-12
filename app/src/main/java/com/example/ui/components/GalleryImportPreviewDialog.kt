package com.example.ui.components

import android.net.Uri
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.ui.theme.Blue400
import com.example.ui.theme.Blue500
import com.example.ui.theme.Blue600
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Slate400

/**
 * Full-screen Liquid Glass review & selection modal shown after picking one or multiple images
 * via Android's zero-permission Photo Picker. Lets users preview every photo, select/deselect
 * individual photos while keeping original selection order badges, add more photos, and track
 * sequential high-resolution import progress.
 */
@Composable
fun GalleryImportPreviewDialog(
    stagedUris: List<Uri>,
    selectedUriStrings: Set<String>,
    isImporting: Boolean,
    progressCurrent: Int,
    progressTotal: Int,
    onToggleSelect: (Uri) -> Unit,
    onToggleSelectAll: () -> Unit,
    onAddMore: () -> Unit,
    onConfirmImport: () -> Unit,
    onDismiss: () -> Unit
) {
    if (stagedUris.isEmpty()) return

    val context = LocalContext.current
    var focusedIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(stagedUris.size) {
        if (focusedIndex >= stagedUris.size) {
            focusedIndex = (stagedUris.size - 1).coerceAtLeast(0)
        }
    }

    val orderedSelected = remember(stagedUris, selectedUriStrings) {
        stagedUris.filter { it.toString() in selectedUriStrings }
    }
    val selectedOrderMap = remember(orderedSelected) {
        orderedSelected.mapIndexed { index, uri -> uri.toString() to (index + 1) }.toMap()
    }
    val selectedCount = orderedSelected.size
    val allSelected = selectedCount == stagedUris.size && stagedUris.isNotEmpty()
    val focusedUri = stagedUris.getOrNull(focusedIndex) ?: stagedUris.first()
    val focusedOrder = selectedOrderMap[focusedUri.toString()]

    Dialog(
        onDismissRequest = { if (!isImporting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassBackground(
            darkTone = true,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Top Glass Toolbar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidGlassIconButton(
                        onClick = onDismiss,
                        icon = Icons.Default.Close,
                        contentDescription = "Cancel Import",
                        darkTone = true,
                        enabled = !isImporting,
                        modifier = Modifier.testTag("gallery_preview_close_btn")
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Preview Selected Photos",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite
                        )
                        Text(
                            text = "$selectedCount of ${stagedUris.size} selected • Order preserved",
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate400,
                            modifier = Modifier.testTag("gallery_selected_count_label")
                        )
                    }

                    LiquidGlassIconButton(
                        onClick = onAddMore,
                        icon = Icons.Default.AddPhotoAlternate,
                        contentDescription = "Add More Photos",
                        darkTone = true,
                        enabled = !isImporting,
                        tint = Blue400,
                        modifier = Modifier.testTag("gallery_preview_add_more_btn")
                    )
                }

                // Main Focused Photo Preview
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LiquidGlassSurface(
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(24.dp),
                        tone = GlassTone.DARK_SUBTLE,
                        shadowElevation = 16.dp
                    ) {
                        AsyncImage(
                            model = remember(focusedUri) {
                                ImageRequest.Builder(context)
                                    .data(focusedUri)
                                    .size(1200)
                                    .crossfade(true)
                                    .build()
                            },
                            contentDescription = "Preview photo ${focusedIndex + 1}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .alpha(if (focusedOrder != null) 1f else 0.45f)
                        )

                        // Selection toggle badge in top-end corner of preview
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(16.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(
                                    if (focusedOrder != null) Blue600.copy(alpha = 0.92f)
                                    else Color(0xB30F172A)
                                )
                                .border(
                                    width = 1.25.dp,
                                    color = if (focusedOrder != null) Color.White.copy(alpha = 0.7f)
                                    else Color.White.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(20.dp)
                                )
                                .clickable(enabled = !isImporting) { onToggleSelect(focusedUri) }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                .testTag("gallery_preview_toggle_focused_btn"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (focusedOrder != null) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = PureWhite,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Page #$focusedOrder",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PureWhite
                                )
                            } else {
                                Text(
                                    text = "Select",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PureWhite
                                )
                            }
                        }

                        // Index pill top-start
                        LiquidGlassPill(
                            darkTone = true,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(16.dp)
                        ) {
                            Text(
                                text = "${focusedIndex + 1} / ${stagedUris.size}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = PureWhite
                            )
                        }
                    }
                }

                // Bottom Liquid Glass Dock: Thumbnail Strip + Select All + Import CTA
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    shape = RoundedCornerShape(26.dp),
                    tone = GlassTone.DARK,
                    shadowElevation = 20.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Tap thumbnail to inspect • Tap badge to toggle",
                                style = MaterialTheme.typography.labelSmall,
                                color = Slate400,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            LiquidGlassPill(
                                darkTone = true,
                                selected = allSelected,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                onClick = if (!isImporting) onToggleSelectAll else null,
                                modifier = Modifier.testTag("gallery_select_all_btn")
                            ) {
                                Text(
                                    text = if (allSelected) "Deselect All" else "Select All",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            itemsIndexed(
                                items = stagedUris,
                                key = { _, uri -> uri.toString() }
                            ) { index, uri ->
                                val orderNum = selectedOrderMap[uri.toString()]
                                val isSelected = orderNum != null
                                val isFocused = index == focusedIndex

                                Box(
                                    modifier = Modifier
                                        .size(width = 72.dp, height = 92.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .border(
                                            width = if (isFocused) 2.5.dp else 1.dp,
                                            color = when {
                                                isFocused -> Blue400
                                                isSelected -> Color.White.copy(alpha = 0.55f)
                                                else -> Color.White.copy(alpha = 0.2f)
                                            },
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable(enabled = !isImporting) { focusedIndex = index }
                                ) {
                                    AsyncImage(
                                        model = remember(uri) {
                                            ImageRequest.Builder(context)
                                                .data(uri)
                                                .size(260)
                                                .build()
                                        },
                                        contentDescription = "Selected photo ${index + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .alpha(if (isSelected) 1f else 0.35f)
                                    )

                                    // Circular selection badge
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(5.dp)
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isSelected) Blue600 else Color(0xAA0F172A)
                                            )
                                            .border(1.5.dp, Color.White, CircleShape)
                                            .clickable(enabled = !isImporting) { onToggleSelect(uri) }
                                            .testTag("gallery_thumb_toggle_$index"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (orderNum != null) {
                                            Text(
                                                text = "$orderNum",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = PureWhite
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (isImporting && progressTotal > 0) {
                            Spacer(modifier = Modifier.height(14.dp))
                            val fraction = (progressCurrent.toFloat() / progressTotal.toFloat()).coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { fraction },
                                color = Blue500,
                                trackColor = Color.White.copy(alpha = 0.16f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Processing photo $progressCurrent of $progressTotal...",
                                style = MaterialTheme.typography.labelSmall,
                                color = Blue400,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        LiquidGlassButton(
                            onClick = onConfirmImport,
                            enabled = selectedCount > 0 && !isImporting,
                            accent = true,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("gallery_confirm_import_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isImporting) {
                                    "Importing $progressCurrent/$progressTotal..."
                                } else {
                                    "Import $selectedCount Photo${if (selectedCount == 1) "" else "s"}"
                                },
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
}
