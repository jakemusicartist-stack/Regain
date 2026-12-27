package com.shivam.focus.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalCanvasColor = staticCompositionLocalOf { FocusColors.BgCanvas }

@Composable
fun FocusTheme(
    oledBlack: Boolean = false,
    content: @Composable () -> Unit
) {
    val canvas = if (oledBlack) FocusColors.BgCanvasOled else FocusColors.BgCanvas
    val scheme = darkColorScheme(
        primary = FocusColors.AccentPrimary,
        onPrimary = FocusColors.CtaWhiteContent,
        secondary = FocusColors.AccentWarning,
        onSecondary = Color(0xFF1F1400),
        error = FocusColors.StateBlocked,
        onError = FocusColors.TextPrimary,
        background = canvas,
        onBackground = FocusColors.TextPrimary,
        surface = FocusColors.SurfaceCard,
        onSurface = FocusColors.TextPrimary,
        surfaceVariant = FocusColors.SurfaceElevated,
        onSurfaceVariant = FocusColors.TextSecondary,
        outline = FocusColors.BorderHairline,
        outlineVariant = FocusColors.BorderAlpha
    )
    CompositionLocalProvider(LocalCanvasColor provides canvas) {
        MaterialTheme(
            colorScheme = scheme,
            typography = FocusTypography,
            content = content
        )
    }
}
