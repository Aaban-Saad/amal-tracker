package app.amaltracker.domain

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val EPS = 1e-9

class ScoreCalculatorTest {
    private val start = LocalDate.of(2026, 11, 1)
    private val today = LocalDate.of(2026, 12, 16) // Wednesday
    private val engine = RecurrenceEngine()

    private fun amal(
        id: String,
        type: TrackingType = TrackingType.CHECK,
        weight: Int = 3,
        required: Boolean = true,
        target: Int = 1,
        recurrence: Recurrence = Recurrence.DAILY,
        category: Category = Category.AZKAR,
        replacement: Boolean = false,
        states: List<StateChange> = listOf(StateChange(start)),
        extraVersions: List<AmalVersion> = emptyList(),
    ) = TrackedAmal(
        id, category, type,
        listOf(AmalVersion(BuiltIns.EPOCH, target, weight, required, recurrence)) + extraVersions,
        states, replacement,
    )

    private val fajr = amal("fajr", TrackingType.TIERED, weight = 10, category = Category.SALAH)
    private val azkar = amal("azkar", weight = 3)
    private val quran = amal("quran", TrackingType.COUNT, weight = 5, target = 10, category = Category.TILAWAT)
    private val tahajjud = amal("tahajjud", weight = 5, required = false, category = Category.SALAH)

    private fun calc(
        amals: List<TrackedAmal>,
        logs: List<LogEntry>,
        excuses: List<Excuse> = emptyList(),
        scale: SalahProfile = SalahProfile.MOSQUE,
        overrides: Map<String, Int> = emptyMap(),
    ) = ScoreCalculator(amals, logs, excuses, engine, scale, overrides)

    private fun log(id: String, d: LocalDate, value: Int = 1, tier: SalahTier? = null, scale: SalahProfile? = null) =
        LogEntry(id, d.toString(), value, tier, scale = scale)

    @Test
    fun weightedShareOfBestDay() {
        val c = calc(
            listOf(fajr, azkar, quran),
            listOf(log("fajr", today, tier = SalahTier.VERY_GOOD), log("azkar", today), log("quran", today, 4)),
        )
        // (10*0.85 + 3*1 + 5*0.4) / 18
        assertEquals((8.5 + 3 + 2) / 18, c.day(today).score!!, EPS)
    }

    @Test
    fun nothingDoneIsZeroNothingDueIsNull() {
        assertEquals(0.0, calc(listOf(fajr), emptyList()).day(today).score!!, EPS)
        assertNull(calc(listOf(fajr), emptyList()).day(start.minusDays(1)).score)
        assertNull(calc(emptyList(), emptyList()).day(today).score)
    }

    @Test
    fun countsCapAtTarget() {
        assertEquals(1.0, calc(listOf(quran), listOf(log("quran", today, 25))).day(today).score!!, EPS)
    }

    @Test
    fun optionalCountsOnlyWhenDone() {
        assertEquals(1.0, calc(listOf(azkar, tahajjud), listOf(log("azkar", today))).day(today).score!!, EPS)
        assertEquals(1.0, calc(listOf(azkar, tahajjud), listOf(log("azkar", today), log("tahajjud", today))).day(today).score!!, EPS)
        // An optional amal done can lift a day.
        val c = calc(listOf(azkar, tahajjud), listOf(log("tahajjud", today)))
        assertEquals(5.0 / 8, c.day(today).score!!, EPS)
    }

    @Test
    fun homeAndMosqueBothReachFull() {
        val best = listOf(log("fajr", today, tier = SalahTier.BEST))
        assertEquals(1.0, calc(listOf(fajr), best, scale = SalahProfile.HOME).day(today).score!!, EPS)
        assertEquals(1.0, calc(listOf(fajr), best, scale = SalahProfile.MOSQUE).day(today).score!!, EPS)
        // The same tier is worth less on mosque than home only where the plan says so.
        val vg = listOf(log("fajr", today, tier = SalahTier.VERY_GOOD))
        assertEquals(0.80, calc(listOf(fajr), vg, scale = SalahProfile.HOME).day(today).score!!, EPS)
        assertEquals(0.85, calc(listOf(fajr), vg, scale = SalahProfile.MOSQUE).day(today).score!!, EPS)
    }

