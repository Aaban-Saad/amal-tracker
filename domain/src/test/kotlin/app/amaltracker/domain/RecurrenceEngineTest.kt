package app.amaltracker.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RecurrenceEngineTest {
    private val engine = RecurrenceEngine()
    private val wed = LocalDate.of(2026, 12, 16)

    @Test
    fun dailyAndWeekdays() {
        assertTrue(engine.isDueOn(Recurrence.DAILY, wed))
        val fridays = Recurrence(Rule.Daily(setOf(5)))
        assertFalse(engine.isDueOn(fridays, wed))
        assertTrue(engine.isDueOn(fridays, LocalDate.of(2026, 12, 18)))
    }

    @Test
    fun weeksRunSaturdayToFriday() {
        assertEquals(LocalDate.of(2026, 12, 12), engine.weekStartOf(wed))
        assertEquals(LocalDate.of(2026, 12, 12), engine.weekStartOf(LocalDate.of(2026, 12, 12)))
        assertEquals(LocalDate.of(2026, 12, 12), engine.weekStartOf(LocalDate.of(2026, 12, 18)))
        assertEquals(LocalDate.of(2026, 12, 19), engine.weekStartOf(LocalDate.of(2026, 12, 19)))
        val monday = RecurrenceEngine(weekStart = java.time.DayOfWeek.MONDAY)
        assertEquals(LocalDate.of(2026, 12, 14), monday.weekStartOf(wed))
    }

    @Test
    fun periodKeys() {
        assertEquals("2026-12-16", engine.periodKey(Recurrence.DAILY, wed))
        assertEquals("W2026-12-12", engine.periodKey(Recurrence(Rule.WeeklyQuota(3)), wed))
        assertEquals("2026-12", engine.periodKey(Recurrence(Rule.MonthlyQuota(2, CalendarKind.GREGORIAN)), wed))
        val h = engine.hijri(wed)!!
        assertEquals("H%04d-%02d".format(h.year, h.month), engine.periodKey(Recurrence(Rule.MonthlyQuota(2, CalendarKind.HIJRI)), wed))
    }

    @Test
    fun hijriDateAndOffset() {
        val h = engine.hijri(wed)!!
        assertEquals(1448, h.year)
        assertEquals(7, h.month) // Rajab (Umm al-Qura)
        val shifted = RecurrenceEngine(hijriOffset = 1).hijri(wed)!!
        assertEquals(engine.hijri(wed.plusDays(1)), shifted)
    }

    @Test
    fun ayyamAlBidFallOnHijri13To15() {
        val r = Recurrence(Rule.MonthlyDays(setOf(13, 14, 15), CalendarKind.HIJRI))
        val due = (0L until 60L).map { wed.plusDays(it) }.filter { engine.isDueOn(r, it) }
        assertTrue(due.size in 5..6, "two Hijri months hold 6 days, got $due")
        due.forEach { assertTrue(engine.hijri(it)!!.day in 13..15) }
    }

    @Test
    fun ramadanSeasonAndArafah() {
        val ramadan = Recurrence(Rule.Daily(), Season(9))
        val days = (0L until 120L).map { wed.plusDays(it) }.filter { engine.isDueOn(ramadan, it) }
        assertTrue(days.size in 29..30)
        days.forEach { assertEquals(9, engine.hijri(it)!!.month) }

        val arafah = Recurrence(Rule.Yearly(12, 9, CalendarKind.HIJRI))
        val a = (0L until 365L).map { wed.plusDays(it) }.filter { engine.isDueOn(arafah, it) }
        assertEquals(1, a.size)
        assertEquals(HijriDate(1448, 12, 9), engine.hijri(a.single()))
    }

    @Test
    fun quotasAreNotBoundToADay() {
        val r = Recurrence(Rule.WeeklyQuota(3))
        assertFalse(engine.isDueOn(r, wed))
        assertTrue(engine.quotaOpenOn(r, wed))
        assertEquals(LocalDate.of(2026, 12, 12)..LocalDate.of(2026, 12, 18), engine.periodRange(r, wed))
    }

    @Test
    fun hijriMonthRangeCoversWholeMonth() {
        val r = Recurrence(Rule.MonthlyQuota(1, CalendarKind.HIJRI))
        val range = engine.periodRange(r, wed)
        val days = java.time.temporal.ChronoUnit.DAYS.between(range.start, range.endInclusive) + 1
        assertTrue(days in 29..30)
        assertEquals(1, engine.hijri(range.start)!!.day)
    }

    @Test
    fun daysRunFajrToFajr() {
        val fajr = { _: LocalDate -> LocalTime.of(5, 10) }
        // Isha at 00:40 belongs to the evening before.
        assertEquals(wed, engine.amalDate(LocalDateTime.of(2026, 12, 17, 0, 40), fajr))
        assertEquals(wed, engine.amalDate(LocalDateTime.of(2026, 12, 17, 5, 9), fajr))
        assertEquals(wed.plusDays(1), engine.amalDate(LocalDateTime.of(2026, 12, 17, 5, 10), fajr))
        // No prayer times: midnight.
        assertEquals(wed.plusDays(1), engine.amalDate(LocalDateTime.of(2026, 12, 17, 0, 40)) { null })
    }
}
