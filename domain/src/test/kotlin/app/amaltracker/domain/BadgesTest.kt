package app.amaltracker.domain

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BadgesTest {
    private val start = LocalDate.of(2026, 1, 1)
    private val today = LocalDate.of(2026, 12, 16)
    private val engine = RecurrenceEngine()

    private fun builtIn(key: String) = BuiltIns.ALL.single { it.key == key }.let {
        TrackedAmal(it.id, it.category, it.trackingType, listOf(BuiltIns.version(it)), listOf(StateChange(start)), prayer = it.prayer)
    }
    private val fajr = builtIn("fajr")
    private val quran = builtIn("quran")
    private val ayyam = builtIn("ayyam_al_bid")
    private val amals = listOf(fajr, quran, ayyam)

    private fun badges(logs: List<LogEntry>, best: Int = 0, full: Int = 0) =
        Badges.evaluate(ScoreCalculator(amals, logs, emptyList(), engine, SalahProfile.HOME), amals, logs, best, full, today).associateBy { it.key }

    @Test
    fun fortyFajrsNeedsAnUnbrokenRun() {
        val run = (1L..40L).map { LogEntry(fajr.id, today.minusDays(it).toString(), tier = SalahTier.VERY_GOOD) }
        assertTrue(badges(run)["fajr40"]!!.earned)
        val broken = run.filterNot { it.periodKey == today.minusDays(20).toString() }
        assertEquals(20, badges(broken)["fajr40"]!!.progress)
    }

    @Test
    fun khatmCountsPages() {
        val logs = (1L..61L).map { LogEntry(quran.id, today.minusDays(it).toString(), 10) }
        val b = badges(logs)["khatm"]!!
        assertEquals(610, b.progress)
        assertTrue(b.earned)
        val k = Stats.khatm(Badges.quranPages(logs), today)
        assertEquals(6, k.pagesInto)
        assertEquals(1, k.completed)
        assertEquals(10.0, k.pacePerDay, 1e-9)
        assertEquals(60, k.daysLeft)
    }

    @Test
    fun whiteDaysNeedAllThreeInOneMonth() {
        val bid = (0L..400L).map { today.minusDays(it) }.filter { engine.hijri(it)?.day in 13..15 }
        val month = engine.monthKey(bid.first(), CalendarKind.HIJRI)
        val three = bid.filter { engine.monthKey(it, CalendarKind.HIJRI) == month }.map { LogEntry(ayyam.id, it.toString(), 1) }
        assertEquals(3, three.size)
        assertTrue(badges(three)["ayyam"]!!.earned)
        assertEquals(2, badges(three.drop(1))["ayyam"]!!.progress)
    }

    @Test
    fun dayStreakBadges() {
        val b = badges(emptyList(), best = 12, full = 1)
        assertTrue(b["full_day"]!!.earned)
        assertTrue(b["week"]!!.earned)
        assertEquals(false, b["forty"]!!.earned)
    }

    @Test
    fun salahQualityCountsUnloggedPastPrayersAsMissed() {
        val logs = listOf(LogEntry(fajr.id, today.minusDays(1).toString(), tier = SalahTier.BEST))
        val calc = ScoreCalculator(amals, logs, emptyList(), engine, SalahProfile.HOME)
        val q = Stats.salahQuality(calc, amals, today.minusDays(2)..today, today)[Prayer.FAJR]!!
        assertEquals(mapOf(SalahTier.BEST to 1, SalahTier.MISSED to 1), q)
    }

    @Test
    fun movingAverageSkipsEmptyDays() {
        assertEquals(listOf(1.0, 0.5, 0.0, null), Stats.movingAverage(listOf(1.0, 0.0, null, null), 2))
    }

    @Test
    fun perAmalCountsDueDoneAndExcused() {
        val week = today.minusDays(6)..today
        val logs = (1L..4L).map { LogEntry(fajr.id, today.minusDays(it).toString(), tier = SalahTier.BEST) }
        val excuse = Excuse("e", today.minusDays(6), today.minusDays(6), ExcuseReason.OTHER, ExcuseScope(categories = setOf(fajr.category)))
        val calc = ScoreCalculator(amals, logs, listOf(excuse), engine, SalahProfile.HOME)
        val f = Stats.perAmal(calc, week, today)[fajr.id]!!
        assertEquals(7, f.due)
        assertEquals(4, f.done)
        assertEquals(1, f.excused)
    }
}
