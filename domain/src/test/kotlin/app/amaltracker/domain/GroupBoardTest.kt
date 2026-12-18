package app.amaltracker.domain

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GroupBoardTest {
    private val day = LocalDate.of(2026, 12, 14) // a Monday
    private fun check(id: String, weight: Int, required: Boolean = true) = TrackedAmal(
        id, Category.AZKAR, TrackingType.CHECK, listOf(AmalVersion(BuiltIns.EPOCH, 1, weight, required, Recurrence.DAILY)),
    )

    @Test
    fun groupScoresOnlyItsOwnSetWithItsWeights() {
        val a = check("a", 3)
        val b = check("b", 3)
        val set = groupAmals(mapOf("a" to a, "b" to b), listOf(GroupAmal("a", day, weightOverride = 10)))
        // Did "b" only: the group, which tracks "a", sees nothing done.
        val m = Member("u", SalahProfile.HOME, 0, day, listOf(LogEntry("b", day.toString(), 1)), emptyList())
        val r = GroupBoard.result(set, m, DayOfWeek.SATURDAY, emptyMap(), day..day, day)
        assertEquals(0.0, r.score)
        assertEquals(0, r.done)
    }

    @Test
    fun excusedDaysCountAtTheMembersOwnLevel() {
        val a = check("a", 3)
        val set = groupAmals(mapOf("a" to a), listOf(GroupAmal("a", day.minusDays(10))))
        val logs = (1..10).map { LogEntry("a", day.minusDays(it.toLong()).toString(), 1) }
        val excuse = Excuse("e", day, day, ExcuseReason.OTHER, ExcuseScope(amalIds = setOf("a")))
        val m = Member("u", SalahProfile.HOME, 0, day.minusDays(10), logs, listOf(excuse))
        val r = GroupBoard.result(set, m, DayOfWeek.SATURDAY, emptyMap(), day..day, day)
        assertEquals(1.0, r.score)
        assertTrue(r.excusedToday)
        assertEquals(11, r.streak)
    }

    @Test
    fun daysBeforeJoiningAreNotScored() {
        val a = check("a", 3)
        val set = groupAmals(mapOf("a" to a), listOf(GroupAmal("a", day.minusDays(30))))
        val m = Member("u", SalahProfile.HOME, 0, day, listOf(LogEntry("a", day.toString(), 1)), emptyList())
        val r = GroupBoard.result(set, m, DayOfWeek.SATURDAY, emptyMap(), day.minusDays(6)..day, day)
        assertEquals(1.0, r.score)
    }

    @Test
    fun tierOverridesApply() {
        val fajr = TrackedAmal("f", Category.SALAH, TrackingType.TIERED, listOf(AmalVersion(BuiltIns.EPOCH, 1, 10, true, Recurrence.DAILY)), prayer = Prayer.FAJR)
        val set = groupAmals(mapOf("f" to fajr), listOf(GroupAmal("f", day)))
        val m = Member("u", SalahProfile.HOME, 0, day, listOf(LogEntry("f", day.toString(), 1, tier = SalahTier.VERY_GOOD)), emptyList())
        val r = GroupBoard.result(set, m, DayOfWeek.SATURDAY, mapOf("home.VERY_GOOD" to 90), day..day, day)
        assertEquals(0.9, r.score!!, 1e-9)
    }

    @Test
    fun editWindowClosesThreeDaysAfterThePeriod() {
        assertFalse(EditWindow.closed(day, day.plusDays(3)))
        assertTrue(EditWindow.closed(day, day.plusDays(4)))
    }
}
