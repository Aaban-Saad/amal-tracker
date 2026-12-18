package app.amaltracker.ui.theme

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/**
 * Colour tokens of the Amal Tracker UI template. Every theme fills the same
 * roles; names describe the role, not the hue.
 */
@Immutable
data class AmalPalette(
    val key: String,
    val name: String,
    val note: String,
    val isDark: Boolean,
    val bg: Color,
    val bg2: Color,
    val bgGlow: Color,
    val surface: Color,
    val surface2: Color,
    val glass: Color,
    val glassLine: Color,
    val ink: Color,
    val ink2: Color,
    val ink3: Color,
    val line: Color,
    val accent: Color,
    val accent2: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val onAccentSoft: Color,
    val warm: Color,
    val warmSoft: Color,
    val onWarmSoft: Color,
    val rest: Color,
    val restSoft: Color,
    val onRestSoft: Color,
    val glow: Color,
    /** The tab bar; nearly opaque because Compose has no backdrop blur for the template's frosted bar. */
    val nav: Color,
    val shadow: Color,
    /** Strength of the faint tile pattern in the sky, 0 for none. */
    val pattern: Float,
    val error: Color,
)

val IshaTheme = AmalPalette(
    "isha", "Isha", "Indigo night with mint and violet glow", true,
    bg = Color(0xFF0B0E2A), bg2 = Color(0xFF161338), bgGlow = Color(0x4D6E5AFF),
    surface = Color(0xFF1A1F45), surface2 = Color(0xFF232A58),
    glass = Color(0x9E1E2450), glassLine = Color(0x29AAB4FF),
    ink = Color(0xFFF2F1FF), ink2 = Color(0xFFB9B8DE), ink3 = Color(0xFF7F80AE), line = Color(0xFF2D3468),
    accent = Color(0xFF6EE7B7), accent2 = Color(0xFFA78BFA), onAccent = Color(0xFF062A1E),
    accentSoft = Color(0xFF173D45), onAccentSoft = Color(0xFF8FF0CB),
    warm = Color(0xFFFBCB6B), warmSoft = Color(0xFF3A3045), onWarmSoft = Color(0xFFFFD98A),
    rest = Color(0xFFA5B4FC), restSoft = Color(0xFF252B63), onRestSoft = Color(0xFFC9D2FF),
    glow = Color(0x6B6EE7B7), nav = Color(0xFA14163A), shadow = Color(0x66000000), pattern = 0f,
    error = Color(0xFFFF8A8A),
)

val MaghribTheme = AmalPalette(
    "maghrib", "Maghrib", "Plum dusk with lilac and apricot glow", true,
    bg = Color(0xFF160F24), bg2 = Color(0xFF25153C), bgGlow = Color(0x47C878FF),
    surface = Color(0xFF251A3D), surface2 = Color(0xFF30244E),
    glass = Color(0x9930224E), glassLine = Color(0x29DCBEFF),
    ink = Color(0xFFFBF4FF), ink2 = Color(0xFFCDBFE0), ink3 = Color(0xFF8E80A8), line = Color(0xFF3B2D5C),
    accent = Color(0xFFC9A7FF), accent2 = Color(0xFFFFB27A), onAccent = Color(0xFF24103F),
    accentSoft = Color(0xFF3B2B63), onAccentSoft = Color(0xFFDCC6FF),
    warm = Color(0xFFFFC27A), warmSoft = Color(0xFF43293A), onWarmSoft = Color(0xFFFFD3A6),
    rest = Color(0xFF9FC3FF), restSoft = Color(0xFF23305A), onRestSoft = Color(0xFFC7DBFF),
    glow = Color(0x7AC9A7FF), nav = Color(0xFA281A40), shadow = Color(0x6B000000), pattern = 0f,
    error = Color(0xFFFF8F9E),
)

val IznikTheme = AmalPalette(
    "iznik", "Iznik", "Deep cobalt with turquoise glow and a faint tile pattern", true,
    bg = Color(0xFF061A2E), bg2 = Color(0xFF0A2744), bgGlow = Color(0x3D28C8D2),
    surface = Color(0xFF0E2A47), surface2 = Color(0xFF143657),
    glass = Color(0x99103050), glassLine = Color(0x298CE6F0),
    ink = Color(0xFFEEF7FF), ink2 = Color(0xFFA9C3D9), ink3 = Color(0xFF6E8CA8), line = Color(0xFF1D4266),
    accent = Color(0xFF3EE0D0), accent2 = Color(0xFF5B8CFF), onAccent = Color(0xFF04211F),
    accentSoft = Color(0xFF0F3E4A), onAccentSoft = Color(0xFF8FF3E8),
    warm = Color(0xFFF2C14E), warmSoft = Color(0xFF3A3420), onWarmSoft = Color(0xFFFFD97A),
    rest = Color(0xFFF28B82), restSoft = Color(0xFF3E2433), onRestSoft = Color(0xFFFFB8B0),
    glow = Color(0x663EE0D0), nav = Color(0xFA0A243E), shadow = Color(0x6B000000), pattern = 0.5f,
    error = Color(0xFFFF8A8A),
)

val FajrTheme = AmalPalette(
    "fajr", "Fajr", "Light. Lavender dawn with frosted white glass", false,
    bg = Color(0xFFF1EFFA), bg2 = Color(0xFFE3E7F8), bgGlow = Color(0x80FFBE96),
    surface = Color(0xFFFFFFFF), surface2 = Color(0xFFECEBF7),
    glass = Color(0xB8FFFFFF), glassLine = Color(0xF2FFFFFF),
    ink = Color(0xFF171A3A), ink2 = Color(0xFF4D5075), ink3 = Color(0xFF7A7DA0), line = Color(0xFFD9D8EC),
    accent = Color(0xFF0E7A5A), accent2 = Color(0xFF5B4FD6), onAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0xFFDDF1E8), onAccentSoft = Color(0xFF0A5E45),
    warm = Color(0xFFA0620A), warmSoft = Color(0xFFFBEBD0), onWarmSoft = Color(0xFF74470A),
    rest = Color(0xFF4E46C8), restSoft = Color(0xFFE6E4FB), onRestSoft = Color(0xFF3A33A0),
    glow = Color(0x475B4FD6), nav = Color(0xF7FFFFFF), shadow = Color(0x293C3C78), pattern = 0f,
    error = Color(0xFFC0392B),
)

val AmalThemes = listOf(IshaTheme, MaghribTheme, IznikTheme, FajrTheme)

/**
 * The live theme. Reading it inside composition or drawing subscribes to it,
 * so a theme change repaints every screen without threading it through.
 */
object ThemeState {
    var palette by mutableStateOf(IshaTheme)

    private const val PREFS = "ui"
    private const val KEY = "theme"

    fun load(context: Context) {
        val key = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        palette = AmalThemes.firstOrNull { it.key == key } ?: IshaTheme
    }

    fun set(context: Context, theme: AmalPalette) {
        palette = theme
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, theme.key).apply()
    }
}

/** The current theme's colours: `AmalColors.ink`, `AmalColors.accent`… */
val AmalColors: AmalPalette get() = ThemeState.palette
