package com.example.trackgym.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val TrackGymDarkColors =
    darkColorScheme(
        primary = Accent,
        onPrimary = OnAccent,
        secondary = Accent,
        onSecondary = OnAccent,
        background = SurfaceDark,
        onBackground = OnSurface,
        surface = SurfaceDark,
        onSurface = OnSurface,
        surfaceVariant = SurfaceCard,
        onSurfaceVariant = OnSurfaceVariant,
        error = Warning,
        onError = OnSurface,
    )

/**
 * Dark-only theme for v1. Light color tokens can be introduced later behind a settings flag.
 */
@Composable
fun TrackGymTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TrackGymDarkColors,
        typography = TrackGymTypography,
        content = content,
    )
}
