package app.amaltracker.domain

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Edits to a day more than [DAYS] days after its period ended still change the
 * person's own stats, but group boards keep the value the log had at that mark
 * (board_value and board_tier), so nobody quietly rewrites last month to win.
 */
object EditWindow {
    const val DAYS = 3L

    fun closed(periodEnd: LocalDate, today: LocalDate) = today > periodEnd.plusDays(DAYS)
}

/** One group member as the group scores them. [logs] already carry their frozen board values. */
data class Member(
    val userId: String,
    val scale: SalahProfile,
    val hijriOffset: Int,
    /** First day scored: when they joined the group or started the app, whichever is later. */
    val from: LocalDate,
    val logs: List<LogEntry>,
    val excuses: List<Excuse>,
)

data class BoardResult(
    /** 0 to 1 over the asked range, or null when nothing was due. */
    val score: Double?,
    /** Amals fully done in the range (not counting excused credit). */
    val done: Int,
    /** Days in a row at 70% or more of the group's set. */
    val streak: Int,
    /** Tree health from the group's set, as Today shows it. */
    val health: Double,
    val excusedToday: Boolean,
    /** XP from the group's set, for the tree's growth stage. */
    val xp: Long = 0,
)

/**
 * The leaderboard: every phone scores every member from their logs with the
 * group's own amal set, weights and tier overrides, so a settings change
 * applies at once and nobody trusts a score another phone stored.
 */
object GroupBoard {
    fun result(
        amals: List<TrackedAmal>,
        m: Member,
        weekStart: DayOfWeek,
        tierOverrides: Map<String, Int>,
        range: ClosedRange<LocalDate>,
        today: LocalDate,
    ): BoardResult {
        val calc = ScoreCalculator(amals, m.logs, m.excuses, RecurrenceEngine(m.hijriOffset, weekStart), m.scale, tierOverrides)
        val start = maxOf(range.start, m.from)
        val period = if (start <= range.endInclusive && start <= today) calc.period(start..range.endInclusive, today) else null
        val days = if (m.from <= today) Recalculator.run(calc, m.from, today, NafsState()) else emptyList()
        val cur = days.lastOrNull()
        val prev = days.getOrNull(days.size - 2)
        // Today is still in progress: it can extend the streak and lift the tree, never break or wilt them.
        val streak = when {
            cur != null && (cur.score ?: 0.0) >= NafsState.OVERALL_STREAK_MIN -> cur.state.overallStreak
            else -> prev?.state?.overallStreak ?: 0
        }
        val health = maxOf(prev?.state?.health ?: NafsState.START_HEALTH, cur?.state?.health ?: NafsState.START_HEALTH)
        return BoardResult(
            score = period?.score,
            done = period?.items?.count { it.fraction >= 1.0 && !it.excused } ?: 0,
            streak = streak,
            health = health,
            excusedToday = calc.isExcusedDay(today),
            xp = cur?.state?.xp ?: 0,
        )
    }

    /** A member's score for each of the last [weeks] weeks, oldest first; null before they joined or with nothing due. */
    fun weekly(
        amals: List<TrackedAmal>,
        m: Member,
        weekStart: DayOfWeek,
        tierOverrides: Map<String, Int>,
        weeks: Int,
        today: LocalDate,
    ): List<Pair<LocalDate, Double?>> {
        val engine = RecurrenceEngine(m.hijriOffset, weekStart)
        val calc = ScoreCalculator(amals, m.logs, m.excuses, engine, m.scale, tierOverrides)
        val thisWeek = engine.weekStartOf(today)
        return (weeks - 1 downTo 0).map { i ->
            val ws = thisWeek.minusWeeks(i.toLong())
            val start = maxOf(ws, m.from)
            val end = ws.plusDays(6)
            ws to if (start <= end && start <= today) calc.period(start..end, today).score else null
        }
    }
}
