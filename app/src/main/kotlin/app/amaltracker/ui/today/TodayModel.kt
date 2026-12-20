package app.amaltracker.ui.today

import app.amaltracker.i18n.tr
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

val TIME: DateTimeFormatter get() = DateTimeFormatter.ofPattern("h:mm", app.amaltracker.i18n.I18n.locale)
val TIME_AMPM: DateTimeFormatter get() = DateTimeFormatter.ofPattern("h:mm a", app.amaltracker.i18n.I18n.locale)

fun SalahTier.shortLabel(scale: SalahProfile): String = when (scale) {
    SalahProfile.MOSQUE -> when (this) {
        SalahTier.BEST -> tr("Takbir-e-ula")
        SalahTier.VERY_GOOD -> tr("Jamaat")
        SalahTier.GOOD -> tr("Masbuq")
        SalahTier.ALONE_ON_TIME -> tr("Alone")
        SalahTier.QADA -> tr("Qada")
        SalahTier.MISSED -> tr("Missed")
    }
    SalahProfile.HOME -> when (this) {
        SalahTier.BEST -> tr("Early + sunnah")
        SalahTier.VERY_GOOD -> tr("On time")
        SalahTier.GOOD -> tr("Late")
        SalahTier.ALONE_ON_TIME -> tr("Alone")
        SalahTier.QADA -> tr("Qada")
        SalahTier.MISSED -> tr("Missed")
    }
}

/** One or two words, to fit the narrow salah cards on Today. */
private fun SalahTier.tileLabel(scale: SalahProfile): String = when (this) {
    SalahTier.BEST -> if (scale == SalahProfile.MOSQUE) tr("Takbir") else tr("Early")
    SalahTier.VERY_GOOD -> if (scale == SalahProfile.MOSQUE) tr("Jamaat") else tr("On time")
    SalahTier.GOOD -> if (scale == SalahProfile.MOSQUE) tr("Masbuq") else tr("Late")
    SalahTier.ALONE_ON_TIME -> tr("Alone")
    SalahTier.QADA -> tr("Qada")
    SalahTier.MISSED -> tr("Missed")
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
    /** Today's prayer whose time hasn't begun yet. */
    val upcoming: Boolean = false,
    /** When its time runs out. */
    val end: LocalDateTime? = null,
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
                excused -> tr("Excused") to false
                date == today && start != null && now < start -> untilText(now, start) to false
                date == today && start != null && end != null && now < end -> tr("Now") to false
                else -> tr("Log") to false
            }
            salah += SalahCard(a, p, start, log, status, good, date == today && start != null && end != null && now >= start && now < end, excused, date == today && start != null && now < start, end)
            if (r.required) { due++; if (f > 0) done++ }
            continue
        }

        val unit = a.template.unit
        val valueText = when {
            isQuota -> tr("{0} of {1}", log?.value ?: 0, r.recurrence.quotaTimes)
            a.trackingType == TrackingType.COUNT -> "${log?.value ?: 0} / ${r.target}"
            a.trackingType == TrackingType.DURATION -> tr("{0} / {1} min", log?.value ?: 0, r.target)
            else -> null
        }
        val period = when (r.recurrence.rule) {
            is Rule.WeeklyQuota -> tr(" this week")
            is Rule.MonthlyQuota -> tr(" this month")
            else -> ""
        }
        val subtitle = buildString {
            append(a.category.displayName)
            when {
                excused -> append(tr(" · Excused"))
                isQuota -> append(tr(" · {0} times{1}", r.recurrence.quotaTimes, period))
                a.trackingType == TrackingType.COUNT -> append(tr(" · goal {0}", listOfNotNull(r.target, unit?.let { tr(it) }).joinToString(" ")))
                a.trackingType == TrackingType.DURATION -> append(tr(" · goal {0} minutes", r.target))
                !r.required -> append(tr(" · Optional"))
            }
            if (log?.late == true) append(tr(" · logged later"))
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

/** The prayer whose time is running now, or, between Sunrise and Dhuhr, the one coming next. */
data class Waqt(val prayer: Prayer, val start: LocalDateTime, val end: LocalDateTime, val current: Boolean, val lateStart: LocalDateTime?)

fun waqtAt(times: DayPrayerTimes, now: LocalDateTime): Waqt? {
    Prayer.entries.firstOrNull { now >= times.start(it) && now < times.end(it) }?.let {
        return Waqt(it, times.start(it), times.end(it), true, app.amaltracker.domain.SalahTiers.lateStart(it, times))
    }
    val next = Prayer.entries.firstOrNull { now < times.start(it) } ?: return null
    return Waqt(next, times.start(next), times.end(next), false, null)
}

private fun untilText(now: LocalDateTime, start: LocalDateTime): String {
    val m = Duration.between(now, start).toMinutes()
    return if (m >= 60) tr("in {0}h {1}m", m / 60, m % 60) else tr("in {0}m", m)
}

fun pct(score: Double?): String = score?.let { (it * 100).roundToInt().toString() } ?: "–"
