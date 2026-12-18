package app.amaltracker.data.repo

import androidx.room.withTransaction
import app.amaltracker.data.local.AmalDao
import app.amaltracker.data.local.AmalDatabase
import app.amaltracker.data.local.CategoryEntity
import app.amaltracker.data.local.DayScoreEntity
import app.amaltracker.data.local.ExcuseEntity
import app.amaltracker.data.local.GroupDao
import app.amaltracker.data.local.LogEntity
import app.amaltracker.data.local.ProfileEntity
import app.amaltracker.data.local.TemplateEntity
import app.amaltracker.data.local.UserAmalEntity
import app.amaltracker.data.local.UserAmalHistoryEntity
import app.amaltracker.data.local.VersionEntity
import app.amaltracker.domain.AmalVersion
import app.amaltracker.domain.AsrMethod
import app.amaltracker.domain.BuiltIns
import app.amaltracker.domain.Category
import app.amaltracker.domain.EditWindow
import app.amaltracker.domain.ExcuseReason
import app.amaltracker.domain.ExcuseScope
import app.amaltracker.domain.Ids
import app.amaltracker.domain.NafsState
import app.amaltracker.domain.PrayerMethod
import app.amaltracker.domain.Recalculator
import app.amaltracker.domain.Recurrence
import app.amaltracker.domain.SalahProfile
import app.amaltracker.domain.SalahTier
import app.amaltracker.domain.ScaleReason
import app.amaltracker.domain.TrackingType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

sealed interface AppState {
    data object Loading : AppState
    data object NeedsSetup : AppState
    data class Ready(val snapshot: Snapshot) : AppState
}

/**
 * The single place that reads and writes local data. Every change goes to
 * Room, then scores are recalculated from the changed day forward.
 * SQLite triggers queue each change for sync in the same transaction.
 */
