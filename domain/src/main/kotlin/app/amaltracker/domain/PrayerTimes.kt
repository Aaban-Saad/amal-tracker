package app.amaltracker.domain

import com.batoulapps.adhan2.CalculationMethod
import com.batoulapps.adhan2.Coordinates
import com.batoulapps.adhan2.Madhab
import com.batoulapps.adhan2.PrayerTimes
import com.batoulapps.adhan2.data.DateComponents
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

enum class Prayer(private val en: String) {
    FAJR("Fajr"), DHUHR("Dhuhr"), ASR("Asr"), MAGHRIB("Maghrib"), ISHA("Isha");

    val displayName: String get() = Words.t(en)
}

enum class PrayerMethod(val label: String, internal val adhan: CalculationMethod) {
    MUSLIM_WORLD_LEAGUE("Muslim World League", CalculationMethod.MUSLIM_WORLD_LEAGUE),
    KARACHI("University of Islamic Sciences, Karachi", CalculationMethod.KARACHI),
    EGYPTIAN("Egyptian General Authority", CalculationMethod.EGYPTIAN),
    UMM_AL_QURA("Umm al-Qura, Makkah", CalculationMethod.UMM_AL_QURA),
    NORTH_AMERICA("ISNA, North America", CalculationMethod.NORTH_AMERICA),
    DUBAI("Dubai", CalculationMethod.DUBAI),
    QATAR("Qatar", CalculationMethod.QATAR),
    KUWAIT("Kuwait", CalculationMethod.KUWAIT),
    SINGAPORE("Singapore, Malaysia, Indonesia", CalculationMethod.SINGAPORE),
    TURKEY("Diyanet, Turkey", CalculationMethod.TURKEY),
    MOON_SIGHTING("Moonsighting Committee", CalculationMethod.MOON_SIGHTING_COMMITTEE),
}

enum class AsrMethod(private val en: String) {
    STANDARD("Standard (Shafi, Maliki, Hanbali)"),
    HANAFI("Hanafi");

    val label: String get() = Words.t(en)
}

/** Start and end of each prayer's time on one amal day, in local time. */
data class DayPrayerTimes(
    val date: LocalDate,
    val fajr: LocalDateTime,
    val sunrise: LocalDateTime,
    val dhuhr: LocalDateTime,
    val asr: LocalDateTime,
    val maghrib: LocalDateTime,
    val isha: LocalDateTime,
    val nextFajr: LocalDateTime,
    /** The sun sets here; Maghrib is this plus any minutes the method adds. */
    val sunset: LocalDateTime = maghrib,
) {
    fun start(p: Prayer): LocalDateTime = when (p) {
        Prayer.FAJR -> fajr
        Prayer.DHUHR -> dhuhr
        Prayer.ASR -> asr
        Prayer.MAGHRIB -> maghrib
        Prayer.ISHA -> isha
    }

    /** When the time runs out. Isha runs until the next Fajr, matching Fajr-to-Fajr days. */
    fun end(p: Prayer): LocalDateTime = when (p) {
        Prayer.FAJR -> sunrise
        Prayer.DHUHR -> asr
        Prayer.ASR -> maghrib
        Prayer.MAGHRIB -> isha
        Prayer.ISHA -> nextFajr
    }
}

data class PrayerSettings(
    val latitude: Double,
    val longitude: Double,
    val method: PrayerMethod,
    val asr: AsrMethod,
)

/** Prayer times computed on the device with adhan-kotlin. No network. */
class PrayerCalculator(private val settings: PrayerSettings, private val zone: ZoneId) {
    private val coords = Coordinates(settings.latitude, settings.longitude)
    private val params = settings.method.adhan.parameters.copy(
        madhab = if (settings.asr == AsrMethod.HANAFI) Madhab.HANAFI else Madhab.SHAFI,
    )
    private val cache = HashMap<LocalDate, PrayerTimes>()

    private fun raw(date: LocalDate): PrayerTimes = synchronized(cache) {
        cache.getOrPut(date) { PrayerTimes(coords, DateComponents(date.year, date.monthValue, date.dayOfMonth), params) }
    }

    private fun kotlin.time.Instant.local(): LocalDateTime =
        LocalDateTime.ofInstant(Instant.ofEpochMilli(toEpochMilliseconds()), zone)

    fun times(date: LocalDate): DayPrayerTimes {
        val t = raw(date)
        return DayPrayerTimes(
            date = date,
            fajr = t.fajr.local(),
            sunrise = t.sunrise.local(),
            dhuhr = t.dhuhr.local(),
            asr = t.asr.local(),
            maghrib = t.maghrib.local(),
            isha = t.isha.local(),
            nextFajr = raw(date.plusDays(1)).fajr.local(),
            sunset = t.maghrib.local().minusMinutes((params.methodAdjustments.maghrib + params.prayerAdjustments.maghrib).toLong()),
        )
    }

