package com.example.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.Blue100
import com.example.ui.theme.Blue400
import com.example.ui.theme.Blue500
import com.example.ui.theme.Blue600
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.GlassAccentBorderEnd
import com.example.ui.theme.GlassAccentBorderStart
import com.example.ui.theme.GlassAccentBottom
import com.example.ui.theme.GlassAccentTop
import com.example.ui.theme.GlassDarkBorderEnd
import com.example.ui.theme.GlassDarkBorderMid
import com.example.ui.theme.GlassDarkBorderStart
import com.example.ui.theme.GlassDarkBottom
import com.example.ui.theme.GlassDarkSheen
import com.example.ui.theme.GlassDarkSubtleBottom
import com.example.ui.theme.GlassDarkSubtleTop
import com.example.ui.theme.GlassDarkTop
import com.example.ui.theme.GlassLightBorderEnd
import com.example.ui.theme.GlassLightBorderMid
import com.example.ui.theme.GlassLightBorderStart
import com.example.ui.theme.GlassLightBottom
import com.example.ui.theme.GlassLightSheen
import com.example.ui.theme.GlassLightSubtleBottom
import com.example.ui.theme.GlassLightSubtleTop
import com.example.ui.theme.GlassLightTop
import com.example.ui.theme.GlassScrim
import com.example.ui.theme.GlassShadowDark
import com.example.ui.theme.GlassShadowLight
import com.example.ui.theme.IndigoMist
import com.example.ui.theme.Navy900
import com.example.ui.theme.Navy950
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyMist
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500

enum class GlassTone {
    LIGHT,
    LIGHT_SUBTLE,
    DARK,
    DARK_SUBTLE,
    ACCENT
}

/**
 * Full-bleed atmospheric backdrop featuring luminous soft ambient mesh orbs (hardware-blurred
 * on Android 12+ via RenderEffect) so foreground translucent Liquid Glass surfaces show real
 * layered depth and luminance refraction while keeping all text sharp and legible.
 */
@Composable
fun LiquidGlassBackground(
    modifier: Modifier = Modifier,
    darkTone: Boolean = isSystemInDarkTheme(),
    content: @Composable BoxScope.() -> Unit
) {
    val baseGradient = if (darkTone) {
        Brush.verticalGradient(
            colors = listOf(Navy950, Color(0xFF0B182D), Color(0xFF081223))
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(Color(0xFFEEF5FF), Slate50, Color(0xFFEAF1FB))
        )
    }

    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(56.dp)
    } else {
        Modifier
    }

    Box(modifier = modifier.background(baseGradient)) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(blurModifier)
        ) {
            val w = size.width
            val h = size.height

            if (darkTone) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Blue600.copy(alpha = 0.28f), Color.Transparent),
                        center = Offset(w * 0.14f, h * 0.08f),
                        radius = w * 0.68f
                    ),
                    radius = w * 0.68f,
                    center = Offset(w * 0.14f, h * 0.08f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(CyanAccent.copy(alpha = 0.18f), Color.Transparent),
                        center = Offset(w * 0.88f, h * 0.28f),
                        radius = w * 0.56f
                    ),
                    radius = w * 0.56f,
                    center = Offset(w * 0.88f, h * 0.28f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Blue500.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.88f),
                        radius = w * 0.72f
                    ),
                    radius = w * 0.72f,
                    center = Offset(w * 0.5f, h * 0.88f)
                )
            } else {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(SkyMist.copy(alpha = 0.72f), Color.Transparent),
                        center = Offset(w * 0.12f, h * 0.06f),
                        radius = w * 0.72f
                    ),
                    radius = w * 0.72f,
                    center = Offset(w * 0.12f, h * 0.06f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(IndigoMist.copy(alpha = 0.52f), Color.Transparent),
                        center = Offset(w * 0.92f, h * 0.22f),
                        radius = w * 0.62f
                    ),
                    radius = w * 0.62f,
                    center = Offset(w * 0.92f, h * 0.22f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Blue100.copy(alpha = 0.78f), Color.Transparent),
                        center = Offset(w * 0.78f, h * 0.76f),
                        radius = w * 0.68f
                    ),
                    radius = w * 0.68f,
                    center = Offset(w * 0.78f, h * 0.76f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(SkyMist.copy(alpha = 0.42f), Color.Transparent),
                        center = Offset(w * 0.16f, h * 0.68f),
                        radius = w * 0.54f
                    ),
                    radius = w * 0.54f,
                    center = Offset(w * 0.16f, h * 0.68f)
                )
            }
        }
        content()
    }
}

