package app.amaltracker.ui.today

import app.amaltracker.data.local.DayScoreEntity
import app.amaltracker.data.local.LogEntity
import app.amaltracker.data.repo.AmalInfo
import app.amaltracker.data.repo.Snapshot
import app.amaltracker.data.repo.toDomain
import app.amaltracker.domain.Category
import app.amaltracker.domain.DayPrayerTimes
import app.amaltracker.domain.ExcuseReason
import app.amaltracker.domain.HijriDate
import app.amaltracker.domain.Prayer
import app.amaltracker.domain.Rule
import app.amaltracker.domain.SalahProfile
import app.amaltracker.domain.SalahTier
import app.amaltracker.domain.TrackingType
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm")
val TIME_AMPM: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a")

fun SalahTier.shortLabel(scale: SalahProfile): String = when (scale) {
    SalahProfile.MOSQUE -> when (this) {
        SalahTier.BEST -> "Takbir-e-ula"
        SalahTier.VERY_GOOD -> "Jamaat"
        SalahTier.GOOD -> "Masbuq"
        SalahTier.ALONE_ON_TIME -> "Alone"
        SalahTier.QADA -> "Qada"
        SalahTier.MISSED -> "Missed"
    }
    SalahProfile.HOME -> when (this) {
        SalahTier.BEST -> "Early + sunnah"
        SalahTier.VERY_GOOD -> "On time"
        SalahTier.GOOD -> "Late"
        SalahTier.ALONE_ON_TIME -> "Alone"
        SalahTier.QADA -> "Qada"
        SalahTier.MISSED -> "Missed"
    }
}

/** One or two words, to fit the narrow salah cards on Today. */
private fun SalahTier.tileLabel(scale: SalahProfile): String = when (this) {
    SalahTier.BEST -> if (scale == SalahProfile.MOSQUE) "Takbir" else "Early"
    SalahTier.VERY_GOOD -> if (scale == SalahProfile.MOSQUE) "Jamaat" else "On time"
    SalahTier.GOOD -> if (scale == SalahProfile.MOSQUE) "Masbuq" else "Late"
    SalahTier.ALONE_ON_TIME -> "Alone"
    SalahTier.QADA -> "Qada"
    SalahTier.MISSED -> "Missed"
}

data class SalahCard(
    val amal: AmalInfo,
    val prayer: Prayer,
    val adhan: LocalDateTime?,
    val log: LogEntity?,
    val status: String,
    val good: Boolean,
    val now: Boolean,
    val excused: Boolean,
)

data class AmalRow(
    val amal: AmalInfo,
    val subtitle: String,
    val log: LogEntity?,
    val done: Boolean,
    /** e.g. "4 / 10" for counts, "1 of 3" for quotas; null shows a tick. */
    val valueText: String?,
    val excused: Boolean,
    val required: Boolean,
    val isQuota: Boolean,
    val quotaTimes: Int,
)

data class TodayModel(
    val date: LocalDate,
    val today: LocalDate,
    val hijri: HijriDate?,
    val times: DayPrayerTimes?,
    val score: Double?,
    val excusedDay: Boolean,
    val excuseReasons: List<ExcuseReason>,
    val salah: List<SalahCard>,
    val groups: List<Pair<Category, List<AmalRow>>>,
    val replacements: List<AmalRow>,
    val done: Int,
    val due: Int,
    val streak: Int,
    val health: Double,
    val level: Int,
) {
    val isToday get() = date == today
}

