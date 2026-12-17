package app.amaltracker.domain

import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min

/** One amal's part in a score. Only [counted] items enter the formula. */
data class ScoreItem(
    val amalId: String,
    val periodKey: String,
    val weight: Double,
    val fraction: Double,
    val required: Boolean,
    /** Excused: [fraction] is the habit credit (or the actual result, if better). */
    val excused: Boolean,
    val counted: Boolean,
)

data class DayScore(
    val date: LocalDate,
    /** 0 to 1, or null when nothing was due. */
    val score: Double?,
    /** Some excuse covers this day (shown with a moon, never as zero). */
    val excused: Boolean,
    val items: List<ScoreItem>,
)

data class PeriodScore(val range: ClosedRange<LocalDate>, val score: Double?, val items: List<ScoreItem>)

/**
 * Scores a person (or one group's view of a person) as a share of their own
 * best possible day: sum(w * f) / sum(w) over the amals due that are required
 * or done. Pure and deterministic, so every phone gets the same numbers.
 *
 * - Optional amals count only when done, so they can lift a score but never lower it.
 * - Excused required amals count at the person's own average over their last
 *   14 due, non-excused occurrences ([HABIT_FALLBACK] with fewer than 3).
 * - Replacement amals show only on excused days and count as optional.
 * - Quotas (N per week or month) are one item of weight w * N, scored in
 *   week and month scores, not daily ones. While their period is open they
 *   count only once met.
 */
