package app.amaltracker.ui.theme

import android.app.Activity
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private fun scheme(p: AmalPalette) = if (p.isDark) {
    darkColorScheme(
        primary = p.accent, onPrimary = p.onAccent, primaryContainer = p.accentSoft, onPrimaryContainer = p.onAccentSoft,
        secondary = p.warm, onSecondary = p.bg, secondaryContainer = p.warmSoft, onSecondaryContainer = p.onWarmSoft,
        tertiary = p.accent2, onTertiary = p.bg,
        background = p.bg, onBackground = p.ink, surface = p.surface, onSurface = p.ink,
        surfaceVariant = p.surface2, onSurfaceVariant = p.ink2,
        surfaceContainerLowest = p.bg, surfaceContainerLow = p.surface, surfaceContainer = p.surface,
        surfaceContainerHigh = p.surface2, surfaceContainerHighest = p.surface2, surfaceBright = p.surface2,
        outline = p.ink3, outlineVariant = p.line, scrim = SCRIM, error = p.error,
        inverseSurface = p.ink, inverseOnSurface = p.bg, inversePrimary = p.accent2,
    )
} else {
    lightColorScheme(
        primary = p.accent, onPrimary = p.onAccent, primaryContainer = p.accentSoft, onPrimaryContainer = p.onAccentSoft,
        secondary = p.warm, onSecondary = p.surface, secondaryContainer = p.warmSoft, onSecondaryContainer = p.onWarmSoft,
        tertiary = p.accent2, onTertiary = p.surface,
        background = p.bg, onBackground = p.ink, surface = p.surface, onSurface = p.ink,
        surfaceVariant = p.surface2, onSurfaceVariant = p.ink2,
        surfaceContainerLowest = p.surface, surfaceContainerLow = p.surface, surfaceContainer = p.surface,
        surfaceContainerHigh = p.surface2, surfaceContainerHighest = p.surface2, surfaceBright = p.surface,
        outline = p.ink3, outlineVariant = p.line, scrim = SCRIM, error = p.error,
        inverseSurface = p.ink, inverseOnSurface = p.bg, inversePrimary = p.accent2,
    )
}

private val SCRIM = androidx.compose.ui.graphics.Color(0x8C03040E)

@Composable
fun AmalTheme(content: @Composable () -> Unit) {
    val p = AmalColors
    val colors = remember(p) { scheme(p) }
    val view = LocalView.current
    if (!view.isInEditMode) SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !p.isDark
    }
    MaterialTheme(colorScheme = colors, typography = AmalTypography, shapes = AmalShapes) {
        // Screens draw on gradients, not Surfaces, so set the default text colour here.
        CompositionLocalProvider(LocalContentColor provides p.ink, content = content)
    }
}

/** Dark status bar icons over a light sky or theme, light ones over a dark one. */
@Composable
fun StatusBarIcons(dark: Boolean) {
    val view = LocalView.current
    if (!view.isInEditMode) SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = dark
    }
}