/**
 * Core translucent Liquid Glass container with layered frosted gradient fill, diagonal
 * specular refraction border, subtle top catch-light sheen, and soft ambient shadow.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    tone: GlassTone = if (isSystemInDarkTheme()) GlassTone.DARK else GlassTone.LIGHT,
    shadowElevation: Dp = 10.dp,
    borderWidth: Dp = 1.dp,
    borderBrushOverride: Brush? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val fillBrush = when (tone) {
        GlassTone.LIGHT -> Brush.verticalGradient(listOf(GlassLightTop, GlassLightBottom))
        GlassTone.LIGHT_SUBTLE -> Brush.verticalGradient(listOf(GlassLightSubtleTop, GlassLightSubtleBottom))
        GlassTone.DARK -> Brush.verticalGradient(listOf(GlassDarkTop, GlassDarkBottom))
        GlassTone.DARK_SUBTLE -> Brush.verticalGradient(listOf(GlassDarkSubtleTop, GlassDarkSubtleBottom))
        GlassTone.ACCENT -> Brush.verticalGradient(listOf(GlassAccentTop, GlassAccentBottom))
    }

    val borderBrush = borderBrushOverride ?: when (tone) {
        GlassTone.LIGHT, GlassTone.LIGHT_SUBTLE -> Brush.linearGradient(
            colors = listOf(GlassLightBorderStart, GlassLightBorderMid, GlassLightBorderEnd)
        )
        GlassTone.DARK, GlassTone.DARK_SUBTLE -> Brush.linearGradient(
            colors = listOf(GlassDarkBorderStart, GlassDarkBorderMid, GlassDarkBorderEnd)
        )
        GlassTone.ACCENT -> Brush.linearGradient(
            colors = listOf(GlassAccentBorderStart, GlassAccentBorderEnd)
        )
    }

    val sheenColor = when (tone) {
        GlassTone.LIGHT, GlassTone.LIGHT_SUBTLE -> GlassLightSheen
        GlassTone.DARK, GlassTone.DARK_SUBTLE -> GlassDarkSheen
        GlassTone.ACCENT -> Color(0x66FFFFFF)
    }

    val shadowColor = when (tone) {
        GlassTone.LIGHT, GlassTone.LIGHT_SUBTLE -> GlassShadowLight
        GlassTone.DARK, GlassTone.DARK_SUBTLE -> GlassShadowDark
        GlassTone.ACCENT -> Blue600.copy(alpha = 0.42f)
    }

    val defaultContentColor = when (tone) {
        GlassTone.LIGHT, GlassTone.LIGHT_SUBTLE -> Navy900
        GlassTone.DARK, GlassTone.DARK_SUBTLE, GlassTone.ACCENT -> PureWhite
    }

    Box(
        modifier = modifier
            .then(
                if (shadowElevation > 0.dp) {
                    Modifier.shadow(
                        elevation = shadowElevation,
                        shape = shape,
                        ambientColor = shadowColor,
                        spotColor = shadowColor,
                        clip = false
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(fillBrush)
            .drawWithContent {
                drawContent()
                // Soft top specular catch-light mimicking curved glass refraction
                val bandHeight = (size.height * 0.28f).coerceAtMost(28.dp.toPx())
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(sheenColor.copy(alpha = sheenColor.alpha * 0.42f), Color.Transparent),
                        startY = 0f,
                        endY = bandHeight
                    )
                )
            }
            .border(width = borderWidth, brush = borderBrush, shape = shape)
    ) {
        CompositionLocalProvider(LocalContentColor provides defaultContentColor) {
            content()
        }
    }
}

/**
 * Circular Liquid Glass icon button respecting the 48.dp minimum touch target with spring press feedback.
 */
@Composable
fun LiquidGlassIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    darkTone: Boolean = isSystemInDarkTheme(),
    accent: Boolean = false,
    enabled: Boolean = true,
    size: Dp = 48.dp,
    iconSize: Dp = 22.dp,
    tint: Color? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.92f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glass_icon_scale"
    )
    val tone = when {
        accent -> GlassTone.ACCENT
        darkTone -> GlassTone.DARK
        else -> GlassTone.LIGHT
    }
    val resolvedTint = tint ?: when {
        accent -> PureWhite
        darkTone -> PureWhite
        else -> Navy900
    }

    LiquidGlassSurface(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onClick = onClick
            ),
        shape = CircleShape,
        tone = tone,
        shadowElevation = if (accent) 10.dp else 6.dp
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = resolvedTint,
            modifier = Modifier
                .size(iconSize)
                .align(Alignment.Center)
        )
    }
}

/**
 * Glossy Liquid Glass action button (accent sapphire or frosted neutral) with press spring motion.
 */