class ScoreCalculator(
    private val amals: List<TrackedAmal>,
    logs: List<LogEntry>,
    private val excuses: List<Excuse>,
    val engine: RecurrenceEngine,
    private val defaultScale: SalahProfile,
    /** Group-level tier overrides, keyed like "home.BEST". */
    private val tierOverrides: Map<String, Int> = emptyMap(),
) {
    private val logIndex: Map<Pair<String, String>, LogEntry> = logs.associateBy { it.amalId to it.periodKey }
    private val creditCache = HashMap<Pair<String, LocalDate>, Double>()

    fun log(amalId: String, periodKey: String): LogEntry? = logIndex[amalId to periodKey]

    fun isExcusedDay(date: LocalDate) = excuses.any { date in it }
    fun isExcused(amal: TrackedAmal, date: LocalDate) = excuses.any { date in it && it.scope.covers(amal) }

    fun fraction(amal: TrackedAmal, rules: EffectiveRules, log: LogEntry?): Double {
        if (log == null) return 0.0
        if (rules.recurrence.isQuota) return min(1.0, log.value.toDouble() / rules.recurrence.quotaTimes.coerceAtLeast(1))
        return when (amal.trackingType) {
            TrackingType.CHECK -> if (log.value > 0) 1.0 else 0.0
            TrackingType.COUNT, TrackingType.DURATION ->
                if (rules.target <= 0) (if (log.value > 0) 1.0 else 0.0)
                else min(1.0, log.value.toDouble() / rules.target)
            TrackingType.TIERED -> {
                val tier = log.tier ?: return 0.0
                val pct = tier.percent(log.scale ?: defaultScale, rules.version.tiers + tierOverrides) ?: 0
                pct / 100.0
            }
        }
    }

    /** The fraction an amal reaches on a day-bound occurrence, ignoring excuses. */
    fun fractionOn(amal: TrackedAmal, date: LocalDate): Double? {
        val r = amal.rulesOn(date) ?: return null
        return fraction(amal, r, log(amal.id, engine.periodKey(r.recurrence, date)))
    }

    /** Items for amals bound to [date] (not quotas). */
    fun dayItems(date: LocalDate): List<ScoreItem> {
        val excusedDay = isExcusedDay(date)
        return amals.mapNotNull { a ->
            val r = a.rulesOn(date) ?: return@mapNotNull null
            if (!engine.isDueOn(r.recurrence, date)) return@mapNotNull null
            if (a.replacement && !excusedDay) return@mapNotNull null
            val key = engine.periodKey(r.recurrence, date)
            val f = fraction(a, r, log(a.id, key))
            val excused = r.required && isExcused(a, date)
            val fx = if (excused) max(f, habitCredit(a, date)) else f
            ScoreItem(
                amalId = a.id, periodKey = key, weight = r.weight.toDouble(), fraction = fx,
                required = r.required, excused = excused, counted = r.required || f > 0,
            )
        }
    }

    fun day(date: LocalDate): DayScore {
        val items = dayItems(date)
        return DayScore(date, scoreOf(items), isExcusedDay(date), items)
    }

    /** Week, month or any range: every day-bound occurrence up to [today], plus quota periods. */
    fun period(range: ClosedRange<LocalDate>, today: LocalDate): PeriodScore {
        val items = ArrayList<ScoreItem>()
        var d = range.start
        while (d <= range.endInclusive && d <= today) {
            items += dayItems(d)
            d = d.plusDays(1)
        }
        items += quotaItems(range, today)
        return PeriodScore(range, scoreOf(items), items)
    }

    /**
     * Quota periods that close inside [range], plus the open period holding
     * [today] when it lies inside [range].
     */
    fun quotaItems(range: ClosedRange<LocalDate>, today: LocalDate): List<ScoreItem> {
        val out = ArrayList<ScoreItem>()
        for (a in amals) {
            val seen = HashSet<String>()
            var d = range.start
            val last = minOf(range.endInclusive, today)
            while (d <= last) {
                val r = a.rulesOn(d)
                if (r != null && engine.quotaOpenOn(r.recurrence, d)) {
                    val key = engine.periodKey(r.recurrence, d)
                    if (seen.add(key)) {
                        val pr = engine.periodRange(r.recurrence, d)
                        val inRange = pr.endInclusive in range || today in pr
                        if (inRange) out += quotaItem(a, r, key, pr, today)
                    }
                }
                d = d.plusDays(1)
            }
        }
        return out
    }

    /** One quota period as an item; also used by Today to show "2 of 3 this week". */
    fun quotaItem(a: TrackedAmal, r: EffectiveRules, key: String, pr: ClosedRange<LocalDate>, today: LocalDate): ScoreItem {
        val n = r.recurrence.quotaTimes.coerceAtLeast(1)
        val f = fraction(a, r, log(a.id, key))
        val open = today <= pr.endInclusive
        var excused = false
        var fx = f
        if (r.required && excusedInPeriod(a, pr, today)) {
            excused = true
            fx = max(f, quotaCredit(a, pr))
        }
        val met = f >= 1.0
        val counted = met || (r.required && !open)
        return ScoreItem(a.id, key, r.weight.toDouble() * n, fx, r.required, excused, counted)
    }

    fun excusedInPeriod(a: TrackedAmal, pr: ClosedRange<LocalDate>, today: LocalDate): Boolean {
        var d = pr.start
        while (d <= pr.endInclusive && d <= today) {
            if (isExcused(a, d)) return true
            d = d.plusDays(1)
        }
        return false
    }

    /**
     * Habit credit for a day-bound amal: the average fraction over its last
     * [HABIT_WINDOW] due, non-excused occurrences before [date].
     */
    fun habitCredit(a: TrackedAmal, date: LocalDate): Double = creditCache.getOrPut(a.id to date) {
        val start = a.trackingStart()
        val seen = ArrayList<Double>()
        var d = date.minusDays(1)
        var steps = 0
        while (seen.size < HABIT_WINDOW && d >= start && steps < HABIT_LOOKBACK_DAYS) {
            val r = a.rulesOn(d)
            if (r != null && r.required && engine.isDueOn(r.recurrence, d) && !isExcused(a, d)) {
                seen += fraction(a, r, log(a.id, engine.periodKey(r.recurrence, d)))
            }
            d = d.minusDays(1)
            steps++
        }
        if (seen.size < HABIT_MIN_SAMPLES) HABIT_FALLBACK else seen.average()
    }

    /** Habit credit for a quota: average of its last 4 non-excused, closed periods. */
    private fun quotaCredit(a: TrackedAmal, pr: ClosedRange<LocalDate>): Double {
        val start = a.trackingStart()
        val seen = ArrayList<Double>()
        var end = pr.start.minusDays(1)
        var periods = 0
        while (seen.size < 4 && end >= start && periods < 16) {
            val r = a.rulesOn(end)
            if (r != null && r.recurrence.isQuota) {
                val p = engine.periodRange(r.recurrence, end)
                if (!excusedInPeriod(a, p, p.endInclusive)) {
                    seen += fraction(a, r, log(a.id, engine.periodKey(r.recurrence, end)))
                }
                end = p.start.minusDays(1)
            } else {
                end = end.minusDays(1)
            }
            periods++
        }
        return if (seen.size < 2) HABIT_FALLBACK else seen.average()
    }

    companion object {
        const val HABIT_WINDOW = 14
        const val HABIT_MIN_SAMPLES = 3
        const val HABIT_FALLBACK = 0.7
        const val HABIT_LOOKBACK_DAYS = 400

        fun scoreOf(items: List<ScoreItem>): Double? {
            val counted = items.filter { it.counted }
            val total = counted.sumOf { it.weight }
            if (total <= 0.0) return null
            return counted.sumOf { it.weight * it.fraction } / total
        }
    }
}

/** The first day this amal could have been due. */
fun TrackedAmal.trackingStart(): LocalDate {
    val v = versions.minOfOrNull { it.effectiveFrom } ?: LocalDate.MAX
    val s = states.minOfOrNull { it.effectiveFrom } ?: LocalDate.MAX
    return maxOf(v, s)
}

/** A group's amal set entry over time. */
data class GroupAmal(
    val templateId: String,
    val addedAt: LocalDate,
    val removedAt: LocalDate? = null,
    val required: Boolean? = null,
    val weightOverride: Int? = null,
)

/**
 * The amals as a group scores them: the group's own set, weights and
 * required flags, replacing each person's own choices.
 */
fun groupAmals(templates: Map<String, TrackedAmal>, set: List<GroupAmal>): List<TrackedAmal> =
    set.mapNotNull { g ->
        val t = templates[g.templateId] ?: return@mapNotNull null
        val states = buildList {
            add(StateChange(g.addedAt, active = true, requiredOverride = g.required, weightOverride = g.weightOverride))
            g.removedAt?.let { add(StateChange(it, active = false)) }
        }
        t.copy(states = states, replacement = false)
    }
