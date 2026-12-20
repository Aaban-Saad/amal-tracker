package app.amaltracker.domain

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** The Qibla from any place: great-circle bearing and distance to the Kaaba. */
object Qibla {
    const val KAABA_LAT = 21.422487
    const val KAABA_LON = 39.826206
    private const val EARTH_KM = 6371.0088

    /** Degrees clockwise from true north, 0 until 360. */
    fun bearing(lat: Double, lon: Double): Double {
        val p1 = rad(lat)
        val p2 = rad(KAABA_LAT)
        val dl = rad(KAABA_LON - lon)
        val y = sin(dl) * cos(p2)
        val x = cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl)
        return normalize(deg(atan2(y, x)))
    }

    /** Kilometres along the earth to the Kaaba (haversine). */
    fun distanceKm(lat: Double, lon: Double): Double {
        val dp = rad(KAABA_LAT - lat)
        val dl = rad(KAABA_LON - lon)
        val a = sin(dp / 2) * sin(dp / 2) + cos(rad(lat)) * cos(rad(KAABA_LAT)) * sin(dl / 2) * sin(dl / 2)
        return 2 * EARTH_KM * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    /** The turn from [heading] to [target], -180 until 180; positive means turn right. */
    fun turn(heading: Double, target: Double): Double {
        val d = normalize(target - heading)
        return if (d > 180) d - 360 else d
    }

    /** Facing the Qibla when within [toleranceDeg] either side. */
    fun aligned(heading: Double, target: Double, toleranceDeg: Double = 3.0) = abs(turn(heading, target)) <= toleranceDeg

    /** Eight-point compass name of a bearing: N, NE, E... */
    fun point(bearing: Double): String = POINTS[(normalize(bearing) / 45.0).roundToInt() % 8]

    fun normalize(d: Double): Double = ((d % 360) + 360) % 360

    private val POINTS = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    private fun rad(d: Double) = d * PI / 180
    private fun deg(r: Double) = r * 180 / PI
}
