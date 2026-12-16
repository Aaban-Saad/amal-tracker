package app.amaltracker.ui.theme

import app.amaltracker.domain.NafsMood
import kotlin.test.Test
import kotlin.test.assertEquals

class NafsPaletteTest {
    @Test
    fun everyMoodHasAFullPalette() {
        NafsMood.entries.forEach { mood ->
            val p = nafsPalette(mood)
            assertEquals(4, p.canopy.size, "canopy stops for $mood")
            assertEquals(2, p.grass.size, "grass stops for $mood")
        }
    }
}
