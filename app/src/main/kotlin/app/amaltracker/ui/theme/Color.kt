package app.amaltracker.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Colour tokens taken from the dark, glassy prototype
 * (design/prototype/style.css). Names describe the role, not the hue.
 */
object AmalColors {
    // Surfaces
    val Void = Color(0xFF070B14)          // behind everything
    val Night = Color(0xFF0A1020)         // app background base
    val NightRaised = Color(0xFF121A2E)   // avatar rings, solid chips
    val SheetSurface = Color(0xFF161E32)  // bottom sheets, opaque: no real blur behind, so any see-through reads as clutter
    val NavSurface = Color(0xC7141C2E)    // floating pill nav, 78%
    val Scrim = Color(0x8C03060E)         // behind sheets, 55%

    // Glass
    val GlassFill = Color(0x11FFFFFF)     // 6.5% white
    val GlassFillStrong = Color(0x24FFFFFF) // selected segment, 14%
    val GlassBorder = Color(0x1AFFFFFF)   // 10% white
    val GlassBorderStrong = Color(0x1FFFFFFF) // 12% white
    val Divider = Color(0x12FFFFFF)       // 7% white

    // Text
    val TextPrimary = Color(0xFFEAF0F7)
    val TextSecondary = Color(0xFFB9C6D6)
    val TextMuted = Color(0xFF9AA8BC)
    val TextSubtle = Color(0xFF8E9BB0)
    val TextFaint = Color(0xFF6F7D93)

    // Accent: glow green (primary action, ticks, nav focus)
    val Glow = Color(0xFF3DDC97)
    val GlowLight = Color(0xFF9FF5C9)
    val GlowText = Color(0xFF7EF0B8)
    val GlowDeep = Color(0xFF2FB87A)
    val GlowDeeper = Color(0xFF14784F)
    val OnGlow = Color(0xFF062A1B)

    // Accent: gold (crowns, streaks, rewards)
    val Gold = Color(0xFFF5C26B)
    val GoldLight = Color(0xFFFFE1A0)
    val GoldText = Color(0xFFFFD995)
    val GoldDeep = Color(0xFFE0A33A)
    val OnGold = Color(0xFF3A2A00)

    // Accent: blue (counts, progress toward targets)
    val Sky = Color(0xFF6F9BFF)
    val SkyLight = Color(0xFFAFC8FF)
    val SkyDeep = Color(0xFF4A7BE0)

    // Accent: violet (background haze only)
    val Haze = Color(0xFF786EFF)

    val Error = Color(0xFFFF8A8A)
}

/** Full-screen background gradients, one per mood of the screen. */
object AmalBackdrops {
    /** Today: teal glow over night. Radial, centred near the top. */
    val Today = listOf(Color(0xFF173A3A), Color(0xFF0F1B2E), Color(0xFF0A1020))
    /** Nafs and night scenes. Radial. */
    val Night = listOf(Color(0xFF1D2F4F), Color(0xFF121B33), Color(0xFF0A0F1F))
    /** Groups. Vertical. */
    val Purple = listOf(Color(0xFF22183F), Color(0xFF1A1A3A), Color(0xFF0C1022))
    /** Stats. Vertical. */
    val Blue = listOf(Color(0xFF102640), Color(0xFF0E1A30), Color(0xFF0A1020))
    /** Onboarding and Fajr. Radial. */
    val Dawn = listOf(Color(0xFF3A2C4A), Color(0xFF1A1A33), Color(0xFF0A0F1F))
}
