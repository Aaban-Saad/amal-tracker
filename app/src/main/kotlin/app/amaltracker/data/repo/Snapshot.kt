package app.amaltracker.data.repo

import app.amaltracker.i18n.tr
import app.amaltracker.data.local.ExcuseEntity
import app.amaltracker.data.local.LogEntity
import app.amaltracker.data.local.ProfileEntity
import app.amaltracker.data.local.TemplateEntity
import app.amaltracker.data.local.UserAmalEntity
import app.amaltracker.data.local.UserAmalHistoryEntity
import app.amaltracker.data.local.VersionEntity
import app.amaltracker.domain.AmalVersion
import app.amaltracker.domain.AsrMethod
import app.amaltracker.domain.Category
import app.amaltracker.domain.Excuse
import app.amaltracker.domain.ExcuseReason
import app.amaltracker.domain.ExcuseScope
import app.amaltracker.domain.LogEntry
import app.amaltracker.domain.Prayer
import app.amaltracker.domain.PrayerCalculator
import app.amaltracker.domain.PrayerMethod
import app.amaltracker.domain.PrayerSettings
import app.amaltracker.domain.Recurrence
import app.amaltracker.domain.RecurrenceEngine
import app.amaltracker.domain.SalahProfile
import app.amaltracker.domain.SalahTier
import app.amaltracker.domain.ScaleReason
import app.amaltracker.domain.ScoreCalculator
import app.amaltracker.domain.StateChange
import app.amaltracker.domain.TrackedAmal
import app.amaltracker.domain.TrackingType
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

val AmalJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

enum class AmalState { ACTIVE, HIDDEN, ARCHIVED }

/** An amal with everything the screens need: its template, rules and the person's own settings. */
data class AmalInfo(
    val template: TemplateEntity,
    val versions: List<AmalVersion>,
    val user: UserAmalEntity?,
    val tracked: TrackedAmal,
    /** A personal amal of this user (not built in, not a group's or a co-member's). */
    val mine: Boolean = false,
) {
    val id get() = template.id
    val name get() = if (template.ownerType == "system") tr(template.name) else template.name
    val icon get() = template.icon
    val category get() = tracked.category
    val trackingType get() = tracked.trackingType
    val prayer get() = tracked.prayer
    val isBuiltIn get() = template.ownerType == "system"
    val isGroupOwned get() = template.ownerType == "group"
    /** On the list because a group has it in its set. */
    val viaGroup get() = user?.viaGroup
    val state: AmalState get() = when (user?.state) {
        "hidden" -> AmalState.HIDDEN
        "archived" -> AmalState.ARCHIVED
        null -> if (isBuiltIn) AmalState.HIDDEN else AmalState.ARCHIVED
        else -> AmalState.ACTIVE
    }
    val replacement get() = user?.replacement == true

    /** The newest rules, as the editor shows them. */
    val latest: AmalVersion get() = versions.maxBy { it.effectiveFrom }
    val required: Boolean get() = !replacement && (user?.requiredOverride ?: latest.required)
}

/** Everything the app knows, read in one go, from which all screens and scores are computed. */
class Snapshot(
    val profile: ProfileEntity,
    val amals: List<AmalInfo>,
    val logRows: List<LogEntity>,
    val excuseRows: List<ExcuseEntity>,
) {
    val zone: ZoneId = runCatching { ZoneId.of(profile.timezone) }.getOrDefault(ZoneId.systemDefault())
    val scale: SalahProfile = SalahProfile.valueOf(profile.salahProfile)
    val engine = RecurrenceEngine(hijriOffset = profile.hijriOffset)
    val prayers: PrayerCalculator? = if (profile.latitude != null && profile.longitude != null) {
        PrayerCalculator(
            PrayerSettings(profile.latitude, profile.longitude, PrayerMethod.valueOf(profile.prayerMethod), AsrMethod.valueOf(profile.asrMethod)),
            zone,
        )
    } else null

    val excuses: List<Excuse> = excuseRows.map { it.toDomain() }
    val logs: Map<Pair<String, String>, LogEntity> = logRows.associateBy { it.templateId to it.periodKey }
    val startDate: LocalDate = LocalDate.parse(profile.startDate)

    val calc: ScoreCalculator by lazy {
        ScoreCalculator(amals.map { it.tracked }, logRows.map { it.toDomain() }, excuses, engine, scale)
    }

    fun amal(id: String) = amals.firstOrNull { it.id == id }
    fun log(amalId: String, periodKey: String) = logs[amalId to periodKey]

    /** The current amal day: it changes at Fajr, not midnight. */
    fun today(now: LocalDateTime = LocalDateTime.now(zone)): LocalDate =
        engine.amalDate(now) { d -> prayers?.times(d)?.fajr?.toLocalTime() }

    fun now(): LocalDateTime = LocalDateTime.now(zone)
}

fun LogEntity.toDomain() = LogEntry(
    amalId = templateId,
    periodKey = periodKey,
    value = value,
    tier = tier?.let { SalahTier.valueOf(it) },
    prayedAt = prayedAt?.let { LocalDateTime.parse(it) },
    withSunnah = withSunnah,
    scale = scale?.let { SalahProfile.valueOf(it) },
    scaleReason = scaleReason?.let { ScaleReason.valueOf(it) },
    late = late,
)

fun ExcuseEntity.toDomain() = Excuse(
    id = id,
    start = LocalDate.parse(startDate),
    end = LocalDate.parse(endDate),
    reason = ExcuseReason.valueOf(reason),
    scope = AmalJson.decodeFromString(ExcuseScope.serializer(), scope),
)

fun VersionEntity.toDomain() = AmalVersion(
    effectiveFrom = LocalDate.parse(effectiveFrom),
    target = target,
    weight = weight,
    required = required,
    recurrence = AmalJson.decodeFromString(Recurrence.serializer(), recurrence),
    tiers = AmalJson.decodeFromString<Map<String, Int>>(tiers),
)

fun buildAmalInfo(
    t: TemplateEntity,
    versions: List<VersionEntity>,
    user: UserAmalEntity?,
    history: List<UserAmalHistoryEntity>,
    mine: Boolean = false,
): AmalInfo? {
    if (versions.isEmpty()) return null
    val v = versions.map { it.toDomain() }
    val states = history.map { StateChange(LocalDate.parse(it.effectiveFrom), it.active, it.requiredOverride) }
    val tracked = TrackedAmal(
        id = t.id,
        category = Category.fromKey(t.categoryKey),
        trackingType = TrackingType.valueOf(t.trackingType),
        versions = v,
        // Not on the person's list at all: never due.
        states = states.ifEmpty { listOf(StateChange(LocalDate.MAX, active = false)) },
        replacement = user?.replacement == true,
        prayer = t.prayer?.let { Prayer.valueOf(it) },
    )
    return AmalInfo(t, v, user, tracked, mine)
}

/** An amal with its rules only, before a group or person's own choices apply. */
fun trackedAmal(t: TemplateEntity, versions: List<VersionEntity>): TrackedAmal? {
    if (versions.isEmpty()) return null
    return TrackedAmal(
        id = t.id,
        category = Category.fromKey(t.categoryKey),
        trackingType = TrackingType.valueOf(t.trackingType),
        versions = versions.map { it.toDomain() },
        prayer = t.prayer?.let { Prayer.valueOf(it) },
    )
}

/** The log as group boards see it: the value frozen when the edit window closed, if any. */
fun LogEntity.toBoardEntry(): LogEntry? = when {
    boardValue != null -> copy(value = boardValue, tier = boardTier).toDomain()
    deleted -> null
    else -> toDomain()
}