    @Test
    fun aLogScoresOnTheScaleItWasLoggedWith() {
        // Mosque person prays alone at home while ill, logged on the home scale with a reason.
        val l = listOf(log("fajr", today, tier = SalahTier.VERY_GOOD, scale = SalahProfile.HOME))
        assertEquals(0.80, calc(listOf(fajr), l, scale = SalahProfile.MOSQUE).day(today).score!!, EPS)
    }

    @Test
    fun groupTierOverrides() {
        val l = listOf(log("fajr", today, tier = SalahTier.VERY_GOOD))
        assertEquals(0.9, calc(listOf(fajr), l, overrides = mapOf("mosque.VERY_GOOD" to 90)).day(today).score!!, EPS)
    }

    @Test
    fun ruleChangesApplyFromTheirDateOnly() {
        val changed = amal("quran", TrackingType.COUNT, weight = 5, target = 10, extraVersions = listOf(
            AmalVersion(today, target = 20, weight = 5, required = true, recurrence = Recurrence.DAILY),
        ))
        val c = calc(listOf(changed), listOf(log("quran", today.minusDays(1), 10), log("quran", today, 10)))
        assertEquals(1.0, c.day(today.minusDays(1)).score!!, EPS)
        assertEquals(0.5, c.day(today).score!!, EPS)
    }

    @Test
    fun archivingStopsFutureDaysButKeepsThePast() {
        val archived = amal("azkar", states = listOf(StateChange(start), StateChange(today, active = false)))
        val c = calc(listOf(archived, quran), listOf(log("azkar", today.minusDays(1))))
        assertEquals(3.0 / 8, c.day(today.minusDays(1)).score!!, EPS)
        assertEquals(0.0, c.day(today).score!!, EPS)
        assertTrue(c.day(today).items.none { it.amalId == "azkar" })
    }

    @Test
    fun requiredOverrideFromState() {
        val madeOptional = amal("azkar", states = listOf(StateChange(start, requiredOverride = false)))
        assertNull(calc(listOf(madeOptional), emptyList()).day(today).score)
    }

    @Test
    fun excusedAmalsGetHabitCredit() {
        // Fajr done at BEST on 7 of the last 14 days, MISSED-by-absence on the rest: credit 0.5.
        val logs = (1L..14L).filter { it % 2 == 0L }.map { log("fajr", today.minusDays(it), tier = SalahTier.BEST) }
        val ex = Excuse("e", today, today, ExcuseReason.MENSTRUATION, ExcuseReason.MENSTRUATION.defaultScope())
        val c = calc(listOf(fajr, azkar), logs + log("azkar", today), listOf(ex))
        val day = c.day(today)
        assertTrue(day.excused)
        val f = day.items.single { it.amalId == "fajr" }
        assertTrue(f.excused)
        assertEquals(0.5, f.fraction, EPS)
        assertEquals((10 * 0.5 + 3) / 13, day.score!!, EPS)
        // Azkar is not in the menstruation scope.
        assertFalse(day.items.single { it.amalId == "azkar" }.excused)
    }

    @Test
    fun habitCreditSkipsExcusedDaysAndFallsBackTo70() {
        val newcomer = amal("fajr", TrackingType.TIERED, weight = 10, category = Category.SALAH, states = listOf(StateChange(today.minusDays(2))))
        val ex = Excuse("e", today, today, ExcuseReason.ILLNESS, ExcuseScope(amalIds = setOf("fajr")))
        assertEquals(0.7, calc(listOf(newcomer), emptyList(), listOf(ex)).day(today).score!!, EPS)

        // Excused days in the window are skipped, not averaged in.
        val logs = (1L..40L).map { log("fajr", today.minusDays(it), tier = SalahTier.BEST) }
        val long = Excuse("e2", today.minusDays(10), today, ExcuseReason.MENSTRUATION, ExcuseReason.MENSTRUATION.defaultScope())
        assertEquals(1.0, calc(listOf(fajr), logs.filter { it.periodKey < today.minusDays(10).toString() }, listOf(long)).day(today).score!!, EPS)
    }

