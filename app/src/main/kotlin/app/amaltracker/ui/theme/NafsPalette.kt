package app.amaltracker.ui.theme

import androidx.compose.ui.graphics.Color
import app.amaltracker.domain.NafsMood

/**
 * Colours of the nafs tree on its floating island, per mood
 * (design/prototype/island.js, PALS).
 *
 * [canopy] runs from the lit highlight to the deepest shade and feeds the
 * soft 3D radial gradient of each leaf cluster. [glow] is the halo behind
 * the island. [grass] is the island top, light to dark.
 */
data class NafsPalette(
    val canopy: List<Color>,
    val glow: Color,
    val grass: List<Color>,
    val earth: List<Color>,
)

private val WarmEarth = listOf(Color(0xFF9A6B4E), Color(0xFF5A3A2C), Color(0xFF2E1C18))
private val FrozenEarth = listOf(Color(0xFF7C86A6), Color(0xFF4A5374), Color(0xFF2C3350))

fun nafsPalette(mood: NafsMood): NafsPalette = when (mood) {
    NafsMood.FLOURISHING -> NafsPalette(
        canopy = listOf(Color(0xFFD6FFE6), Color(0xFF5EE0A0), Color(0xFF1C8A5C), Color(0xFF0B4A33)),
        glow = Color(0xFF3DDC97),
        grass = listOf(Color(0xFF8BF0B5), Color(0xFF2FA36E)),
        earth = WarmEarth,
    )
    NafsMood.HEALTHY -> NafsPalette(
        canopy = listOf(Color(0xFFC8F7DA), Color(0xFF4CC98C), Color(0xFF1B7A52), Color(0xFF0B4030)),
        glow = Color(0xFF34C38A),
        grass = listOf(Color(0xFF7EDDA6), Color(0xFF2A9264)),
        earth = WarmEarth,
    )
    NafsMood.STEADY -> NafsPalette(
        canopy = listOf(Color(0xFFEEF7C4), Color(0xFFB6D86A), Color(0xFF6E9A3A), Color(0xFF3B5A1E)),
        glow = Color(0xFFB8D86A),
        grass = listOf(Color(0xFFBCE08A), Color(0xFF6E9A3A)),
        earth = WarmEarth,
    )
    NafsMood.WILTING -> NafsPalette(
        canopy = listOf(Color(0xFFFFF0C8), Color(0xFFF2B65A), Color(0xFFB9702A), Color(0xFF6A3A14)),
        glow = Color(0xFFF2A64A),
        grass = listOf(Color(0xFFE6C98A), Color(0xFFA57A3A)),
        earth = WarmEarth,
    )
    NafsMood.DORMANT -> NafsPalette(
        canopy = listOf(Color(0xFFFFFFFF), Color(0xFFCFDCF5), Color(0xFF8C9FC6), Color(0xFF4D5D84)),
        glow = Color(0xFF8FB2FF),
        grass = listOf(Color(0xFFF4F8FF), Color(0xFFB9C7E2)),
        earth = FrozenEarth,
    )
}

/** Small decorations on the island: flowers, lantern, fireflies. */
object NafsAccents {
    val Lantern = Color(0xFFFFC857)
    val LanternCore = Color(0xFFFFF6D6)
    val Flowers = listOf(Color(0xFFFF9BB8), Color(0xFFFFE38A), Color(0xFFC8B6FF), Color(0xFFFFFFFF))
    val FlowerCentre = Color(0xFFFFC857)
    val FallingLeaf = Color(0xFFF2B65A)
}
