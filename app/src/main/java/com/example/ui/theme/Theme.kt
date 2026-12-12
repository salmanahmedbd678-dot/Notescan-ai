package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColorScheme = lightColorScheme(
    primary = Blue600,
    onPrimary = PureWhite,
    primaryContainer = Blue50,
    onPrimaryContainer = Blue600,
    secondary = Blue500,
    onSecondary = PureWhite,
    secondaryContainer = Slate100,
    onSecondaryContainer = Navy800,
    tertiary = Emerald500,
    onTertiary = PureWhite,
    background = PureWhite,
    onBackground = Navy900,
    surface = PureWhite,
    onSurface = Navy900,
    surfaceVariant = Slate50,
    onSurfaceVariant = Navy700,
    outline = Slate200,
    outlineVariant = Slate100
)

private val DarkColorScheme = darkColorScheme(
    primary = Blue500,
    onPrimary = PureWhite,
    primaryContainer = Navy800,
    onPrimaryContainer = Blue100,
    secondary = Blue600,
    onSecondary = PureWhite,
    secondaryContainer = Navy800,
    onSecondaryContainer = Slate200,
    background = Navy900,
    onBackground = PureWhite,
    surface = Navy800,
    onSurface = PureWhite,
    surfaceVariant = Navy700,
    onSurfaceVariant = Slate200,
    outline = Navy700,
    outlineVariant = Navy800
)

@Composable
fun NoteScanAITheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