fun buildToday(s: Snapshot, date: LocalDate, cache: Map<LocalDate, DayScoreEntity>): TodayModel {
    val today = s.today()
    val calc = s.calc
    val engine = s.engine
    val times = runCatching { s.prayers?.times(date) }.getOrNull()
    val now = s.now()
    val excusedDay = calc.isExcusedDay(date)
    val dayScore = calc.day(date)

    val salah = ArrayList<SalahCard>()
    val rows = ArrayList<AmalRow>()
    val replacements = ArrayList<AmalRow>()
    var done = 0
    var due = 0

    for (a in s.amals) {
        val r = a.tracked.rulesOn(date) ?: continue
        val isQuota = r.recurrence.isQuota
        val dueHere = if (isQuota) engine.quotaOpenOn(r.recurrence, date) else engine.isDueOn(r.recurrence, date)
        if (!dueHere) continue
        if (a.replacement && !excusedDay) continue
        val key = engine.periodKey(r.recurrence, date)
        val log = s.log(a.id, key)
        val f = calc.fraction(a.tracked, r, log?.toDomain())
        val excused = r.required && calc.isExcused(a.tracked, date)

        if (a.trackingType == TrackingType.TIERED && a.prayer != null) {
            val p = a.prayer!!
            val start = times?.start(p)
            val end = times?.end(p)
            val (status, good) = when {
                log?.tier != null -> (if (log.scale == SalahProfile.HOME.name && s.scale == SalahProfile.MOSQUE) "⌂ " else "") +
                    SalahTier.valueOf(log.tier).tileLabel(log.scale?.let { SalahProfile.valueOf(it) } ?: s.scale) to
                    (log.tier != SalahTier.MISSED.name && log.tier != SalahTier.QADA.name)
                excused -> "Excused" to false
                date == today && start != null && now < start -> untilText(now, start) to false
                date == today && start != null && end != null && now < end -> "Now" to false
                else -> "Log" to false
            }
            salah += SalahCard(a, p, start, log, status, good, date == today && start != null && end != null && now >= start && now < end, excused)
            if (r.required) { due++; if (f > 0) done++ }
            continue
        }

        val unit = a.template.unit
        val valueText = when {
            isQuota -> "${log?.value ?: 0} of ${r.recurrence.quotaTimes}"
            a.trackingType == TrackingType.COUNT -> "${log?.value ?: 0} / ${r.target}"
            a.trackingType == TrackingType.DURATION -> "${log?.value ?: 0} / ${r.target} min"
            else -> null
        }
        val period = when (r.recurrence.rule) {
            is Rule.WeeklyQuota -> " this week"
            is Rule.MonthlyQuota -> " this month"
            else -> ""
        }
        val subtitle = buildString {
            append(a.category.displayName)
            when {
                excused -> append(" · Excused")
                isQuota -> append(" · ${r.recurrence.quotaTimes} times$period")
                a.trackingType == TrackingType.COUNT -> append(" · goal ${r.target}${unit?.let { " $it" } ?: ""}")
                a.trackingType == TrackingType.DURATION -> append(" · goal ${r.target} minutes")
                !r.required -> append(" · Optional")
            }
            if (log?.late == true) append(" · logged later")
        }
        val row = AmalRow(a, subtitle, log, f >= 1.0, valueText, excused, r.required, isQuota, r.recurrence.quotaTimes)
        if (a.replacement) replacements += row else rows += row
        if (r.required && !isQuota) { due++; if (f >= 1.0) done++ }
    }

    val order = Category.entries
    val groups = rows.groupBy { it.amal.category }.toList().sortedBy { order.indexOf(it.first) }
        .map { (c, list) -> c to list.sortedWith(compareBy({ it.amal.user?.sortOrder ?: 0 }, { it.amal.name })) }

    val todayRow = cache[date]
    val prevRow = cache[date.minusDays(1)]
    val streak = when {
        todayRow != null && (todayRow.score ?: 0.0) >= 0.7 -> todayRow.overallStreak
        prevRow != null -> prevRow.overallStreak
        else -> todayRow?.overallStreak ?: 0
    }
    val health = displayHealth(cache, date, today)
    val xp = todayRow?.xp ?: prevRow?.xp ?: 0L

    return TodayModel(
        date = date,
        today = today,
        hijri = engine.hijri(date),
        times = times,
        score = dayScore.score,
        excusedDay = excusedDay,
        excuseReasons = s.excuses.filter { date in it }.map { it.reason }.distinct(),
        salah = salah.sortedBy { it.prayer.ordinal },
        groups = groups,
        replacements = replacements,
        done = done,
        due = due,
        streak = streak,
        health = health,
        level = app.amaltracker.domain.Levels.levelFor(xp),
    )
}

/**
 * The tree's health as shown. A day still in progress can lift the tree but
 * not wilt it: until the day ends it shows the better of yesterday and today.
 */
fun displayHealth(cache: Map<LocalDate, DayScoreEntity>, date: LocalDate, today: LocalDate): Double {
    val prev = cache[date.minusDays(1)]?.health
    val cur = cache[date]?.health
    return when {
        cur == null -> prev ?: app.amaltracker.domain.NafsState.START_HEALTH
        date == today && prev != null -> maxOf(prev, cur)
        date == today -> maxOf(app.amaltracker.domain.NafsState.START_HEALTH, cur)
        else -> cur
    }
}

private fun untilText(now: LocalDateTime, start: LocalDateTime): String {
    val m = Duration.between(now, start).toMinutes()
    return if (m >= 60) "in ${m / 60}h ${m % 60}m" else "in ${m}m"
}

fun pct(score: Double?): String = score?.let { (it * 100).roundToInt().toString() } ?: "–"