@Singleton
class AmalRepository @Inject constructor(
    private val db: AmalDatabase,
    private val dao: AmalDao,
    private val groupDao: GroupDao,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val recalcLock = Mutex()

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<AppState> = dao.observeProfile()
        .flatMapLatest { p -> if (p == null) flowOf(AppState.NeedsSetup) else snapshotFlow(p).map { AppState.Ready(it) } }
        .stateIn(scope, SharingStarted.Eagerly, AppState.Loading)

    val dayScores: StateFlow<Map<LocalDate, DayScoreEntity>> = dao.observeDayScores()
        .map { rows -> rows.associateBy { LocalDate.parse(it.date) } }
        .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    private fun snapshotFlow(p: ProfileEntity): Flow<Snapshot> = combine(
        dao.observeTemplates(),
        dao.observeVersions(),
        dao.observeUserAmals(p.id),
        dao.observeHistory(p.id),
        combine(dao.observeLogs(p.id), dao.observeExcuses(p.id)) { l, e -> l to e },
    ) { templates, versions, users, history, (logs, excuses) ->
        build(p, templates, versions, users, history, logs, excuses)
    }

    private fun build(
        p: ProfileEntity,
        templates: List<TemplateEntity>,
        versions: List<VersionEntity>,
        users: List<UserAmalEntity>,
        history: List<UserAmalHistoryEntity>,
        logs: List<LogEntity>,
        excuses: List<ExcuseEntity>,
    ): Snapshot {
        val vBy = versions.groupBy { it.templateId }
        val uBy = users.associateBy { it.templateId }
        val hBy = history.groupBy { it.templateId }
        val live = templates.filter { it.deletedAt == null }.map { it.id }.toSet()
        // Built-ins, own amals, and group or co-member amals a group put on the list.
        val amals = templates
            .filter { it.ownerType == "system" || it.ownerUserId == p.id || it.id in uBy }
            .mapNotNull {
                val mine = it.ownerType == "user" && it.ownerUserId == p.id
                buildAmalInfo(it, vBy[it.id].orEmpty(), uBy[it.id], hBy[it.id].orEmpty(), mine)
            }
        return Snapshot(p, amals, logs.filter { it.templateId in live }, excuses)
    }

    /** A fresh snapshot straight from the database (flows emit the current rows first). */
    suspend fun load(): Snapshot? {
        val p = dao.profile() ?: return null
        return build(
            p, dao.observeTemplates().first(), dao.observeVersions().first(), dao.observeUserAmals(p.id).first(),
            dao.observeHistory(p.id).first(), dao.observeLogs(p.id).first(), dao.observeExcuses(p.id).first(),
        )
    }

    init {
        scope.launch {
            seed()
            // Catch up on days that passed while the app was closed.
            val s = load() ?: return@launch
            val last = dao.lastScoredDate()?.let { LocalDate.parse(it) } ?: s.startDate
            recalc(minOf(last, s.today()))
        }
    }

    private fun now() = System.currentTimeMillis()

    // ---------------------------------------------------------------- seed

    /** Categories and built-in amals; safe to run again. */
    suspend fun seed() {
        val t = now()
        dao.insertCategories(CATEGORY_SEED)
        dao.upsertTemplates(BuiltIns.ALL.map {
            TemplateEntity(
                id = it.id, ownerType = "system", builtinKey = it.key, name = it.name, icon = it.icon,
                categoryKey = it.category.key, trackingType = it.trackingType.name, unit = it.unit,
                prayer = it.prayer?.name, createdAt = t, updatedAt = t,
            )
        })
        dao.insertVersionsIfMissing(BuiltIns.ALL.map { versionRow(it.id, BuiltIns.version(it), t) })
    }

    fun versionRow(id: String, v: AmalVersion, t: Long) = VersionEntity(
        templateId = id,
        effectiveFrom = v.effectiveFrom.toString(),
        target = v.target,
        weight = v.weight,
        required = v.required,
        recurrence = AmalJson.encodeToString(Recurrence.serializer(), v.recurrence),
        tiers = AmalJson.encodeToString(v.tiers),
        updatedAt = t,
    )

    // ---------------------------------------------------------------- profile

    suspend fun createGuestProfile(
        name: String,
        scale: SalahProfile,
        latitude: Double?,
        longitude: Double?,
        locationName: String?,
        method: PrayerMethod,
        asr: AsrMethod,
        /** The signed-in account, or null for a guest on this phone only. */
        accountId: String? = null,
    ) {
        seed()
        val t = now()
        val zone = ZoneId.systemDefault()
        val id = accountId ?: Ids.random()
        var p = ProfileEntity(
            id = id, displayName = name.trim().ifBlank { "Friend" }, salahProfile = scale.name, timezone = zone.id,
            prayerMethod = method.name, asrMethod = asr.name, latitude = latitude, longitude = longitude,
            locationName = locationName, startDate = LocalDate.now(zone).toString(), isGuest = accountId == null,
            createdAt = t, updatedAt = t,
        )
        // Start on the current amal day (before Fajr that is still yesterday).
        val start = Snapshot(p, emptyList(), emptyList(), emptyList()).today()
        p = p.copy(startDate = start.toString())
        db.withTransaction {
            dao.upsertProfile(p)
            dao.insertUserAmalsIfMissing(BuiltIns.ALL.mapIndexed { i, b ->
                UserAmalEntity(id, b.id, "active", sortOrder = i, updatedAt = t)
            })
            dao.insertHistoryIfMissing(BuiltIns.ALL.map {
                UserAmalHistoryEntity(id, it.id, start.toString(), active = true, updatedAt = t)
            })
        }
        recalc(start)
    }

    suspend fun updateProfile(change: (ProfileEntity) -> ProfileEntity) {
        val p = dao.profile() ?: return
        val updated = change(p).copy(updatedAt = now())
        dao.upsertProfile(updated)
        // Salah scale, Hijri offset or prayer times can change any score.
        if (updated.salahProfile != p.salahProfile || updated.hijriOffset != p.hijriOffset ||
            updated.latitude != p.latitude || updated.prayerMethod != p.prayerMethod || updated.asrMethod != p.asrMethod
        ) {
            recalc(LocalDate.parse(p.startDate))
        }
    }

    // ---------------------------------------------------------------- logs

    private fun isLate(s: Snapshot, amal: AmalInfo, date: LocalDate): Boolean {
        val rules = amal.tracked.rulesOn(date) ?: return false
        val end = s.engine.periodRange(rules.recurrence, date).endInclusive
        return s.today() > end
    }

    private suspend fun writeLog(
        s: Snapshot,
        amal: AmalInfo,
        date: LocalDate,
        build: (LogEntity) -> LogEntity,
    ) {
        val rules = amal.tracked.rulesOn(date) ?: return
        val key = s.engine.periodKey(rules.recurrence, date)
        val id = Ids.log(s.profile.id, amal.id, key)
        val t = now()
        val existing = dao.log(id)
        val base = existing ?: LogEntity(id = id, userId = s.profile.id, templateId = amal.id, periodKey = key, loggedAt = t, updatedAt = t)
        val next = freeze(s, rules.recurrence, date, existing, build(base.copy(deleted = false)))
        val late = (existing?.late == true && !existing.deleted) || isLate(s, amal, date)
        dao.upsertLog(next.copy(late = late, updatedAt = t, loggedAt = if (existing == null || existing.deleted) t else existing.loggedAt))
        recalc(date)
    }

    /** Set a check, count or duration value (or a quota's count). 0 removes the log. */
    suspend fun setValue(amalId: String, date: LocalDate, value: Int) {
        val s = load() ?: return
        val amal = s.amal(amalId) ?: return
        if (value <= 0) return clear(amalId, date)
        writeLog(s, amal, date) { it.copy(value = value) }
    }

    suspend fun setSalah(
        amalId: String,
        date: LocalDate,
        tier: SalahTier,
        prayedAt: LocalDateTime?,
        withSunnah: Boolean,
        scale: SalahProfile,
        scaleReason: ScaleReason?,
    ) {
        val s = load() ?: return
        val amal = s.amal(amalId) ?: return
        writeLog(s, amal, date) {
            it.copy(
                value = if (tier == SalahTier.MISSED) 0 else 1,
                tier = tier.name,
                prayedAt = prayedAt?.toString(),
                withSunnah = withSunnah,
                // Store the scale only when it differs from the default, with its reason.
                scale = if (scale != s.scale) scale.name else null,
                scaleReason = if (scale != s.scale) scaleReason?.name else null,
            )
        }
    }

    /** No log means not done: removing is a soft delete, so other phones learn of it in M2. */
    suspend fun clear(amalId: String, date: LocalDate) {
        val s = load() ?: return
        val amal = s.amal(amalId) ?: return
        val rules = amal.tracked.rulesOn(date) ?: return
        val id = Ids.log(s.profile.id, amalId, s.engine.periodKey(rules.recurrence, date))
        val existing = dao.log(id) ?: return
        dao.upsertLog(freeze(s, rules.recurrence, date, existing, existing.copy(deleted = true, value = 0, tier = null, updatedAt = now())))
        recalc(date)
    }

    /**
     * The first change to a log after its edit window closed keeps the old
     * value for group boards. A log first saved after the window shows on
     * boards as not done.
     */
    private fun freeze(s: Snapshot, rec: Recurrence, date: LocalDate, existing: LogEntity?, next: LogEntity): LogEntity {
        val end = s.engine.periodRange(rec, date).endInclusive
        if (!EditWindow.closed(end, s.today()) || existing?.boardValue != null) return next
        val old = existing?.takeIf { !it.deleted }
        return next.copy(boardValue = old?.value ?: 0, boardTier = old?.tier)
    }

    // ---------------------------------------------------------------- amals

    data class AmalDraft(
        val name: String,
        val icon: String,
        val category: Category,
        val trackingType: TrackingType,
        val unit: String?,
        val target: Int,
        val weight: Int,
        val required: Boolean,
        val recurrence: Recurrence,
        val replacement: Boolean,
        /** Encoded [app.amaltracker.domain.Reminder], or null for none. */
        val reminder: String? = null,
    )

    /** Create a personal amal. It is due from today. */
    suspend fun createAmal(d: AmalDraft): String {
        val s = load() ?: return ""
        val t = now()
        val today = s.today()
        val id = Ids.random()
        db.withTransaction {
            dao.upsertTemplate(
                TemplateEntity(
                    id = id, ownerType = "user", ownerUserId = s.profile.id, name = d.name.trim(), icon = d.icon,
                    categoryKey = d.category.key, trackingType = d.trackingType.name, unit = d.unit, createdAt = t, updatedAt = t,
                )
            )
            dao.upsertVersion(versionRow(id, AmalVersion(today, d.target, d.weight, d.required, d.recurrence), t))
            dao.upsertUserAmal(UserAmalEntity(s.profile.id, id, "active", replacement = d.replacement, reminder = d.reminder, sortOrder = 1000, updatedAt = t))
            dao.upsertHistory(UserAmalHistoryEntity(s.profile.id, id, today.toString(), active = true, updatedAt = t))
        }
        recalc(today)
        return id
    }

    /**
     * Edit a personal amal. Name, icon, category and unit change across all
     * history; target, weight, recurrence and required change from today.
     * The tracking type can't change.
     */
    suspend fun updateAmal(id: String, d: AmalDraft) {
        val s = load() ?: return
        val a = s.amal(id) ?: return
        if (!a.mine) return
        val t = now()
        val today = s.today()
        val latest = a.latest
        val rulesChanged = latest.target != d.target || latest.weight != d.weight ||
            latest.required != d.required || latest.recurrence != d.recurrence
        db.withTransaction {
            dao.upsertTemplate(
                a.template.copy(name = d.name.trim(), icon = d.icon, categoryKey = d.category.key, unit = d.unit, updatedAt = t)
            )
            if (rulesChanged) {
                dao.upsertVersion(versionRow(id, AmalVersion(maxOf(today, latest.effectiveFrom), d.target, d.weight, d.required, d.recurrence), t))
            }
            a.user?.let { dao.upsertUserAmal(it.copy(replacement = d.replacement, reminder = d.reminder, updatedAt = t)) }
        }
        recalc(if (rulesChanged) today else s.startDate)
    }

    private suspend fun setState(id: String, state: AmalState, requiredOverride: Boolean? = null, keepOverride: Boolean = true) {
        val s = load() ?: return
        val a = s.amal(id) ?: return
        val t = now()
        val today = s.today()
        val user = a.user ?: UserAmalEntity(s.profile.id, id, "active", updatedAt = t)
        val override = if (keepOverride) user.requiredOverride else requiredOverride
        // Hiding, archiving or restoring makes it the person's own choice from now on,
        // even if a group added it. Making it optional or required doesn't: the group
        // still takes it off again when it leaves the group's set.
        val via = if (state == a.state) user.viaGroup else null
        db.withTransaction {
            dao.upsertUserAmal(user.copy(state = state.name.lowercase(), requiredOverride = override, viaGroup = via, updatedAt = t))
            dao.upsertHistory(UserAmalHistoryEntity(s.profile.id, id, today.toString(), state == AmalState.ACTIVE, override, t))
            if (a.mine) {
                dao.upsertTemplate(a.template.copy(archivedAt = if (state == AmalState.ARCHIVED) t else null, updatedAt = t))
            }
        }
        recalc(today)
    }

    suspend fun archive(id: String) = setState(id, AmalState.ARCHIVED)
    suspend fun hide(id: String) = setState(id, AmalState.HIDDEN)
    suspend fun restore(id: String) = setState(id, AmalState.ACTIVE)
    suspend fun setRequired(id: String, required: Boolean) {
        val a = load()?.amal(id) ?: return
        if (!required && id in requiredByGroups()) return // a group requires it
        val override = if (required == a.latest.required) null else required
        setState(id, a.state, override, keepOverride = false)
    }

    /** Reminder text is cosmetic: it changes no score, so no recalc. */
    suspend fun setReminder(id: String, reminder: String?) {
        val s = load() ?: return
        val u = s.amal(id)?.user ?: return
        dao.upsertUserAmal(u.copy(reminder = reminder, updatedAt = now()))
    }

    suspend fun logCount(id: String): Int {
        val p = dao.profile() ?: return 0
        return dao.logCount(p.id, id)
    }

    /** Remove a personal amal and its logs; past scores are recalculated without it. */
    suspend fun deletePermanently(id: String) {
        val s = load() ?: return
        val a = s.amal(id) ?: return
        if (!a.mine) return
        val t = now()
        db.withTransaction {
            dao.upsertTemplate(a.template.copy(deletedAt = t, updatedAt = t))
            dao.softDeleteLogs(s.profile.id, id, t)
        }
        recalc(s.startDate)
    }

    /** Copy a built-in into a personal amal the person can change, and hide the original. */
    suspend fun duplicate(id: String): String? {
        val a = load()?.amal(id) ?: return null
        val v = a.latest
        val newId = createAmal(
            AmalDraft(
                name = a.name, icon = a.icon, category = a.category,
                trackingType = if (a.trackingType == TrackingType.TIERED) TrackingType.CHECK else a.trackingType,
                unit = a.template.unit, target = v.target, weight = v.weight, required = a.required,
                recurrence = v.recurrence, replacement = false, reminder = a.user?.reminder,
            )
        )
        if (a.isBuiltIn) hide(id)
        return newId
    }

    /** Amals a group the user is in requires, with the group's name. The member can't make these optional. */
    suspend fun requiredByGroups(): Map<String, String> {
        val uid = dao.profile()?.id ?: return emptyMap()
        val gids = groupDao.myGroupIds(uid)
        if (gids.isEmpty()) return emptyMap()
        val names = groupDao.groups(gids).associate { it.id to it.name }
        val own = latestRequired()
        return GroupLocks.requiredByGroups(groupDao.currentSets(gids), names::get, own::get)
    }

    /** Each amal's own required flag, from its newest rules. */
    private suspend fun latestRequired(): Map<String, Boolean> =
        dao.observeVersions().first().groupBy { it.templateId }.mapValues { (_, v) -> v.maxBy { it.effectiveFrom }.required }

    /**
     * Puts every amal of the user's groups on their list, keeps the ones a
     * group requires required, and takes off the ones a group added once the
     * user left it or the group archived them. Amals the user can only have
     * through a group (a group's own, a co-member's) always come off then.
     * Runs after each sync. Logs always stay.
     */
    suspend fun reconcileGroups() {
        val s = load() ?: return
        val uid = s.profile.id
        val gids = groupDao.myGroupIds(uid)
        val sets = groupDao.currentSets(gids)
        val set = sets.associate { it.templateId to it.groupId }
        val own = latestRequired()
        val names = groupDao.groups(gids).associate { it.id to it.name }
        val locked = GroupLocks.requiredByGroups(sets, names::get, own::get)
        val known = s.amals.map { it.id }.toSet() + own.keys
        val users = dao.observeUserAmals(uid).first().associateBy { it.templateId }
        val today = s.today().toString()
        val t = now()
        var changed = false
        db.withTransaction {
            for ((tid, gid) in set) {
                if (tid !in known) continue // its template hasn't arrived yet
                val u = users[tid]
                val override = GroupLocks.lockedOverride(u?.requiredOverride, own[tid] ?: true, tid in locked)
                if (u?.state == "active" && override == u.requiredOverride) continue
                val via = if (u?.state == "active") u.viaGroup else gid
                dao.upsertUserAmal(
                    (u ?: UserAmalEntity(uid, tid, "active", sortOrder = 500, updatedAt = t))
                        .copy(state = "active", requiredOverride = override, viaGroup = via, updatedAt = t)
                )
                dao.upsertHistory(UserAmalHistoryEntity(uid, tid, today, active = true, requiredOverride = override, updatedAt = t))
                changed = true
            }
            for (u in users.values) {
                if (u.state != "active" || u.templateId in set) continue
                val a = s.amal(u.templateId)
                val onlyThroughGroups = a != null && !a.isBuiltIn && !a.mine
                if (!GroupLocks.leavesList(u.viaGroup, onlyThroughGroups)) continue
                val builtIn = a?.isBuiltIn == true
                dao.upsertUserAmal(u.copy(state = if (builtIn) "hidden" else "archived", viaGroup = null, updatedAt = t))
                dao.upsertHistory(UserAmalHistoryEntity(uid, u.templateId, today, active = false, requiredOverride = u.requiredOverride, updatedAt = t))
                changed = true
            }
        }
        if (changed) recalc(s.today())
    }

    // ---------------------------------------------------------------- excuses

    suspend fun saveExcuse(id: String?, start: LocalDate, end: LocalDate, reason: ExcuseReason, scope: ExcuseScope) {
        val p = dao.profile() ?: return
        val old = id?.let { dao.excuse(it) }
        dao.upsertExcuse(
            ExcuseEntity(
                id = id ?: Ids.random(), userId = p.id, startDate = minOf(start, end).toString(), endDate = maxOf(start, end).toString(),
                reason = reason.name, scope = AmalJson.encodeToString(ExcuseScope.serializer(), scope), updatedAt = now(),
            )
        )
        val from = listOfNotNull(start, end, old?.startDate?.let { LocalDate.parse(it) }).min()
        recalc(from)
    }

    suspend fun deleteExcuse(id: String) {
        val e = dao.excuse(id) ?: return
        dao.upsertExcuse(e.copy(deleted = true, updatedAt = now()))
        recalc(LocalDate.parse(e.startDate))
    }

    // ---------------------------------------------------------------- scores

    /**
     * Rebuild cached day results from [from] to today: scores, the overall
     * streak, nafs health and XP. Later days depend on earlier ones (health,
     * habit credit), so everything after [from] is redone.
     */
    suspend fun recalc(from: LocalDate) = recalcLock.withLock {
        val s = load() ?: return@withLock
        val start = maxOf(from, s.startDate)
        val today = s.today()
        val seed = dao.dayScoreBefore(start.toString())?.let {
            NafsState(it.health, it.xp, it.overallStreak, it.goodRun)
        } ?: NafsState()
        val rows = if (start <= today) Recalculator.run(s.calc, start, today, seed).map {
            DayScoreEntity(it.date.toString(), it.score, it.excused, it.state.health, it.state.xp, it.state.overallStreak, it.state.goodRun)
        } else emptyList()
        db.withTransaction {
            dao.deleteDayScoresFrom(start.toString())
            dao.upsertDayScores(rows)
        }
    }

    companion object {
        val CATEGORY_SEED = listOf(
            CategoryEntity("salah", "Salah", "🕌", 0xFFF5C26B, 0),
            CategoryEntity("tilawat", "Tilawat", "📖", 0xFF6F9BFF, 1),
            CategoryEntity("azkar", "Azkar", "📿", 0xFFFFB86B, 2),
            CategoryEntity("sawm", "Sawm", "🌙", 0xFFB59BFF, 3),
            CategoryEntity("sadaqah", "Sadaqah", "💝", 0xFFFF8FB1, 4),
            CategoryEntity("dua", "Dua", "🤲", 0xFF5ED6C8, 5),
            CategoryEntity("ilm", "Ilm", "🎓", 0xFF8FD3FF, 6),
            CategoryEntity("other", "Other", "✨", 0xFFB9C6D6, 7),
        )
    }
}