    companion object {
        /**
         * A sensible default method for a place, from rough regional boxes.
         * shortcut: boxes, not borders; the user can always change it in settings.
         */
        fun suggest(lat: Double, lon: Double): Pair<PrayerMethod, AsrMethod> {
            fun box(la1: Double, la2: Double, lo1: Double, lo2: Double) = lat in la1..la2 && lon in lo1..lo2
            return when {
                box(24.4, 26.3, 50.7, 51.7) -> PrayerMethod.QATAR to AsrMethod.STANDARD
                box(28.5, 30.2, 46.5, 48.5) -> PrayerMethod.KUWAIT to AsrMethod.STANDARD
                box(22.5, 26.5, 51.5, 56.5) -> PrayerMethod.DUBAI to AsrMethod.STANDARD
                box(5.0, 37.5, 60.0, 98.0) -> PrayerMethod.KARACHI to AsrMethod.HANAFI      // South Asia
                box(35.5, 42.5, 26.0, 45.0) -> PrayerMethod.TURKEY to AsrMethod.HANAFI      // Turkey
                box(12.0, 32.5, 34.5, 60.0) -> PrayerMethod.UMM_AL_QURA to AsrMethod.STANDARD // Arabian Peninsula
                box(10.0, 38.0, -18.0, 34.5) -> PrayerMethod.EGYPTIAN to AsrMethod.STANDARD  // North Africa
                box(-11.0, 8.0, 95.0, 141.0) -> PrayerMethod.SINGAPORE to AsrMethod.STANDARD // Southeast Asia
                box(14.0, 72.0, -170.0, -50.0) -> PrayerMethod.NORTH_AMERICA to AsrMethod.STANDARD
                else -> PrayerMethod.MUSLIM_WORLD_LEAGUE to AsrMethod.STANDARD
            }
        }
    }
}

data class City(val name: String, val country: String, val latitude: Double, val longitude: Double) {
    val label get() = "$name, $country"
}

/** Cities to pick by hand when location is off. */
val CITIES: List<City> = listOf(
    City("Dhaka", "Bangladesh", 23.8103, 90.4125),
    City("Chattogram", "Bangladesh", 22.3569, 91.7832),
    City("Sylhet", "Bangladesh", 24.8949, 91.8687),
    City("Rajshahi", "Bangladesh", 24.3745, 88.6042),
    City("Khulna", "Bangladesh", 22.8456, 89.5403),
    City("Karachi", "Pakistan", 24.8607, 67.0011),
    City("Lahore", "Pakistan", 31.5204, 74.3587),
    City("Islamabad", "Pakistan", 33.6844, 73.0479),
    City("Delhi", "India", 28.6139, 77.2090),
    City("Mumbai", "India", 19.0760, 72.8777),
    City("Hyderabad", "India", 17.3850, 78.4867),
    City("Kolkata", "India", 22.5726, 88.3639),
    City("Makkah", "Saudi Arabia", 21.3891, 39.8579),
    City("Madinah", "Saudi Arabia", 24.5247, 39.5692),
    City("Riyadh", "Saudi Arabia", 24.7136, 46.6753),
    City("Jeddah", "Saudi Arabia", 21.4858, 39.1925),
    City("Dubai", "UAE", 25.2048, 55.2708),
    City("Abu Dhabi", "UAE", 24.4539, 54.3773),
    City("Doha", "Qatar", 25.2854, 51.5310),
    City("Kuwait City", "Kuwait", 29.3759, 47.9774),
    City("Muscat", "Oman", 23.5880, 58.3829),
    City("Cairo", "Egypt", 30.0444, 31.2357),
    City("Istanbul", "Turkey", 41.0082, 28.9784),
    City("Ankara", "Turkey", 39.9334, 32.8597),
    City("Tehran", "Iran", 35.6892, 51.3890),
    City("Baghdad", "Iraq", 33.3152, 44.3661),
    City("Amman", "Jordan", 31.9454, 35.9284),
    City("Jerusalem", "Palestine", 31.7683, 35.2137),
    City("Casablanca", "Morocco", 33.5731, -7.5898),
    City("Lagos", "Nigeria", 6.5244, 3.3792),
    City("Nairobi", "Kenya", -1.2921, 36.8219),
    City("Kuala Lumpur", "Malaysia", 3.1390, 101.6869),
    City("Jakarta", "Indonesia", -6.2088, 106.8456),
    City("Singapore", "Singapore", 1.3521, 103.8198),
    City("London", "United Kingdom", 51.5074, -0.1278),
    City("Birmingham", "United Kingdom", 52.4862, -1.8904),
    City("Paris", "France", 48.8566, 2.3522),
    City("Berlin", "Germany", 52.5200, 13.4050),
    City("Toronto", "Canada", 43.6532, -79.3832),
    City("New York", "USA", 40.7128, -74.0060),
    City("Chicago", "USA", 41.8781, -87.6298),
    City("Houston", "USA", 29.7604, -95.3698),
    City("Los Angeles", "USA", 34.0522, -118.2437),
    City("Sydney", "Australia", -33.8688, 151.2093),
    City("Melbourne", "Australia", -37.8136, 144.9631),
)
