package app.amaltracker.domain

import java.time.LocalDate

data class Badge(val key: String, val title: String, val description: String, val progress: Int, val goal: Int) {
    val earned get() = progress >= goal
}

/**
 * The first set of badges, rebuilt from logs and day scores each time, so
 * backfilling a day can earn one. Once earned in history a badge stays,
 * because it is judged on best runs and totals, not current ones.
 */
object Badges {
    const val KHATM_PAGES = 604

    val FAJR_ID = Ids.builtin("fajr")
    val QURAN_ID = Ids.builtin("quran")
    val AYYAM_AL_BID_ID = Ids.builtin("ayyam_al_bid")

    /**
     * [bestDayStreak] is the longest run of days at 70% or more, [fullDays]
     * the number of days at 100%.
     */
    fun evaluate(calc: ScoreCalculator, amals: List<TrackedAmal>, logs: List<LogEntry>, bestDayStreak: Int, fullDays: Int, today: LocalDate): List<Badge> {
        val fajrBest = amals.firstOrNull { it.id == FAJR_ID }?.let { Streaks.summary(calc, it, today)?.best } ?: 0
        val ayyam = logs.filter { it.amalId == AYYAM_AL_BID_ID && it.value > 0 }
            .mapNotNull { runCatching { LocalDate.parse(it.periodKey) }.getOrNull() }
            .groupingBy { calc.engine.monthKey(it, CalendarKind.HIJRI) }.eachCount()
            .values.maxOrNull() ?: 0
        return listOf(
            Badge("full_day", "First full day", "Every amal due in one day, done", fullDays, 1),
            Badge("week", "A steady week", "Seven days in a row at 70% or more", bestDayStreak, 7),
            Badge("forty", "Forty days", "Forty days in a row at 70% or more", bestDayStreak, 40),
            Badge("fajr40", "Forty Fajrs", "Fajr in its time for 40 days in a row", fajrBest, 40),
            Badge("khatm", "Khatm", "A full Quran, $KHATM_PAGES pages", quranPages(logs).values.sum(), KHATM_PAGES),
            Badge("ayyam", "White days", "All three Ayyam al-Bid fasts in one month", ayyam, 3),
        )
    }

    /** Quran pages read per day. */
    fun quranPages(logs: List<LogEntry>): Map<LocalDate, Int> = logs
        .filter { it.amalId == QURAN_ID && it.value > 0 }
        .mapNotNull { l -> runCatching { LocalDate.parse(l.periodKey) }.getOrNull()?.let { it to l.value } }
        .toMap()
}

/** How one amal went over a range: occurrences due, fully done, excused, and the average completion of the counted ones. */
data class AmalSummary(val due: Int, val done: Int, val excused: Int, val average: Double?)

data class Khatm(val pagesInto: Int, val completed: Int, val pacePerDay: Double, val daysLeft: Int?)

/** Pure numbers behind the Stats tab, so they can be checked without a phone. */
object Stats {
    /** Trailing average over [n] values, skipping days with nothing due. */
    fun movingAverage(values: List<Double?>, n: Int = 7): List<Double?> = values.indices.map { i ->
        values.subList(maxOf(0, i - n + 1), i + 1).filterNotNull().takeIf { it.isNotEmpty() }?.average()
    }

    /** How far into the current khatm, and how long until it ends at the pace of the [paceDays] days before today (today is unfinished). */
    fun khatm(pages: Map<LocalDate, Int>, today: LocalDate, paceDays: Int = 30): Khatm {
        val total = pages.values.sum()
        val into = total % Badges.KHATM_PAGES
        val recent = pages.filterKeys { it >= today.minusDays(paceDays.toLong()) && it < today }.values.sum()
        val pace = recent.toDouble() / paceDays
        val left = Badges.KHATM_PAGES - into
        return Khatm(into, total / Badges.KHATM_PAGES, pace, if (pace > 0) kotlin.math.ceil(left / pace).toInt() else null)
    }

    /**
     * How each prayer was prayed over [range] up to [today]: a count per tier.
     * A due prayer with no log counts as missed once its day is over;
     * excused prayers are left out.
     */
    fun salahQuality(calc: ScoreCalculator, amals: List<TrackedAmal>, range: ClosedRange<LocalDate>, today: LocalDate): Map<Prayer, Map<SalahTier, Int>> =
        amals.filter { it.prayer != null && it.trackingType == TrackingType.TIERED }.associate { a ->
            val counts = HashMap<SalahTier, Int>()
            var d = range.start
            while (d <= range.endInclusive && d <= today) {
                val r = a.rulesOn(d)
                if (r != null && calc.engine.isDueOn(r.recurrence, d) && !calc.isExcused(a, d)) {
                    val tier = calc.log(a.id, calc.engine.periodKey(r.recurrence, d))?.tier ?: if (d < today) SalahTier.MISSED else null
                    if (tier != null) counts.merge(tier, 1, Int::plus)
                }
                d = d.plusDays(1)
            }
            a.prayer!! to counts
        }

    /** Weighted completion per category over [range], from the same items as the period score. */
    fun categoryBalance(calc: ScoreCalculator, amals: List<TrackedAmal>, range: ClosedRange<LocalDate>, today: LocalDate): Map<Category, Double> {
        val cat = amals.associate { it.id to it.category }
        return calc.period(range, today).items.filter { it.counted && it.weight > 0 }
            .groupBy { cat[it.amalId] ?: Category.OTHER }
            .mapValues { (_, items) -> items.sumOf { it.weight * it.fraction } / items.sumOf { it.weight } }
    }

    /** Per amal over [range], from the same items as the period score (quota periods included). */
    fun perAmal(calc: ScoreCalculator, range: ClosedRange<LocalDate>, today: LocalDate): Map<String, AmalSummary> =
        calc.period(range, today).items.groupBy { it.amalId }.mapValues { (_, items) ->
            val counted = items.filter { it.counted }
            AmalSummary(
                due = items.size,
                done = items.count { it.fraction >= 1.0 && !it.excused },
                excused = items.count { it.excused },
                average = counted.takeIf { it.isNotEmpty() }?.map { it.fraction }?.average(),
            )
        }
}
