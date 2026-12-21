package app.amaltracker.data.repo

import app.amaltracker.i18n.tr
import app.amaltracker.data.local.AmalDao
import app.amaltracker.data.local.CoProfileEntity
import app.amaltracker.data.local.DayScoreEntity
import app.amaltracker.data.local.GroupAmalEntity
import app.amaltracker.data.local.GroupDao
import app.amaltracker.data.local.GroupEntity
import app.amaltracker.data.local.LogEntity
import app.amaltracker.data.local.TemplateEntity
import app.amaltracker.data.sync.Syncer
import app.amaltracker.di.SupabaseModule
import app.amaltracker.domain.AmalVersion
import app.amaltracker.domain.BoardResult
import app.amaltracker.domain.EditWindow
import app.amaltracker.domain.Excuse
import app.amaltracker.domain.ExcuseReason
import app.amaltracker.domain.ExcuseScope
import app.amaltracker.domain.GroupAmal
import app.amaltracker.domain.GroupBoard
import app.amaltracker.domain.Ids
import app.amaltracker.domain.Member
import app.amaltracker.domain.NafsState
import app.amaltracker.domain.Recalculator
import app.amaltracker.domain.ScoreCalculator
import app.amaltracker.domain.RecurrenceEngine
import app.amaltracker.domain.SalahProfile
import app.amaltracker.domain.SalahTier
import app.amaltracker.domain.TrackingType
import app.amaltracker.domain.groupAmals
import app.amaltracker.ui.today.shortLabel
import dagger.Lazy
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import javax.inject.Singleton

data class MemberView(
    val userId: String,
    val name: String,
    val role: String,
    /** "details" or "score_only". */
    val privacy: String,
    val isMe: Boolean,
    val joinedAt: Long,
) {
    val scoreOnly get() = privacy == "score_only"
}

data class GroupView(
    val group: GroupEntity,
    /** Current members, owner first. */
    val members: List<MemberView>,
    /** The amals in the set now. */
    val set: List<GroupAmalEntity>,
    val myRole: String,
) {
    val id get() = group.id
    val isOwner get() = myRole == "owner"
    val isAdmin get() = myRole == "owner" || myRole == "admin"
    val weekStart: DayOfWeek get() = runCatching { DayOfWeek.valueOf(group.weekStart) }.getOrDefault(DayOfWeek.SATURDAY)
    val tiers: Map<String, Int> get() = runCatching { AmalJson.decodeFromString<Map<String, Int>>(group.tierOverrides) }.getOrDefault(emptyMap())
}

enum class BoardPeriod(val label: String) { WEEK("Week"), MONTH("Month"), ALL("All time") }

/**
 * One member as the group sees them: scored only on the group's own set, from
 * the logs the server lets co-members read, with excuses as dates only.
 */
class MemberStats(
    val member: MemberView,
    /** First day the group scores them on. */
    val from: LocalDate,
    val today: LocalDate,
    val days: Map<LocalDate, DayScoreEntity>,
    val calc: ScoreCalculator,
    val amals: List<app.amaltracker.domain.TrackedAmal>,
    val scale: SalahProfile,
    val streak: Int,
    val bestStreak: Int,
)

data class BoardRow(val member: MemberView, val result: BoardResult)

data class FeedItem(val amalName: String, val result: String, val late: Boolean)

data class FeedCard(val member: MemberView, val at: LocalDateTime, val items: List<FeedItem>)

/**
 * Groups: what the phone knows of them, the leaderboard and feed computed
 * from members' logs, and the changes, which go straight to the server and
 * come back by a pull. Creating, joining and managing groups need a connection.
 */
