package com.nexvr.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val NexVrColorScheme = darkColorScheme(
    primary = NexCyan,
    onPrimary = NexBlack,
    primaryContainer = NexSurfaceElevated,
    onPrimaryContainer = NexCyan,
    secondary = NexPurple,
    onSecondary = NexTextPrimary,
    secondaryContainer = Color(0xFF1F163D),
    onSecondaryContainer = NexVioletGlow,
    tertiary = NexMagenta,
    background = NexBlack,
    onBackground = NexTextPrimary,
    surface = NexSurface,
    onSurface = NexTextPrimary,
    surfaceVariant = NexSurfaceElevated,
    onSurfaceVariant = NexTextSecondary,
    outline = NexBorder,
    error = NexError,
    onError = NexTextPrimary
)

@Composable
fun NexVrTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NexVrColorScheme,
        typography = NexVrTypography,
        content = content
    )
}