    @Test
    fun excusedButDoneAnywayKeepsTheBetterValue() {
        val ex = Excuse("e", today, today, ExcuseReason.ILLNESS, ExcuseScope(categories = setOf(Category.AZKAR)))
        assertEquals(1.0, calc(listOf(azkar), listOf(log("azkar", today)), listOf(ex)).day(today).score!!, EPS)
    }

    @Test
    fun replacementAmalsOnlyOnExcusedDays() {
        val dhikr = amal("dhikr", weight = 3, required = true, replacement = true)
        val ex = Excuse("e", today, today, ExcuseReason.MENSTRUATION, ExcuseReason.MENSTRUATION.defaultScope())
        val c = calc(listOf(fajr, dhikr), listOf(log("dhikr", today), log("dhikr", today.minusDays(1))), listOf(ex))
        assertTrue(c.day(today.minusDays(1)).items.none { it.amalId == "dhikr" })
        val item = c.day(today).items.single { it.amalId == "dhikr" }
        assertFalse(item.required) // always optional
        // Not done: does not pull the day down.
        val newFajr = fajr.copy(states = listOf(StateChange(today.minusDays(1))))
        val c2 = calc(listOf(newFajr, dhikr), emptyList(), listOf(ex))
        assertEquals(0.7, c2.day(today).score!!, EPS)
        // Done: lifts it above the credited average.
        val c3 = calc(listOf(newFajr, dhikr), listOf(log("dhikr", today)), listOf(ex))
        assertEquals((10 * 0.7 + 3) / 13, c3.day(today).score!!, EPS)
    }

    @Test
    fun weeklyQuotaCountsOnceMetWhileOpen() {
        val gym = amal("visit", weight = 2, recurrence = Recurrence(Rule.WeeklyQuota(3)))
        val week = engine.weekOf(today)
        val key = engine.periodKey(gym.versions[0].recurrence, today)
        // Open week, 2 of 3: not counted yet.
        val open = calc(listOf(gym), listOf(LogEntry("visit", key, 2))).period(week, today)
        assertNull(open.score)
        assertFalse(open.items.single().counted)
        // Met: counted with weight 2 * 3.
        val met = calc(listOf(gym, azkar), listOf(LogEntry("visit", key, 3)))
        val p = met.period(week.start..week.start, today) // a day range inside the open week still sees it
        assertTrue(p.items.any { it.amalId == "visit" && it.counted && it.weight == 6.0 })
        // Closed week, 2 of 3: counted at 2/3.
        val closedDay = week.endInclusive.plusDays(1)
        val closed = calc(listOf(gym), listOf(LogEntry("visit", key, 2)))
        assertEquals(2.0 / 3, closed.period(week, closedDay).score!!, EPS)
    }

    @Test
    fun quotasStayOutOfDailyScores() {
        val gym = amal("visit", weight = 2, recurrence = Recurrence(Rule.WeeklyQuota(3)))
        assertNull(calc(listOf(gym), emptyList()).day(today).score)
    }

    @Test
    fun weekScoreOverEveryOccurrence() {
        val week = engine.weekOf(today) // Sat 12th .. Fri 18th, today Wed 16th
        val logs = listOf(log("azkar", week.start), log("azkar", week.start.plusDays(1)))
        // 5 days so far (Sat..Wed), 2 done.
        assertEquals(2.0 / 5, calc(listOf(azkar), logs).period(week, today).score!!, EPS)
    }

    @Test
    fun groupScoresUseTheGroupSet() {
        val templates = listOf(fajr, azkar, quran).associateBy { it.id }
        val set = listOf(
            GroupAmal("fajr", addedAt = start, weightOverride = 20),
            GroupAmal("quran", addedAt = start, required = false),
        )
        val logs = listOf(log("fajr", today, tier = SalahTier.BEST), log("azkar", today))
        val personal = calc(listOf(fajr, azkar, quran), logs).day(today).score!!
        val group = calc(groupAmals(templates, set), logs).day(today).score!!
        assertEquals((10 + 3) / 18.0, personal, EPS)
        assertEquals(1.0, group, EPS) // only fajr counts: azkar not in the set, quran optional and not done
    }
}
