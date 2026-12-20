package app.amaltracker.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PrayerAndTierTest {
    private val date = LocalDate.of(2026, 12, 16)
    private val dhaka = PrayerCalculator(
        PrayerSettings(23.8103, 90.4125, PrayerMethod.KARACHI, AsrMethod.HANAFI),
        ZoneId.of("Asia/Dhaka"),
    )

    @Test
    fun dhakaTimesAreSane() {
        val t = dhaka.times(date)
        // Published timetables for Dhaka in mid December: Fajr ~5:14, Dhuhr ~11:55, Asr (Hanafi) ~3:39, Maghrib ~5:14, Isha ~6:33.
        assertTrue(t.fajr.hour == 5, "fajr ${t.fajr}")
        assertTrue(t.dhuhr.hour == 11 || t.dhuhr.hour == 12, "dhuhr ${t.dhuhr}")
        assertTrue(t.asr.hour == 15, "asr ${t.asr}")
        assertTrue(t.maghrib.hour == 17, "maghrib ${t.maghrib}")
        assertTrue(t.isha.hour == 18, "isha ${t.isha}")
        assertTrue(t.fajr < t.sunrise && t.sunrise < t.dhuhr && t.dhuhr < t.asr && t.asr < t.maghrib && t.maghrib < t.isha && t.isha < t.nextFajr)
        assertEquals(date.plusDays(1), t.nextFajr.toLocalDate())
    }

    @Test
    fun hanafiAsrIsLater() {
        val shafi = PrayerCalculator(PrayerSettings(23.8103, 90.4125, PrayerMethod.KARACHI, AsrMethod.STANDARD), ZoneId.of("Asia/Dhaka"))
        assertTrue(dhaka.times(date).asr > shafi.times(date).asr)
    }

    @Test
    fun methodSuggestions() {
        assertEquals(PrayerMethod.KARACHI to AsrMethod.HANAFI, PrayerCalculator.suggest(23.81, 90.41))
        assertEquals(PrayerMethod.UMM_AL_QURA, PrayerCalculator.suggest(21.39, 39.86).first)
        assertEquals(PrayerMethod.NORTH_AMERICA, PrayerCalculator.suggest(40.71, -74.0).first)
        assertEquals(PrayerMethod.MUSLIM_WORLD_LEAGUE, PrayerCalculator.suggest(51.5, -0.12).first)
        assertEquals(PrayerMethod.DUBAI, PrayerCalculator.suggest(25.2, 55.27).first)
    }

    private val t = dhaka.times(date)
    private fun at(base: LocalDateTime, minutes: Long) = base.plusMinutes(minutes)

    @Test
    fun timingWindows() {
        val asr = t.asr
        val end = t.end(Prayer.ASR)
        assertEquals(SalahTiming.BEFORE_TIME, SalahTiers.timing(Prayer.ASR, at(asr, -1), t))
        assertEquals(SalahTiming.EARLY, SalahTiers.timing(Prayer.ASR, asr, t))
        val early = SalahTiers.earlyEnd(Prayer.ASR, t)
        assertEquals(SalahTiming.EARLY, SalahTiers.timing(Prayer.ASR, at(early, -1), t))
        assertEquals(SalahTiming.EARLY, SalahTiers.timing(Prayer.ASR, early, t))
        assertEquals(SalahTiming.IN_TIME, SalahTiers.timing(Prayer.ASR, at(early, 1), t))
        val late = SalahTiers.lateStart(Prayer.ASR, t)
        assertEquals(SalahTiming.IN_TIME, SalahTiers.timing(Prayer.ASR, at(late, -1), t))
        assertEquals(SalahTiming.LATE, SalahTiers.timing(Prayer.ASR, late, t))
        assertEquals(SalahTiming.LATE, SalahTiers.timing(Prayer.ASR, at(end, -1), t))
        assertEquals(SalahTiming.QADA, SalahTiers.timing(Prayer.ASR, end, t))
        // Isha prayed after midnight is still in time; it ends at the next Fajr.
        assertEquals(SalahTiming.IN_TIME, SalahTiers.timing(Prayer.ISHA, date.plusDays(1).atTime(0, 30), t))
    }

    @Test
    fun windowsAreQuartersCapped() {
        for (p in Prayer.entries) {
            val len = java.time.Duration.between(t.start(p), t.end(p)).toMinutes()
            val early = java.time.Duration.between(t.start(p), SalahTiers.earlyEnd(p, t)).toMinutes()
            val late = java.time.Duration.between(SalahTiers.lateStart(p, t), t.end(p)).toMinutes()
            assertEquals(minOf(60L, len / 4), early, "$p")
            assertEquals(minOf(30L, len / 4), late, "$p")
            assertTrue(len - early - late >= early, "$p on time keeps the most room")
            println("$p waqt $len min: early $early, on time ${len - early - late}, late $late")
        }
        assertEquals(60L, java.time.Duration.between(t.isha, SalahTiers.earlyEnd(Prayer.ISHA, t)).toMinutes())
        assertTrue(java.time.Duration.between(t.maghrib, SalahTiers.earlyEnd(Prayer.MAGHRIB, t)).toMinutes() < 30)
    }

    @Test
    fun qadaAndMissedAlwaysScoreZero() {
        assertEquals(0, SalahTier.QADA.percent(SalahProfile.HOME, mapOf("home.QADA" to 20)))
        assertEquals(0, SalahTier.QADA.percent(SalahProfile.MOSQUE, emptyMap()))
        assertEquals(0, SalahTier.MISSED.percent(SalahProfile.MOSQUE, emptyMap()))
    }

    @Test
    fun homeSuggestionNeedsSunnahForBest() {
        assertEquals(SalahTier.BEST, SalahTiers.bestAllowed(SalahProfile.HOME, SalahTiming.EARLY, withSunnah = true))
        assertEquals(SalahTier.VERY_GOOD, SalahTiers.bestAllowed(SalahProfile.HOME, SalahTiming.EARLY, withSunnah = false))
        assertEquals(SalahTier.VERY_GOOD, SalahTiers.bestAllowed(SalahProfile.HOME, SalahTiming.IN_TIME, withSunnah = true))
        assertEquals(SalahTier.GOOD, SalahTiers.bestAllowed(SalahProfile.HOME, SalahTiming.LATE, withSunnah = true))
        assertEquals(SalahTier.QADA, SalahTiers.bestAllowed(SalahProfile.HOME, SalahTiming.QADA, withSunnah = true))
        assertNull(SalahTiers.bestAllowed(SalahProfile.HOME, SalahTiming.BEFORE_TIME, withSunnah = true))
    }

    @Test
    fun mosqueIsCappedOnlyByQada() {
        assertEquals(SalahTier.BEST, SalahTiers.bestAllowed(SalahProfile.MOSQUE, SalahTiming.LATE, withSunnah = false))
        assertEquals(SalahTier.QADA, SalahTiers.bestAllowed(SalahProfile.MOSQUE, SalahTiming.QADA, withSunnah = false))
    }

    @Test
    fun canPickLowerButNotHigher() {
        assertEquals(
            listOf(SalahTier.GOOD, SalahTier.QADA),
            SalahTiers.allowed(SalahProfile.HOME, SalahTier.GOOD),
        )
        assertEquals(emptyList(), SalahTiers.allowed(SalahProfile.HOME, null))
        assertEquals(5, SalahTiers.allowed(SalahProfile.MOSQUE, SalahTier.BEST).size)
    }

    @Test
    fun tierOverrides() {
        assertEquals(90, SalahTier.VERY_GOOD.percent(SalahProfile.MOSQUE, mapOf("mosque.VERY_GOOD" to 90)))
        assertEquals(80, SalahTier.VERY_GOOD.percent(SalahProfile.HOME, mapOf("mosque.VERY_GOOD" to 90)))
        assertNull(SalahTier.ALONE_ON_TIME.percent(SalahProfile.HOME, emptyMap()))
    }
}