@Singleton
class GroupRepository @Inject constructor(
    private val dao: AmalDao,
    private val groupDao: GroupDao,
    private val repo: AmalRepository,
    private val syncer: Syncer,
    private val client: Lazy<SupabaseClient>,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val groups: StateFlow<List<GroupView>> = combine(
        groupDao.observeGroups(), groupDao.observeMembers(), groupDao.observeSets(), groupDao.observeCoProfiles(), dao.observeProfile(),
    ) { groups, members, sets, profiles, me ->
        val uid = me?.id ?: return@combine emptyList()
        val names = profiles.associateBy { it.id }
        groups.mapNotNull { g ->
            val current = members.filter { it.groupId == g.id && it.leftAt == null }
            val mine = current.firstOrNull { it.userId == uid } ?: return@mapNotNull null
            GroupView(
                group = g,
                members = current.map { m ->
                    val p: CoProfileEntity? = names[m.userId]
                    MemberView(
                        m.userId, if (m.userId == uid) me.displayName else p?.displayName ?: tr("Member"), m.role,
                        if (m.userId == uid) me.privacy else p?.privacy ?: "details", m.userId == uid, m.joinedAt,
                    )
                }.sortedWith(compareBy({ ROLES.indexOf(it.role) }, { it.joinedAt })),
                set = sets.filter { it.groupId == g.id && it.removedAt == null },
                myRole = mine.role,
            )
        }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** Bumps whenever any log or excuse could have changed, so screens recompute. */
    val dataVersion = combine(groupDao.observeLogsVersion(), groupDao.observeCoExcuses(), repo.state, groups) { a, b, c, d -> listOf(a, b, c, d) }

    // ---------------------------------------------------------------- board

    suspend fun board(gid: String, period: BoardPeriod): List<BoardRow> = withContext(Dispatchers.Default) {
        val s = repo.load() ?: return@withContext emptyList()
        val g = groups.value.firstOrNull { it.id == gid } ?: return@withContext emptyList()
        val today = s.today()
        val range = when (period) {
            BoardPeriod.WEEK -> RecurrenceEngine(weekStart = g.weekStart).weekOf(today)
            BoardPeriod.MONTH -> today.withDayOfMonth(1)..today.with(TemporalAdjusters.lastDayOfMonth())
            BoardPeriod.ALL -> date(g.group.createdAt, s.zone)..today
        }
        val amals = groupSet(gid, s)
        scoredMembers(g, s, amals).map { (m, member) ->
            BoardRow(m, GroupBoard.result(amals, member, g.weekStart, g.tiers, range, today))
        }.sortedWith(compareByDescending<BoardRow> { it.result.score ?: -1.0 }.thenByDescending { it.result.streak })
    }

    /** Each member's score for each of the last [weeks] weeks, for the Stats tab. */
    suspend fun weeklyScores(gid: String, weeks: Int): List<Pair<MemberView, List<Pair<LocalDate, Double?>>>> = withContext(Dispatchers.Default) {
        val s = repo.load() ?: return@withContext emptyList()
        val g = groups.value.firstOrNull { it.id == gid } ?: return@withContext emptyList()
        val amals = groupSet(gid, s)
        scoredMembers(g, s, amals).map { (m, member) -> m to GroupBoard.weekly(amals, member, g.weekStart, g.tiers, weeks, s.today()) }
    }

    suspend fun memberStats(gid: String, uid: String): MemberStats? = withContext(Dispatchers.Default) {
        val s = repo.load() ?: return@withContext null
        val g = groups.value.firstOrNull { it.id == gid } ?: return@withContext null
        val amals = groupSet(gid, s)
        val (m, member) = scoredMembers(g, s, amals).firstOrNull { it.first.userId == uid } ?: return@withContext null
        val today = s.today()
        val calc = ScoreCalculator(amals, member.logs, member.excuses, RecurrenceEngine(member.hijriOffset, g.weekStart), member.scale, g.tiers)
        val days = if (member.from <= today) Recalculator.run(calc, member.from, today, NafsState()) else emptyList()
        MemberStats(
            member = m, from = member.from, today = today,
            days = days.associate { it.date to DayScoreEntity(it.date.toString(), it.score, it.excused, it.state.health, it.state.xp, it.state.overallStreak, it.state.goodRun) },
            calc = calc, amals = amals, scale = member.scale,
            streak = GroupBoard.result(amals, member, g.weekStart, g.tiers, today..today, today).streak,
            bestStreak = days.maxOfOrNull { it.state.overallStreak } ?: 0,
        )
    }

    /** Members with the logs and excuses the group scores them on. */
    private suspend fun scoredMembers(g: GroupView, s: Snapshot, amals: List<app.amaltracker.domain.TrackedAmal>): List<Pair<MemberView, Member>> {
        val ids = g.members.map { it.userId }
        val logs = groupDao.boardLogs(ids, amals.map { it.id }).groupBy { it.userId }
        val profiles = groupDao.observeCoProfiles().first().associateBy { it.id }
        val coExcuses = groupDao.observeCoExcuses().first().groupBy { it.userId }
        return g.members.map { m ->
            val p = profiles[m.userId]
            val excuses = if (m.isMe) s.excuses else coExcuses[m.userId].orEmpty().map {
                Excuse(it.rowId.toString(), LocalDate.parse(it.startDate), LocalDate.parse(it.endDate), ExcuseReason.OTHER,
                    runCatching { AmalJson.decodeFromString(ExcuseScope.serializer(), it.scope) }.getOrDefault(ExcuseScope()))
            }
            val start = if (m.isMe) s.startDate else p?.startDate?.let(LocalDate::parse) ?: LocalDate.MIN
            m to Member(
                userId = m.userId,
                scale = runCatching { SalahProfile.valueOf(if (m.isMe) s.profile.salahProfile else p!!.salahProfile) }.getOrDefault(SalahProfile.HOME),
                hijriOffset = if (m.isMe) s.profile.hijriOffset else p?.hijriOffset ?: 0,
                from = maxOf(start, date(m.joinedAt, s.zone)),
                logs = logs[m.userId].orEmpty().mapNotNull { it.toBoardEntry() },
                excuses = excuses,
            )
        }
    }

    /** The group's amals as it scores them, with the set's history. */
    private suspend fun groupSet(gid: String, s: Snapshot): List<app.amaltracker.domain.TrackedAmal> {
        val templates = dao.observeTemplates().first().associateBy { it.id }
        val versions = dao.observeVersions().first().groupBy { it.templateId }
        val entries = groupDao.observeSets().first().filter { it.groupId == gid }
        val tracked = entries.mapNotNull { e -> templates[e.templateId]?.let { trackedAmal(it, versions[it.id].orEmpty()) } }.associateBy { it.id }
        return groupAmals(tracked, entries.map {
            GroupAmal(it.templateId, date(it.addedAt, s.zone), it.removedAt?.let { r -> date(r, s.zone) }, it.required, it.weightOverride)
        })
    }

    // ---------------------------------------------------------------- feed

    /** The last week of ticks, one card per member per hour. Score-only members and late backfills don't show. */
    suspend fun feed(gid: String): List<FeedCard> = withContext(Dispatchers.Default) {
        val s = repo.load() ?: return@withContext emptyList()
        val g = groups.value.firstOrNull { it.id == gid } ?: return@withContext emptyList()
        val members = g.members.filter { !it.scoreOnly }.associateBy { it.userId }
        val templates = dao.observeTemplates().first().associateBy { it.id }
        val setIds = g.set.map { it.templateId }
        val since = System.currentTimeMillis() - 7 * 86_400_000L
        val scales = groupDao.observeCoProfiles().first().associate { it.id to it.salahProfile } + (s.profile.id to s.profile.salahProfile)
        groupDao.boardLogs(members.keys.toList(), setIds)
            .filter { !it.deleted && it.loggedAt >= since && !afterWindow(it, s.zone) }
            .groupBy { it.userId to Instant.ofEpochMilli(it.loggedAt).atZone(s.zone).toLocalDateTime().truncatedTo(ChronoUnit.HOURS) }
            .map { (k, rows) ->
                FeedCard(members.getValue(k.first), k.second, rows.sortedBy { it.loggedAt }.mapNotNull { l ->
                    val t = templates[l.templateId] ?: return@mapNotNull null
                    FeedItem(if (t.ownerType == "system") tr(t.name) else t.name, resultText(l, t, scales[l.userId]), l.late)
                })
            }
            .filter { it.items.isNotEmpty() }
            .sortedByDescending { it.at }
            .take(60)
    }

    /** Saved more than the edit window after its period: personal history only. */
    private fun afterWindow(l: LogEntity, zone: ZoneId): Boolean {
        val k = l.periodKey
        val end = when {
            k.startsWith("W") -> runCatching { LocalDate.parse(k.drop(1)).plusDays(6) }.getOrNull()
            k.length == 10 -> runCatching { LocalDate.parse(k) }.getOrNull()
            else -> null // monthly quotas: always shown
        } ?: return false
        return EditWindow.closed(end, date(l.loggedAt, zone))
    }

    private fun resultText(l: LogEntity, t: TemplateEntity, scale: String?): String {
        val tier = l.tier?.let { runCatching { SalahTier.valueOf(it) }.getOrNull() }
        return when {
            tier != null -> tier.shortLabel(runCatching { SalahProfile.valueOf(l.scale ?: scale ?: "HOME") }.getOrDefault(SalahProfile.HOME))
            t.trackingType == TrackingType.COUNT.name -> "${l.value}${t.unit?.let { " " + tr(it) } ?: ""}"
            t.trackingType == TrackingType.DURATION.name -> tr("{0} min", l.value)
            l.periodKey.length != 10 -> "${l.value}×"
            else -> tr("Done")
        }
    }

    // ---------------------------------------------------------------- live

    /** While a group screen is open: pull whenever a log the user can read changes. */
    @OptIn(FlowPreview::class)
    suspend fun watchLogs() {
        val c = client.get()
        val ch = c.channel("logs-${Ids.random()}")
        val changes = ch.postgresChangeFlow<PostgresAction>(schema = "public") { table = "logs" }
        ch.subscribe()
        try {
            changes.debounce(1_500).collect { runCatching { syncer.syncNow() } }
        } finally {
            withContext(NonCancellable) { runCatching { c.realtime.removeChannel(ch) } }
        }
    }

    // ---------------------------------------------------------------- changes

    private suspend fun rpc(fn: String, args: JsonObject = JsonObject(emptyMap())) = client.get().postgrest.rpc(fn, args)

    /** Pull so the change shows; the change itself is already on the server. */
    private suspend fun refresh() {
        runCatching { syncer.syncNow() }
    }

    suspend fun create(name: String): String {
        val id = rpc("create_group", buildJsonObject { put("group_name", name.trim()) }).decodeAs<String>()
        refresh()
        return id
    }

    /** Takes a code or a whole invite link. */
    suspend fun join(codeOrLink: String): String {
        val code = parseCode(codeOrLink) ?: error(tr("That doesn't look like an invite code"))
        val id = rpc("join_group", buildJsonObject { put("code", code) }).decodeAs<String>()
        refresh()
        return id
    }

    suspend fun leave(gid: String) = call("leave_group", "gid" to gid)
    suspend fun delete(gid: String) = call("delete_group", "gid" to gid)
    suspend fun regenerateCode(gid: String) = call("regenerate_invite_code", "gid" to gid)
    suspend fun removeMember(gid: String, uid: String) = call("remove_member", "gid" to gid, "member" to uid)
    suspend fun setRole(gid: String, uid: String, role: String) = call("set_member_role", "gid" to gid, "member" to uid, "new_role" to role)
    suspend fun transfer(gid: String, uid: String) = call("transfer_group", "gid" to gid, "new_owner" to uid)

    suspend fun update(gid: String, name: String, weekStart: DayOfWeek, tiers: Map<String, Int>) = call(
        "update_group", "gid" to gid, "group_name" to name.trim(), "week_start" to weekStart.name,
        "tiers" to AmalJson.encodeToString(tiers),
    )

    private suspend fun call(fn: String, vararg args: Pair<String, String>) {
        rpc(fn, buildJsonObject { args.forEach { (k, v) -> put(k, v) } })
        refresh()
    }

    // ---------------------------------------------------------------- the amal set

    private fun now() = System.currentTimeMillis()

    private suspend fun upsert(table: String, row: JsonObject) {
        client.get().from(table).upsert(row)
    }

    private fun setRow(e: GroupAmalEntity) = SupabaseModule.json.encodeToJsonElement(GroupAmalEntity.serializer(), e).jsonObject

    /** Add built-ins or the user's own amals, all in one request. */
    suspend fun addToSet(gid: String, templateIds: Collection<String>) {
        if (templateIds.isEmpty()) return
        val t = now()
        val rows = templateIds.distinct().map { setRow(GroupAmalEntity(gid, it, addedAt = t, updatedAt = t)) }
        client.get().from("group_amals").upsert(rows)
        refresh()
    }

    /** null weight keeps the amal's own; null required keeps its own flag. */
    suspend fun updateSetEntry(gid: String, templateId: String, weight: Int?, required: Boolean?) {
        val e = groupDao.observeSets().first().first { it.groupId == gid && it.templateId == templateId }
        upsert("group_amals", setRow(e.copy(weightOverride = weight, required = required)))
        refresh()
    }

    /** Archive: off the set from now on; past weeks keep scoring it, and members' logs stay. */
    suspend fun removeFromSet(gid: String, templateId: String) {
        val e = groupDao.observeSets().first().first { it.groupId == gid && it.templateId == templateId }
        upsert("group_amals", setRow(e.copy(removedAt = now())))
        refresh()
    }

    suspend fun createGroupAmal(gid: String, d: AmalRepository.AmalDraft) {
        val s = repo.load() ?: return
        val t = now()
        val id = Ids.random()
        val tpl = TemplateEntity(
            id = id, ownerType = "group", ownerGroupId = gid, name = d.name.trim(), icon = d.icon,
            categoryKey = d.category.key, trackingType = d.trackingType.name, unit = d.unit, createdAt = t, updatedAt = t,
        )
        upsert("amal_templates", SupabaseModule.json.encodeToJsonElement(TemplateEntity.serializer(), tpl).jsonObject)
        val v = repo.versionRow(id, AmalVersion(s.today(), d.target, d.weight, d.required, d.recurrence), t)
        upsert("amal_versions", SupabaseModule.json.encodeToJsonElement(app.amaltracker.data.local.VersionEntity.serializer(), v).jsonObject)
        upsert("group_amals", setRow(GroupAmalEntity(gid, id, addedAt = t, updatedAt = t)))
        refresh()
    }

    /** Name, icon and category change across history; the rules from today, as for personal amals. */
    suspend fun updateGroupAmal(id: String, d: AmalRepository.AmalDraft) {
        val s = repo.load() ?: return
        val a = s.amal(id) ?: return
        val t = now()
        val tpl = a.template.copy(name = d.name.trim(), icon = d.icon, categoryKey = d.category.key, unit = d.unit, updatedAt = t)
        upsert("amal_templates", SupabaseModule.json.encodeToJsonElement(TemplateEntity.serializer(), tpl).jsonObject)
        val latest = a.latest
        if (latest.target != d.target || latest.weight != d.weight || latest.required != d.required || latest.recurrence != d.recurrence) {
            val v = repo.versionRow(id, AmalVersion(maxOf(s.today(), latest.effectiveFrom), d.target, d.weight, d.required, d.recurrence), t)
            upsert("amal_versions", SupabaseModule.json.encodeToJsonElement(app.amaltracker.data.local.VersionEntity.serializer(), v).jsonObject)
        }
        refresh()
    }

    companion object {
        private val ROLES = listOf("owner", "admin", "member")
        const val LINK = "https://aaban-saad.github.io/amal-tracker/join/?c="

        private fun date(ms: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

        /** The 8-character code from a code, an invite link or an amaltracker://join/ link. */
        fun parseCode(text: String): String? =
            Regex("[A-Za-z0-9]{8}").findAll(text.substringAfter("c=").substringAfter("join/")).lastOrNull()?.value?.uppercase()
    }
}
