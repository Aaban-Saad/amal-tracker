package app.amaltracker.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class NafsMoodTest {
    @Test
    fun boundaries() {
        assertEquals(NafsMood.FLOURISHING, NafsMood.fromHealth(100))
        assertEquals(NafsMood.FLOURISHING, NafsMood.fromHealth(80))
        assertEquals(NafsMood.HEALTHY, NafsMood.fromHealth(79))
        assertEquals(NafsMood.STEADY, NafsMood.fromHealth(40))
        assertEquals(NafsMood.WILTING, NafsMood.fromHealth(39))
        assertEquals(NafsMood.DORMANT, NafsMood.fromHealth(0))
    }

    @Test
    fun clampsOutOfRange() {
        assertEquals(NafsMood.DORMANT, NafsMood.fromHealth(-5))
        assertEquals(NafsMood.FLOURISHING, NafsMood.fromHealth(150))
    }
}
