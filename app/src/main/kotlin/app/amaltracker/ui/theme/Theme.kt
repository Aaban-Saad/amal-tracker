package app.amaltracker.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

/** The app is dark only, as in the prototype. */
private val AmalColorScheme = darkColorScheme(
    primary = AmalColors.Glow,
    onPrimary = AmalColors.OnGlow,
    primaryContainer = AmalColors.GlowDeeper,
    onPrimaryContainer = AmalColors.GlowLight,
    secondary = AmalColors.Gold,
    onSecondary = AmalColors.OnGold,
    tertiary = AmalColors.Sky,
    onTertiary = AmalColors.Night,
    background = AmalColors.Night,
    onBackground = AmalColors.TextPrimary,
    surface = AmalColors.Night,
    onSurface = AmalColors.TextPrimary,
    surfaceVariant = AmalColors.NightRaised,
    onSurfaceVariant = AmalColors.TextMuted,
    surfaceContainer = AmalColors.SheetSurface,
    outline = AmalColors.GlassBorderStrong,
    outlineVariant = AmalColors.Divider,
    scrim = AmalColors.Scrim,
    error = AmalColors.Error,
)

@Composable
fun AmalTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AmalColorScheme,
        typography = AmalTypography,
        shapes = AmalShapes,
    ) {
        // Screens draw on gradients, not Surfaces, so set the default text colour here.
        CompositionLocalProvider(LocalContentColor provides AmalColors.TextPrimary, content = content)
    }
}
