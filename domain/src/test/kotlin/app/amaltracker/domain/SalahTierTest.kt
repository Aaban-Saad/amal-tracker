package app.amaltracker.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SalahTierTest {
    @Test
    fun mosqueScaleMatchesPlan() {
        assertEquals(
            listOf(100, 85, 70, 50, 20, 0),
            SalahTier.forProfile(SalahProfile.MOSQUE).map { it.percent(SalahProfile.MOSQUE) },
        )
    }

    @Test
    fun homeScaleSkipsPrayedAlone() {
        assertEquals(
            listOf(100, 80, 60, 20, 0),
            SalahTier.forProfile(SalahProfile.HOME).map { it.percent(SalahProfile.HOME) },
        )
        assertNull(SalahTier.ALONE_ON_TIME.percent(SalahProfile.HOME))
    }

    @Test
    fun bothScalesReachFullScore() {
        SalahProfile.entries.forEach { assertEquals(100, SalahTier.BEST.percent(it)) }
    }
}
