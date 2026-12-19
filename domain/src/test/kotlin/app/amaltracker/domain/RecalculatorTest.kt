package app.amaltracker.domain

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RecalculatorTest {
    private val start = LocalDate.of(2026, 11, 1)
    private val today = LocalDate.of(2026, 12, 16)
    private val engine = RecurrenceEngine()

    private val azkar = TrackedAmal(
        "azkar", Category.AZKAR, TrackingType.CHECK,
        listOf(AmalVersion(BuiltIns.EPOCH, 1, 3, true, Recurrence.DAILY)), listOf(StateChange(start)),
    )
    private val fajr = TrackedAmal(
        "fajr", Category.SALAH, TrackingType.TIERED,
        listOf(AmalVersion(BuiltIns.EPOCH, 1, 10, true, Recurrence.DAILY)), listOf(StateChange(start)),
    )

    private fun calc(logs: List<LogEntry>, excuses: List<Excuse> = emptyList(), amals: List<TrackedAmal> = listOf(azkar)) =
        ScoreCalculator(amals, logs, excuses, engine, SalahProfile.MOSQUE)

    private fun done(vararg days: LocalDate) = days.map { LogEntry("azkar", it.toString(), 1) }

    @Test
    fun healthMovesTowardRecentEffort() {
        val logs = done(*(0L..20L).map { start.plusDays(it) }.toTypedArray())
        val res = Recalculator.run(calc(logs), start, start.plusDays(20), NafsState())
        assertTrue(res.last().state.health > 95, "health ${res.last().state.health}")
        assertEquals(NafsMood.FLOURISHING, res.last().state.mood)
        assertEquals(21 * 100L, res.last().state.xp)
        assertEquals(21, res.last().state.overallStreak)
    }

    @Test
    fun emaStep() {
        val s = Recalculator.step(NafsState(health = 50.0), 1.0, false)
        assertEquals(62.5, s.health, 1e-9)
        assertEquals(100, s.xp.toInt())
        // Nothing due: unchanged.
        assertEquals(NafsState(health = 50.0), Recalculator.step(NafsState(health = 50.0), null, false))
    }

    @Test
    fun xpOnlyGrowsWhileSteadyOrBetter() {
        // Wilting before and after the day: no XP.
        assertEquals(0L, Recalculator.step(NafsState(health = 30.0), 0.3, false).xp)
        // Dormant: no XP.
        assertEquals(0L, Recalculator.step(NafsState(health = 5.0), 0.1, false).xp)
        // A good day that lifts a wilting tree to Steady earns its XP.
        val lifted = Recalculator.step(NafsState(health = 30.0), 1.0, false)
        assertTrue(lifted.health >= 40.0)
        assertEquals(100L, lifted.xp)
        // Steady but the day drops it to Wilting: no XP.
        assertEquals(0L, Recalculator.step(NafsState(health = 41.0), 0.0, false).xp)
        // Excused days always grow the tree, even while wilting.
        assertEquals(70L, Recalculator.step(NafsState(health = 25.0), 0.7, true).xp)
        // Steady: XP as usual.
        assertEquals(50L, Recalculator.step(NafsState(health = 45.0), 0.5, false).xp)
    }

    @Test
    fun dormantTreeRevivesAfterThreeGoodDays() {
        var s = NafsState(health = 5.0)
        s = Recalculator.step(s, 0.65, false)
        s = Recalculator.step(s, 0.65, false)
        assertTrue(s.health < 40)
        s = Recalculator.step(s, 0.65, false)
        assertEquals(40.0, s.health, 1e-9)
    }

    @Test
    fun excusedDaysKeepTheOverallStreak() {
        val s = Recalculator.step(NafsState(overallStreak = 5), 0.5, excused = true)
        assertEquals(5, s.overallStreak)
        assertEquals(0, Recalculator.step(NafsState(overallStreak = 5), 0.5, excused = false).overallStreak)
    }

    @Test
    fun recalculatingFromAnEditMatchesAFullRun() {
        val logs = done(*(0L..30L).filter { it % 3 != 0L }.map { start.plusDays(it) }.toTypedArray())
        val c = calc(logs)
        val full = Recalculator.run(c, start, start.plusDays(30), NafsState())
        val from = start.plusDays(12)
        val seed = full.single { it.date == from.minusDays(1) }.state
        val partial = Recalculator.run(c, from, start.plusDays(30), seed)
        assertEquals(full.last(), partial.last())
    }

    @Test
    fun levels() {
        assertEquals(1, Levels.levelFor(0))
        assertEquals(1, Levels.levelFor(99))
        assertEquals(2, Levels.levelFor(100))
        assertEquals(3, Levels.levelFor(300))
        assertEquals(GrowthStage.SEEDLING, GrowthStage.forLevel(1))
        assertEquals(GrowthStage.FRUITING, GrowthStage.forLevel(24))
        // A year of steady days (about 76%) reaches Fruiting; eleven months of 80% days does not.
        assertEquals(GrowthStage.FRUITING, GrowthStage.forLevel(Levels.levelFor(365L * 76)))
        assertTrue(GrowthStage.forLevel(Levels.levelFor(330L * 80)) < GrowthStage.FRUITING)
        // Each stage needs more days than the one before.
        val gaps = GrowthStage.entries.zipWithNext { a, b -> b.minXp - a.minXp }
        assertEquals(gaps.sorted(), gaps)
    }

    @Test
    fun streakToleratesAnUnfinishedToday() {
        val logs = done(today.minusDays(1), today.minusDays(2), today.minusDays(3))
        assertEquals(3, Streaks.current(calc(logs), azkar, today))
        assertEquals(4, Streaks.current(calc(logs + done(today)), azkar, today))
    }

    @Test
    fun backfillRepairsAStreak() {
        val gap = done(today.minusDays(1), today.minusDays(3))
        assertEquals(1, Streaks.current(calc(gap), azkar, today))
        assertEquals(3, Streaks.current(calc(gap + done(today.minusDays(2))), azkar, today))
    }

    @Test
    fun bestStreakSurvivesABreak() {
        val logs = done(*(1L..5L).map { today.minusDays(it + 10) }.toTypedArray(), today.minusDays(1), today.minusDays(2))
        assertEquals(StreakSummary(current = 2, best = 5), Streaks.summary(calc(logs), azkar, today))
    }

    @Test
    fun excusedDaysDoNotBreakStreaks() {
        val logs = done(today.minusDays(1), today.minusDays(3))
        val ex = Excuse("e", today.minusDays(2), today.minusDays(2), ExcuseReason.ILLNESS, ExcuseScope(categories = setOf(Category.AZKAR)))
        assertEquals(2, Streaks.current(calc(logs, listOf(ex)), azkar, today))
    }

    @Test
    fun salahStreakNeedsPrayerInItsTime() {
        val logs = listOf(
            LogEntry("fajr", today.minusDays(1).toString(), tier = SalahTier.GOOD),
            LogEntry("fajr", today.minusDays(2).toString(), tier = SalahTier.QADA),
            LogEntry("fajr", today.minusDays(3).toString(), tier = SalahTier.BEST),
        )
        assertEquals(1, Streaks.current(calc(logs, amals = listOf(fajr)), fajr, today))
    }

    @Test
    fun weeklyQuotaStreak() {
        val q = TrackedAmal(
            "q", Category.OTHER, TrackingType.CHECK,
            listOf(AmalVersion(BuiltIns.EPOCH, 1, 2, true, Recurrence(Rule.WeeklyQuota(2)))), listOf(StateChange(start)),
        )
        val r = q.versions[0].recurrence
        val thisWeek = engine.weekStartOf(today)
        val logs = listOf(
            LogEntry("q", engine.periodKey(r, thisWeek.minusDays(1)), 2),
            LogEntry("q", engine.periodKey(r, thisWeek.minusDays(8)), 3),
            LogEntry("q", engine.periodKey(r, thisWeek.minusDays(15)), 1),
        )
        assertEquals(2, Streaks.current(calc(logs, amals = listOf(q)), q, today))
    }

    @Test
    fun optionalAmalsHaveNoStreak() {
        val opt = azkar.copy(states = listOf(StateChange(start, requiredOverride = false)))
        assertEquals(null, Streaks.current(calc(emptyList(), amals = listOf(opt)), opt, today))
    }
}
