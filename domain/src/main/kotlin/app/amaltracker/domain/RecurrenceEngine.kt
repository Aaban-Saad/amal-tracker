package app.amaltracker.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import java.time.temporal.TemporalAdjusters

data class HijriDate(val year: Int, val month: Int, val day: Int) {
    val monthName: String get() = Words.t(HIJRI_MONTHS[month - 1])
    override fun toString() = "$day $monthName $year"

    companion object {
        val HIJRI_MONTHS = listOf(
            "Muharram", "Safar", "Rabi al-Awwal", "Rabi al-Akhirah", "Jumada al-Ula", "Jumada al-Akhirah",
            "Rajab", "Shaban", "Ramadan", "Shawwal", "Dhul Qadah", "Dhul Hijjah",
        )
    }
}

/**
 * Decides which amals are due on a date and which period a log belongs to.
 *
 * Period keys: the date for day-bound amals ("2026-12-16"), the week's first
 * day for weekly quotas ("W2026-12-12"), the month for monthly quotas
 * ("2026-12" or "H1448-06").
 *
 * [hijriOffset] shifts the Hijri calendar by whole days to match local moon
 * sighting. Weeks start on [weekStart], Saturday by default.
 */
class RecurrenceEngine(
    val hijriOffset: Int = 0,
    val weekStart: DayOfWeek = DayOfWeek.SATURDAY,
) {
    /** The Hijri date of [date], or null outside the range java.time supports. */
    fun hijri(date: LocalDate): HijriDate? = try {
        val h = HijrahDate.from(date.plusDays(hijriOffset.toLong()))
        HijriDate(h.get(ChronoField.YEAR), h.get(ChronoField.MONTH_OF_YEAR), h.get(ChronoField.DAY_OF_MONTH))
    } catch (_: java.time.DateTimeException) {
        null
    }

    fun inSeason(recurrence: Recurrence, date: LocalDate): Boolean {
        val s = recurrence.season ?: return true
        val h = hijri(date) ?: return false
        return h.month == s.hijriMonth && h.day in s.fromDay..s.toDay
    }

    /** True when an occurrence of this amal belongs to [date] itself (not a quota). */
    fun isDueOn(recurrence: Recurrence, date: LocalDate): Boolean {
        if (!inSeason(recurrence, date)) return false
        return when (val r = recurrence.rule) {
            is Rule.Daily -> r.weekdays.isEmpty() || date.dayOfWeek.value in r.weekdays
            is Rule.MonthlyDays -> dayOfMonth(date, r.calendar)?.let { it in r.days } ?: false
            is Rule.Yearly -> when (r.calendar) {
                CalendarKind.GREGORIAN -> date.monthValue == r.month && date.dayOfMonth == r.day
                CalendarKind.HIJRI -> hijri(date)?.let { it.month == r.month && it.day == r.day } ?: false
            }
            is Rule.WeeklyQuota, is Rule.MonthlyQuota -> false
        }
    }

    /** True when a quota amal can be worked on during [date]. */
    fun quotaOpenOn(recurrence: Recurrence, date: LocalDate) = recurrence.isQuota && inSeason(recurrence, date)

    private fun dayOfMonth(date: LocalDate, cal: CalendarKind): Int? = when (cal) {
        CalendarKind.GREGORIAN -> date.dayOfMonth
        CalendarKind.HIJRI -> hijri(date)?.day
    }

    fun weekStartOf(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(weekStart))
    fun weekOf(date: LocalDate): ClosedRange<LocalDate> = weekStartOf(date).let { it..it.plusDays(6) }

    fun periodKey(recurrence: Recurrence, date: LocalDate): String = when (val r = recurrence.rule) {
        is Rule.WeeklyQuota -> "W" + weekStartOf(date)
        is Rule.MonthlyQuota -> monthKey(date, r.calendar)
        else -> date.toString()
    }

    fun monthKey(date: LocalDate, cal: CalendarKind): String = when (cal) {
        CalendarKind.GREGORIAN -> "%04d-%02d".format(date.year, date.monthValue)
        CalendarKind.HIJRI -> hijri(date)?.let { "H%04d-%02d".format(it.year, it.month) } ?: date.toString()
    }

    /** The days that make up the period containing [date]. */
    fun periodRange(recurrence: Recurrence, date: LocalDate): ClosedRange<LocalDate> = when (val r = recurrence.rule) {
        is Rule.WeeklyQuota -> weekOf(date)
        is Rule.MonthlyQuota -> when (r.calendar) {
            CalendarKind.GREGORIAN -> date.withDayOfMonth(1)..date.with(TemporalAdjusters.lastDayOfMonth())
            CalendarKind.HIJRI -> {
                val key = monthKey(date, CalendarKind.HIJRI)
                var s = date
                while (monthKey(s.minusDays(1), CalendarKind.HIJRI) == key) s = s.minusDays(1)
                var e = date
                while (monthKey(e.plusDays(1), CalendarKind.HIJRI) == key) e = e.plusDays(1)
                s..e
            }
        }
        else -> date..date
    }

    /**
     * The amal day a moment belongs to. Days run Fajr to Fajr, so Isha after
     * midnight and tahajjud before Fajr count for the evening before.
     * [fajrOn] gives Fajr for a date, or null to fall back to midnight.
     */
    fun amalDate(at: LocalDateTime, fajrOn: (LocalDate) -> LocalTime?): LocalDate {
        val fajr = fajrOn(at.toLocalDate()) ?: return at.toLocalDate()
        return if (at.toLocalTime() < fajr) at.toLocalDate().minusDays(1) else at.toLocalDate()
    }
}
