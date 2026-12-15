package com.zuzamedia.lonative.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object Lo {
    val navy = Color(0xFF0B1433)
    val panel = Color(0xFF111C44)
    val raised = Color(0xFF18255A)
    val line = Color(0xFF26367A)
    val text = Color(0xFFEEF1FF)
    val muted = Color(0xFFA5B0DC)
    val blue = Color(0xFF3B4FD8)
    val teal = Color(0xFF4FC1C6)
    val yellow = Color(0xFFF7E463)
    val red = Color(0xFFE8452C)
    val green = Color(0xFF5FD38A)
}

private val scheme = darkColorScheme(
    primary = Lo.blue, onPrimary = Lo.text,
    secondary = Lo.teal, onSecondary = Lo.navy,
    tertiary = Lo.yellow, onTertiary = Lo.navy,
    background = Lo.navy, onBackground = Lo.text,
    surface = Lo.panel, onSurface = Lo.text,
    surfaceVariant = Lo.raised, onSurfaceVariant = Lo.muted,
    surfaceContainer = Lo.panel, surfaceContainerHigh = Lo.raised, surfaceContainerHighest = Lo.raised,
    surfaceContainerLow = Lo.panel, surfaceContainerLowest = Lo.navy,
    secondaryContainer = Lo.line, onSecondaryContainer = Lo.text,
    primaryContainer = Lo.blue, onPrimaryContainer = Lo.text,
    outline = Lo.line, outlineVariant = Lo.line,
    error = Lo.red
)

@Composable
fun LoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = Typography(), content = content)
}
