package app.amaltracker.domain

import java.time.LocalDate
import kotlin.math.roundToInt

/** Running state carried from one day to the next. */
data class NafsState(
    /** 0 to 100, follows the last week of effort. */
    val health: Double = START_HEALTH,
    /** Only grows, and only while the tree is [GROW_MIN] or better (or the day is excused). */
    val xp: Long = 0,
    /** Days in a row at [OVERALL_STREAK_MIN] or more; excused and empty days keep it. */
    val overallStreak: Int = 0,
    /** Days in a row at [REVIVE_MIN] or more, for the dormancy revival. */
    val goodRun: Int = 0,
) {
    val mood: NafsMood get() = NafsMood.fromHealth(health.roundToInt())
    val level: Int get() = Levels.levelFor(xp)
    val stage: GrowthStage get() = GrowthStage.forLevel(level)

    companion object {
        const val START_HEALTH = 50.0
        const val OVERALL_STREAK_MIN = 0.7
        const val REVIVE_MIN = 0.6
        /** Health the tree needs, after the day counts, to gain XP: Steady or better. */
        const val GROW_MIN = 40
    }
}

data class DayResult(val date: LocalDate, val score: Double?, val excused: Boolean, val state: NafsState)

/**
 * Rebuilds daily scores, the overall streak, nafs health and XP from any
 * date forward. Used after every log, every edit to a past day (from that
 * day on), and when a new day starts. Pure, so every phone agrees.
 */
object Recalculator {
    /** Weight of the newest day in the moving average: 2 / (7 + 1), so the last week matters most. */
    const val ALPHA = 0.25

    fun run(calc: ScoreCalculator, from: LocalDate, to: LocalDate, seed: NafsState): List<DayResult> {
        val out = ArrayList<DayResult>()
        var state = seed
        var d = from
        while (d <= to) {
            val day = calc.day(d)
            state = step(state, day.score, day.excused)
            out += DayResult(d, day.score, day.excused, state)
            d = d.plusDays(1)
        }
        return out
    }

    fun step(prev: NafsState, score: Double?, excused: Boolean): NafsState {
        if (score == null) return prev
        var health = prev.health + ALPHA * (score * 100 - prev.health)
        val goodRun = if (score >= NafsState.REVIVE_MIN) prev.goodRun + 1 else 0
        // A dormant tree revives to 40 after three good days in a row.
        if (goodRun >= 3 && health < 40.0 && prev.health < 40.0) health = 40.0
        val streak = when {
            score >= NafsState.OVERALL_STREAK_MIN -> prev.overallStreak + 1
            excused -> prev.overallStreak
            else -> 0
        }
        health = health.coerceIn(0.0, 100.0)
        // Wilting and dormant trees pause their growth; excused days always grow (habit credit).
        val grows = excused || health.roundToInt() >= NafsState.GROW_MIN
        return NafsState(
            health = health,
            xp = prev.xp + if (grows) (score * 100).roundToInt() else 0,
            overallStreak = streak,
            goodRun = goodRun,
        )
    }
}

object Levels {
    /** Total XP needed to reach [level]: 0, 100, 300, 600, 1000, ... */
    fun xpFor(level: Int): Long = 50L * level * (level - 1)

    fun levelFor(xp: Long): Int {
        var l = 1
        while (xpFor(l + 1) <= xp) l++
        return l
    }
}

/**
 * Growth stages of the tree. Fruiting at level 24 needs 27,600 XP: a year of
 * days at about 76%, so it takes roughly a year of steady effort.
 */
enum class GrowthStage(val minLevel: Int, private val en: String) {
    SEEDLING(1, "Seedling"), SAPLING(4, "Sapling"), YOUNG(9, "Young tree"), MATURE(14, "Mature tree"), FRUITING(24, "Fruiting tree");

    val label: String get() = Words.t(en)

    val minXp: Long get() = Levels.xpFor(minLevel)
    val next: GrowthStage? get() = entries.getOrNull(ordinal + 1)
    /** Cosmetic reward: the lantern hangs on the tree from Young on. */
    val hasLantern: Boolean get() = this >= YOUNG

    companion object {
        fun forLevel(level: Int) = entries.last { level >= it.minLevel }
    }
}

/**
 * Per-amal streaks, rebuilt from logs each time so a backfilled day can
 * repair a broken streak.
 */
object Streaks {
    /** Whether an occurrence counts as done for a streak. */
    fun done(amal: TrackedAmal, fraction: Double, log: LogEntry?): Boolean = when (amal.trackingType) {
        // Salah counts when prayed within its time (better than qada).
        TrackingType.TIERED -> log?.tier?.let { it != SalahTier.QADA && it != SalahTier.MISSED } ?: false
        else -> fraction >= 1.0
    }

    /** Current periods done in a row up to [today], or null for optional amals. */
    fun current(calc: ScoreCalculator, amal: TrackedAmal, today: LocalDate, maxDays: Int = 3650): Int? =
        summary(calc, amal, today, maxDays)?.current

    /**
     * Current and best runs of periods done in a row up to [today]. An
     * unfinished current period does not break a run; excused periods are
     * skipped. Optional amals have no streak (null).
     */
    fun summary(calc: ScoreCalculator, amal: TrackedAmal, today: LocalDate, maxDays: Int = 3650): StreakSummary? {
        val rToday = amal.rulesOn(today) ?: return null
        if (!rToday.required) return null
        val engine = calc.engine
        var run = 0
        var current: Int? = null
        var best = 0
        fun breakRun() {
            if (current == null) current = run
            best = maxOf(best, run)
            run = 0
        }
        var d = today
        val start = amal.trackingStart()
        var steps = 0
        while (d >= start && steps < maxDays) {
            val r = amal.rulesOn(d)
            if (r == null || !r.required) { d = d.minusDays(1); steps++; continue }
            if (r.recurrence.isQuota) {
                if (!engine.quotaOpenOn(r.recurrence, d)) { d = d.minusDays(1); steps++; continue }
                val pr = engine.periodRange(r.recurrence, d)
                val key = engine.periodKey(r.recurrence, d)
                val f = calc.fraction(amal, r, calc.log(amal.id, key))
                when {
                    f >= 1.0 -> run++
                    today in pr -> {}
                    calc.excusedInPeriod(amal, pr, today) -> {}
                    else -> breakRun()
                }
                steps += (java.time.temporal.ChronoUnit.DAYS.between(pr.start, d) + 1).toInt()
                d = pr.start.minusDays(1)
                continue
            }
            if (engine.isDueOn(r.recurrence, d)) {
                val key = engine.periodKey(r.recurrence, d)
                val log = calc.log(amal.id, key)
                val f = calc.fraction(amal, r, log)
                when {
                    done(amal, f, log) -> run++
                    d == today -> {}
                    calc.isExcused(amal, d) -> {}
                    else -> breakRun()
                }
            }
            d = d.minusDays(1)
            steps++
        }
        breakRun()
        return StreakSummary(current ?: 0, best)
    }
}

data class StreakSummary(val current: Int, val best: Int)
