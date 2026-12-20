package app.amaltracker.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFalse

class QiblaTest {
    @Test fun dhakaFacesWestNorthWest() {
        // Published Qibla for Dhaka is about 277.5 degrees.
        assertEquals(277.5, Qibla.bearing(23.8103, 90.4125), 0.5)
        assertEquals(5170.0, Qibla.distanceKm(23.8103, 90.4125), 50.0)
    }

    @Test fun londonAndNewYork() {
        assertEquals(119.0, Qibla.bearing(51.5074, -0.1278), 0.5)
        assertEquals(58.5, Qibla.bearing(40.7128, -74.0060), 0.5)
    }

    @Test fun turnTakesTheShortWay() {
        assertEquals(-20.0, Qibla.turn(10.0, 350.0), 1e-9)
        assertEquals(20.0, Qibla.turn(350.0, 10.0), 1e-9)
        assertTrue(Qibla.aligned(276.0, 277.5))
        assertFalse(Qibla.aligned(270.0, 277.5))
    }

    @Test fun pointNames() {
        assertEquals("W", Qibla.point(277.5))
        assertEquals("N", Qibla.point(359.0))
        assertEquals("SE", Qibla.point(119.0))
    }
}
