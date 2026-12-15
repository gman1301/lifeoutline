package com.zuzamedia.lonative.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Clean, TickTick-like look: white (or near-black) background, one bright blue accent,
 * priority colours on checkboxes, hairline dividers. Follows the phone's light/dark setting.
 * Names are kept from the first version so every screen picks up the new palette:
 * navy = page background, panel = cards, raised = selected/pressed, line = dividers,
 * teal and blue = the accent, yellow = medium priority / today, red = high / overdue.
 */
object Lo {
    var dark by mutableStateOf(false)

    val navy get() = if (dark) Color(0xFF131313) else Color(0xFFFFFFFF)
    val panel get() = if (dark) Color(0xFF1E1E1E) else Color(0xFFF6F7F9)
    val raised get() = if (dark) Color(0xFF2A2B2F) else Color(0xFFEDF1FE)
    val line get() = if (dark) Color(0xFF2B2B2B) else Color(0xFFECECEE)
    val text get() = if (dark) Color(0xFFEDEDED) else Color(0xFF1B1B1F)
    val muted get() = if (dark) Color(0xFF8C8C92) else Color(0xFF9A9AA1)
    val blue get() = if (dark) Color(0xFF5B83FF) else Color(0xFF4772FA)
    val teal get() = blue
    val yellow get() = Color(0xFFF5A524)
    val red get() = if (dark) Color(0xFFFF6B6B) else Color(0xFFE5484D)
    val green get() = if (dark) Color(0xFF4CC38A) else Color(0xFF2F9E6B)
    val onAccent get() = Color.White
    val dialog get() = if (dark) Color(0xFF1E1E1E) else Color(0xFFFFFFFF)
    /** Light blue wash for selected chips, pressed rows. */
    val tint get() = if (dark) Color(0xFF243055) else Color(0xFFE8EEFF)
}

@Composable
fun LoTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    if (Lo.dark != dark) Lo.dark = dark
    val scheme = if (dark) darkColorScheme(
        primary = Lo.blue, onPrimary = Lo.onAccent, secondary = Lo.blue, onSecondary = Lo.onAccent,
        background = Lo.navy, onBackground = Lo.text, surface = Lo.navy, onSurface = Lo.text,
        surfaceVariant = Lo.panel, onSurfaceVariant = Lo.muted,
        surfaceContainer = Lo.dialog, surfaceContainerHigh = Lo.dialog, surfaceContainerHighest = Lo.panel,
        surfaceContainerLow = Lo.navy, surfaceContainerLowest = Lo.navy,
        secondaryContainer = Lo.tint, onSecondaryContainer = Lo.blue, primaryContainer = Lo.tint, onPrimaryContainer = Lo.blue,
        outline = Lo.line, outlineVariant = Lo.line, error = Lo.red
    ) else lightColorScheme(
        primary = Lo.blue, onPrimary = Lo.onAccent, secondary = Lo.blue, onSecondary = Lo.onAccent,
        background = Lo.navy, onBackground = Lo.text, surface = Lo.navy, onSurface = Lo.text,
        surfaceVariant = Lo.panel, onSurfaceVariant = Lo.muted,
        surfaceContainer = Lo.dialog, surfaceContainerHigh = Lo.dialog, surfaceContainerHighest = Lo.panel,
        surfaceContainerLow = Lo.navy, surfaceContainerLowest = Lo.navy,
        secondaryContainer = Lo.tint, onSecondaryContainer = Lo.blue, primaryContainer = Lo.tint, onPrimaryContainer = Lo.blue,
        outline = Color(0xFFD9D9DE), outlineVariant = Lo.line, error = Lo.red
    )
    val type = Typography(
        headlineSmall = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
        titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
        bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp)
    )
    MaterialTheme(colorScheme = scheme, typography = type, content = content)
}
