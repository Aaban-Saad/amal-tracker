package app.amaltracker.domain

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReminderTest {
    private val dhaka = PrayerCalculator(PrayerSettings(23.8103, 90.4125, PrayerMethod.KARACHI, AsrMethod.HANAFI), ZoneId.of("Asia/Dhaka"))
    private val day = LocalDate.of(2026, 12, 18)

    @Test fun roundTrips() {
        listOf(Reminder.At(LocalTime.of(6, 5)), Reminder.AroundPrayer(Prayer.ASR, -15), Reminder.AroundPrayer(Prayer.FAJR, 30)).forEach {
            assertEquals(it, Reminder.parse(it.encode()))
        }
        assertNull(Reminder.parse(null))
        assertNull(Reminder.parse("prayer:NOPE:5"))
        assertNull(Reminder.parse("{}"))
    }

    @Test fun clockTimeAfterMidnightBelongsToTheNight() {
        assertEquals(day.atTime(21, 0), Reminder.At(LocalTime.of(21, 0)).fireAt(day, dhaka::times))
        // 1 AM is before the next Fajr, so it is the end of this amal day.
        assertEquals(day.plusDays(1).atTime(1, 0), Reminder.At(LocalTime.of(1, 0)).fireAt(day, dhaka::times))
        // Without prayer times the day runs midnight to midnight.
        assertEquals(day.atTime(1, 0), Reminder.At(LocalTime.of(1, 0)).fireAt(day) { null })
    }

    @Test fun aroundPrayer() {
        val asr = dhaka.times(day).asr
        assertEquals(asr.minusMinutes(15), Reminder.AroundPrayer(Prayer.ASR, -15).fireAt(day, dhaka::times))
        assertNull(Reminder.AroundPrayer(Prayer.ASR, 0).fireAt(day) { null })
        assertEquals("15 min before Asr", Reminder.AroundPrayer(Prayer.ASR, -15).describe())
        assertEquals("12:30 PM", Reminder.At(LocalTime.of(12, 30)).describe())
    }
}
