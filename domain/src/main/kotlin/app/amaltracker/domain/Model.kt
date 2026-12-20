package app.amaltracker.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.LocalDateTime

/** How an amal is recorded. Fixed for the life of an amal. */
enum class TrackingType { CHECK, COUNT, DURATION, TIERED }

@Serializable
enum class CalendarKind { GREGORIAN, HIJRI }

/** When an amal comes due. Stored as JSON (the `recurrence` jsonb column). */
@Serializable
sealed interface Rule {
    /** Every day, or only on [weekdays] (ISO numbers, 1 = Monday ... 7 = Sunday). */
    @Serializable @SerialName("daily")
    data class Daily(val weekdays: Set<Int> = emptySet()) : Rule

    /** [times] per week, on any days. */
    @Serializable @SerialName("weekly_quota")
    data class WeeklyQuota(val times: Int) : Rule

    /** On set days of the month. */
    @Serializable @SerialName("monthly_days")
    data class MonthlyDays(val days: Set<Int>, val calendar: CalendarKind) : Rule

    /** [times] per month, on any days. */
    @Serializable @SerialName("monthly_quota")
    data class MonthlyQuota(val times: Int, val calendar: CalendarKind) : Rule

    /** Once a year on a fixed date. */
    @Serializable @SerialName("yearly")
    data class Yearly(val month: Int, val day: Int, val calendar: CalendarKind) : Rule
}

/** Limits a rule to part of a Hijri month (Ramadan, the first 10 of Dhul Hijjah). */
@Serializable
data class Season(val hijriMonth: Int, val fromDay: Int = 1, val toDay: Int = 30)

@Serializable
data class Recurrence(val rule: Rule, val season: Season? = null) {
    val isQuota: Boolean get() = rule is Rule.WeeklyQuota || rule is Rule.MonthlyQuota
    val quotaTimes: Int get() = when (rule) {
        is Rule.WeeklyQuota -> rule.times
        is Rule.MonthlyQuota -> rule.times
        else -> 1
    }

    companion object {
        val DAILY = Recurrence(Rule.Daily())
    }
}

/**
 * The scoring rules of an amal from [effectiveFrom] on. A rule change adds a
 * version dated today, so past days keep the score they earned.
 * [tiers] overrides salah tier percents, keyed like "home.BEST".
 */
data class AmalVersion(
    val effectiveFrom: LocalDate,
    val target: Int,
    val weight: Int,
    val required: Boolean,
    val recurrence: Recurrence,
    val tiers: Map<String, Int> = emptyMap(),
)

/**
 * Whether the amal is on this person's (or group's) list from [effectiveFrom]
 * on, with their own overrides. Archiving, hiding and restoring add a change
 * dated today, so history is not rewritten.
 */
data class StateChange(
    val effectiveFrom: LocalDate,
    val active: Boolean = true,
    val requiredOverride: Boolean? = null,
    val weightOverride: Int? = null,
)

/** An amal as one scoring context (a person, or one group) sees it. */
data class TrackedAmal(
    val id: String,
    val category: Category,
    val trackingType: TrackingType,
    val versions: List<AmalVersion>,
    val states: List<StateChange> = listOf(StateChange(LocalDate.MIN)),
    /** Shown and counted (as optional) only on excused days. */
    val replacement: Boolean = false,
    val prayer: Prayer? = null,
) {
    private val sortedVersions = versions.sortedBy { it.effectiveFrom }
    private val sortedStates = states.sortedBy { it.effectiveFrom }

    fun versionOn(date: LocalDate): AmalVersion? = sortedVersions.lastOrNull { it.effectiveFrom <= date }
    fun stateOn(date: LocalDate): StateChange? = sortedStates.lastOrNull { it.effectiveFrom <= date }

    /** The rules in force on [date], or null if the amal is not tracked then. */
    fun rulesOn(date: LocalDate): EffectiveRules? {
        val v = versionOn(date) ?: return null
        val s = stateOn(date) ?: return null
        if (!s.active) return null
        return EffectiveRules(
            version = v,
            weight = (s.weightOverride ?: v.weight).coerceAtLeast(0),
            required = !replacement && (s.requiredOverride ?: v.required),
        )
    }
}

data class EffectiveRules(val version: AmalVersion, val weight: Int, val required: Boolean) {
    val recurrence get() = version.recurrence
    val target get() = version.target
}

enum class ScaleReason(private val en: String) {
    ILLNESS("Illness"), TRAVEL("Travel"), WEATHER("Weather"), OTHER("Other");

    val label: String get() = Words.t(en)
}

/** One person's result for one amal in one period. No log means not done. */
data class LogEntry(
    val amalId: String,
    val periodKey: String,
    val value: Int = 0,
    val tier: SalahTier? = null,
    val prayedAt: LocalDateTime? = null,
    val withSunnah: Boolean = false,
    /** The scale this salah was scored on; null means the person's default. */
    val scale: SalahProfile? = null,
    val scaleReason: ScaleReason? = null,
    val late: Boolean = false,
)

enum class ExcuseReason(private val en: String) {
    MENSTRUATION("Menstruation or postnatal bleeding"),
    ILLNESS("Illness"),
    TRAVEL("Travel"),
    OTHER("Other");

    val label: String get() = Words.t(en)

    /** The default scope: menstruation removes salah and fasting, the rest start empty. */
    fun defaultScope(): ExcuseScope = when (this) {
        MENSTRUATION -> ExcuseScope(categories = setOf(Category.SALAH, Category.SAWM))
        else -> ExcuseScope()
    }
}

/** Which amals an excuse removes: whole categories, or single amals. */
@Serializable
data class ExcuseScope(
    val categories: Set<Category> = emptySet(),
    val amalIds: Set<String> = emptySet(),
) {
    fun covers(amal: TrackedAmal) = amal.category in categories || amal.id in amalIds
    val isEmpty get() = categories.isEmpty() && amalIds.isEmpty()
}

data class Excuse(
    val id: String,
    val start: LocalDate,
    val end: LocalDate,
    val reason: ExcuseReason,
    val scope: ExcuseScope,
) {
    operator fun contains(date: LocalDate) = date in start..end
}