@Composable
fun LiquidGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Boolean = true,
    darkTone: Boolean = isSystemInDarkTheme(),
    shape: Shape = RoundedCornerShape(16.dp),
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glass_btn_scale"
    )
    val tone = when {
        accent -> GlassTone.ACCENT
        darkTone -> GlassTone.DARK_SUBTLE
        else -> GlassTone.LIGHT
    }

    LiquidGlassSurface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.48f
            }
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onClick = onClick
            ),
        shape = shape,
        tone = tone,
        shadowElevation = if (accent && enabled) 12.dp else 4.dp
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            content = content
        )
    }
}

/**
 * Interactive translucent glass capsule chip for folders, filters, and status indicators.
 */
@Composable
fun LiquidGlassPill(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    darkTone: Boolean = isSystemInDarkTheme(),
    shape: Shape = RoundedCornerShape(14.dp),
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = when {
            selected && darkTone -> Blue500.copy(alpha = 0.34f)
            selected -> Blue600.copy(alpha = 0.14f)
            darkTone -> Color(0x9E101D33)
            else -> Color(0xB8FFFFFF)
        },
        label = "pill_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            selected && darkTone -> Blue400.copy(alpha = 0.85f)
            selected -> Blue600.copy(alpha = 0.65f)
            darkTone -> Color.White.copy(alpha = 0.22f)
            else -> Color.White.copy(alpha = 0.9f)
        },
        label = "pill_border"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            selected && darkTone -> PureWhite
            selected -> Blue600
            darkTone -> Color.White.copy(alpha = 0.9f)
            else -> Navy900.copy(alpha = 0.84f)
        },
        label = "pill_fg"
    )

    Row(
        modifier = modifier
            .shadow(
                elevation = if (selected) 6.dp else 2.dp,
                shape = shape,
                ambientColor = if (selected) Blue600.copy(alpha = 0.22f) else GlassShadowLight,
                spotColor = if (selected) Blue600.copy(alpha = 0.22f) else GlassShadowLight
            )
            .clip(shape)
            .background(bgColor)
            .border(width = if (selected) 1.25.dp else 1.dp, color = borderColor, shape = shape)
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            )
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

/**
 * Translucent Liquid Glass modal dialog wrapper with refined corner radius and specular border.
 */
@Composable
fun LiquidGlassDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    darkTone: Boolean = isSystemInDarkTheme(),
    usePlatformDefaultWidth: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = usePlatformDefaultWidth)
    ) {
        LiquidGlassSurface(
            modifier = modifier,
            shape = RoundedCornerShape(28.dp),
            tone = if (darkTone) GlassTone.DARK else GlassTone.LIGHT,
            shadowElevation = 24.dp,
            borderWidth = 1.25.dp,
            content = content
        )
    }
}

/**
 * Floating translucent Liquid Glass capsule bottom navigation bar for the Home dashboard.
 */
@Composable
fun LiquidGlassBottomNavBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onStartScan: () -> Unit,
    documentsIcon: ImageVector,
    scanIcon: ImageVector,
    foldersIcon: ImageVector,
    modifier: Modifier = Modifier,
    darkTone: Boolean = isSystemInDarkTheme()
) {
    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .height(72.dp),
        shape = RoundedCornerShape(32.dp),
        tone = if (darkTone) GlassTone.DARK else GlassTone.LIGHT,
        shadowElevation = 18.dp,
        borderWidth = 1.2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomGlassNavItem(
                label = "Documents",
                icon = documentsIcon,
                selected = selectedTab == 0,
                darkTone = darkTone,
                onClick = { onSelectTab(0) },
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(8.dp))

            LiquidGlassButton(
                onClick = onStartScan,
                accent = true,
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                modifier = Modifier.height(54.dp)
            ) {
                Icon(
                    imageVector = scanIcon,
                    contentDescription = "New Scan",
                    tint = PureWhite,
                    modifier = Modifier.size(21.dp)
                )
                Spacer(modifier = Modifier.width(7.dp))
                Text(
                    text = "New Scan",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = PureWhite
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            BottomGlassNavItem(
                label = "Folders",
                icon = foldersIcon,
                selected = selectedTab == 1,
                darkTone = darkTone,
                onClick = { onSelectTab(1) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BottomGlassNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    darkTone: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillColor by animateColorAsState(
        targetValue = when {
            selected && darkTone -> Blue500.copy(alpha = 0.28f)
            selected -> Blue600.copy(alpha = 0.13f)
            else -> Color.Transparent
        },
        label = "nav_pill"
    )
    val tint by animateColorAsState(
        targetValue = when {
            selected && darkTone -> Blue400
            selected -> Blue600
            darkTone -> Color.White.copy(alpha = 0.72f)
            else -> Slate500
        },
        label = "nav_tint"
    )

    Column(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(pillColor)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = tint,
            maxLines = 1
        )
    }
}

/**
 * Translucent dark scrim helper for full-screen modals and loading overlays.
 */
val LiquidGlassOverlayScrim: Color = GlassScrim
