package app.amaltracker.data.sync

import app.amaltracker.i18n.tr
import android.content.Context
import androidx.room.withTransaction
import app.amaltracker.data.local.AmalDao
import app.amaltracker.data.local.AmalDatabase
import app.amaltracker.data.local.CoExcuseEntity
import app.amaltracker.data.local.CoProfileEntity
import app.amaltracker.data.local.GroupDao
import app.amaltracker.data.local.SyncDao
import app.amaltracker.data.local.SyncStateEntity
import app.amaltracker.data.local.SyncTriggers
import app.amaltracker.data.remote.SupabaseConfig
import app.amaltracker.data.repo.AmalRepository
import app.amaltracker.di.SupabaseModule
import app.amaltracker.domain.Ids
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.LocalDate
import javax.inject.Inject
import kotlin.math.roundToInt
import javax.inject.Singleton

data class SyncStatus(
    val available: Boolean = SupabaseConfig.isConfigured,
    val userId: String? = null,
    val email: String? = null,
    val name: String? = null,
    val pending: Int = 0,
    val lastSync: Long? = null,
    val running: Boolean = false,
    val error: String? = null,
)

/**
 * Pushes the outbox to Supabase and pulls rows changed on other phones.
 * The server's last write wins; a pulled row never overwrites a local change
 * that is still waiting in the outbox.
 */
@Singleton
class Syncer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: AmalDatabase,
    private val dao: AmalDao,
    private val sync: SyncDao,
    private val groupDao: GroupDao,
    private val repo: AmalRepository,
    private val client: Lazy<SupabaseClient>,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private val _status = MutableStateFlow(SyncStatus())
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    private val tables = listOf(
        Table("profiles", ProfileSer, "id", { it.id }, sync::profiles, save = { rows ->
            sync.upsertProfiles(rows.map { it.copy(isGuest = false) })
        }),
        // Templates and logs: own rows plus what groups share, as the read policies allow.
        Table("amal_templates", TemplateSer, null, { it.id }, sync::templates, sync::upsertTemplates),
        Table("amal_versions", VersionSer, null, { "${it.templateId}|${it.effectiveFrom}" }, sync::versions, sync::upsertVersions),
        Table("user_amals", UserAmalSer, "user_id", { "${it.userId}|${it.templateId}" }, sync::userAmals, sync::upsertUserAmals),
        Table("user_amal_history", HistorySer, "user_id", { "${it.userId}|${it.templateId}|${it.effectiveFrom}" }, sync::history, sync::upsertHistory),
        Table("excuses", ExcuseSer, "user_id", { it.id }, sync::excuses, sync::upsertExcuses),
        Table("logs", LogSer, null, { it.id }, sync::logs, sync::upsertLogs, mineOf = { it.userId }),
    ).also { check(it.map { t -> t.name } == SyncTriggers.KEYS.keys.toList()) }

    /** Pulled only: group changes go to the server through its functions, then come back here. */
    private val groupTables = listOf(
        Table("groups", GroupSer, null, { it.id }, groupDao::groups, groupDao::upsertGroups),
        Table("group_members", MemberSer, null, { "${it.groupId}|${it.userId}" }, groupDao::members, groupDao::upsertMembers),
        Table("group_amals", GroupAmalSer, null, { "${it.groupId}|${it.templateId}" }, groupDao::sets, groupDao::upsertSets),
    )

    /** Called once from the Application: keeps status current and syncs after local changes. */
    @OptIn(FlowPreview::class)
    fun start() {
        sync.observeOutboxCount().onEach { n -> _status.update { it.copy(pending = n) } }
            .debounce(3_000).filter { it > 0 && _status.value.userId != null }
            .onEach { SyncWorker.now(context) }.launchIn(scope)
        sync.observeState(LAST_SYNC).onEach { v -> _status.update { it.copy(lastSync = v?.toLongOrNull()) } }.launchIn(scope)
        if (!SupabaseConfig.isConfigured) return
        client.get().auth.sessionStatus.onEach { st ->
            val user = (st as? SessionStatus.Authenticated)?.session?.user
            _status.update {
                it.copy(
                    userId = user?.id, email = user?.email,
                    name = user?.userMetadata?.let { m -> (m["full_name"] ?: m["name"])?.jsonPrimitive?.content },
                )
            }
        }.launchIn(scope)
        scope.launch {
            client.get().auth.awaitInitialization()
            if (_status.value.userId != null) {
                SyncWorker.now(context)
                SyncWorker.schedulePeriodic(context)
            }
        }
    }

    /**
     * After Google sign-in. With no local profile this restores the account
     * (returns true if the server had one). A guest profile moves to the account.
     */
    suspend fun onSignedIn(): Boolean {
        val uid = client.get().auth.currentUserOrNull()?.id ?: return false
        _status.update { it.copy(userId = uid) }
        val p = dao.profile()
        when {
            p == null -> {}
            p.id == uid -> {}
            p.isGuest -> adopt(p.id, uid)
            else -> {
                // Another account's data is still on this phone; never mix the two.
                client.get().auth.signOut()
                error(tr("This phone still holds another account's data. Sign out of it first."))
            }
        }
        val ok = runCatching { syncNow() }.isSuccess
        SyncWorker.schedulePeriodic(context)
        if (p == null && dao.profile() == null && !ok) error(tr("Couldn't reach the server. Check the connection and try again."))
        return dao.profile() != null
    }

    /** Re-key every guest row to the account and queue it all for upload, in one transaction. */
    private suspend fun adopt(old: String, new: String) = db.withTransaction {
        sync.clearOutbox()
        sync.moveProfile(old, new)
        sync.moveTemplates(old, new)
        sync.moveUserAmals(old, new)
        sync.moveHistory(old, new)
        sync.moveExcuses(old, new)
        sync.allLogs(old).forEach { l -> sync.moveLog(l.id, Ids.log(new, l.templateId, l.periodKey), new) }
        SyncTriggers.ENQUEUE_ALL.forEach { db.openHelper.writableDatabase.execSQL(it) }
    }

    /** Push, then pull. Throws on failure so the worker can retry. */
    suspend fun syncNow() = lock.withLock {
        if (!SupabaseConfig.isConfigured) return@withLock
        val uid = client.get().auth.currentUserOrNull()?.id ?: return@withLock
        _status.update { it.copy(running = true, error = null) }
        try {
            push()
            val changed = pull(uid)
            refreshCoMembers(uid)
            sync.putState(SyncStateEntity(LAST_SYNC, System.currentTimeMillis().toString()))
            if (changed) {
                repo.seed()
                dao.profile()?.let { repo.recalc(LocalDate.parse(it.startDate)) }
            }
            repo.reconcileGroups()
            // The tree is extra: a failure here must not fail the sync.
            runCatching { publishQalb(uid) }
            _status.update { it.copy(running = false) }
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            // Cancelled (for example the screen that started it went away): not a failure.
            _status.update { it.copy(running = false) }
            throw e
        } catch (e: Exception) {
            _status.update { it.copy(running = false, error = e.message ?: e.toString()) }
            throw e
        }
    }

    private suspend fun push() {
        val pending = sync.outbox()
        if (pending.isEmpty()) return
        val byTable = pending.groupBy { it.tbl }
        for (t in tables) {
            val entries = byTable[t.name] ?: continue
            for (chunk in entries.chunked(CHUNK)) {
                t.upload(chunk.map { it.key })
                // Only the entries read here: a newer change to the same row has a new seq and stays queued.
                sync.deleteOutbox(chunk.map { it.seq })
            }
        }
    }

    private suspend fun <T> Table<T>.upload(keys: List<String>) {
        val rows = load(keys)
        if (rows.isNotEmpty()) client.get().from(name).upsert(rows.map { encode(it) })
    }

    /** Pull every table's rows changed since its cursor. Returns true if any of the user's own data changed. */
    private suspend fun pull(uid: String): Boolean {
        var groupsChanged = false
        for (t in groupTables) groupsChanged = pullTable(t, uid) || groupsChanged
        // A new member or a newly shared amal makes older rows readable that are behind the cursors.
        if (groupsChanged) listOf("amal_templates", "amal_versions", "logs").forEach { sync.deleteState("pull:$it") }
        var changed = false
        for (t in tables) changed = pullTable(t, uid) || changed
        return changed
    }

    private suspend fun <T> pullTable(t: Table<T>, uid: String): Boolean {
        var changed = false
        run {
            val cursorKey = "pull:${t.name}"
            val since = (sync.state(cursorKey)?.toLongOrNull() ?: 0L) - OVERLAP_MS
            var offset = 0L
            var maxSeen = since
            while (true) {
                val page = client.get().from(t.name).select {
                    filter {
                        gt("updated_at", since)
                        t.owner?.let { eq(it, uid) }
                    }
                    order("updated_at", Order.ASCENDING)
                    range(offset, offset + PAGE - 1)
                }.data
                val objects = SupabaseModule.json.decodeFromString(ListSerializer(JsonObject.serializer()), page)
                if (objects.isEmpty()) break
                objects.forEach { o -> maxSeen = maxOf(maxSeen, o["updated_at"]!!.jsonPrimitive.content.toLong()) }
                changed = t.applyPulled(objects, uid) || changed
                if (objects.size < PAGE) break
                offset += PAGE
            }
            if (maxSeen > since) sync.putState(SyncStateEntity(cursorKey, maxSeen.toString()))
        }
        return changed
    }

    /** Names, salah scale and excused dates of the people the user shares a group with. */
    private suspend fun refreshCoMembers(uid: String) {
        val groups = groupDao.myGroupIds(uid)
        if (groups.isEmpty()) return groupDao.replaceCoMembers(emptyList(), emptyList())
        val pg = client.get().postgrest
        val profiles = pg.rpc("co_member_profiles").decodeList<CoProfileEntity>().filter { it.id != uid }
        val excuses = groups.flatMap { gid ->
            pg.rpc("group_excused_dates", buildJsonObject { put("gid", gid) }).decodeList<CoExcuseEntity>()
        }.filter { !it.deleted && it.userId != uid }.distinctBy { listOf(it.userId, it.startDate, it.endDate, it.scope) }
        groupDao.replaceCoMembers(profiles, excuses)
        runCatching {
            val trees = pg.rpc("co_member_qalb").decodeList<QalbState>().filter { it.userId != uid }
            sync.putState(SyncStateEntity(CO_QALB, SupabaseModule.json.encodeToString(ListSerializer(QalbState.serializer()), trees)))
        }
    }

    /** Co-members' trees as last pulled, by user id. */
    val coQalb: Flow<Map<String, QalbState>> = sync.observeState(CO_QALB).map { v ->
        v?.let { runCatching { SupabaseModule.json.decodeFromString(ListSerializer(QalbState.serializer()), it) }.getOrNull() }
            .orEmpty().associateBy { it.userId }
    }

    /** Shares this user's tree with their groups, when it changed since last sent. */
    private suspend fun publishQalb(uid: String) {
        if (groupDao.myGroupIds(uid).isEmpty()) return
        val s = repo.load() ?: return
        val today = s.today()
        val cache = dao.observeDayScores().first().associateBy { LocalDate.parse(it.date) }
        val latest = cache[today] ?: cache.maxByOrNull { it.key }?.value ?: return
        val q = QalbState(
            userId = uid,
            health = (app.amaltracker.ui.today.displayHealth(cache, today, today) * 10).roundToInt() / 10.0,
            xp = latest.xp,
            streak = latest.overallStreak,
            resting = s.calc.isExcusedDay(today),
            asOf = today.toString(),
        )
        val body = JsonObject(SupabaseModule.json.encodeToJsonElement(QalbState.serializer(), q).jsonObject - "updated_at")
        val text = body.toString()
        if (sync.state(QALB_SENT) == text) return
        client.get().from("qalb_states").upsert(body)
        sync.putState(SyncStateEntity(QALB_SENT, text))
    }

    /** Save pulled rows that differ from this phone's copy. Returns true if any did (for logs: any of the user's own). */
    private suspend fun <T> Table<T>.applyPulled(objects: List<JsonObject>, uid: String): Boolean {
        val rows = objects.map { SupabaseModule.json.decodeFromJsonElement(serializer, it) }
        var applied = false
        db.withTransaction {
            val pendingKeys = sync.pendingKeys(name).toSet()
            val local = rows.map(key).chunked(CHUNK).flatMap { load(it) }.associateBy(key)
            // Our own pushes come back with only updated_at changed: skip those, so no needless recalculation.
            val fresh = rows.filter { r -> key(r) !in pendingKeys && local[key(r)]?.let { same(it, r) } != true }
            if (fresh.isEmpty()) return@withTransaction
            // The flag row keeps the outbox triggers from queueing what we just pulled.
            sync.putState(SyncStateEntity("pulling", "1"))
            save(fresh)
            sync.deleteState("pulling")
            applied = mineOf == null || fresh.any { mineOf.invoke(it) == uid }
        }
        return applied
    }

    /**
     * Upload what's left, then wipe this phone's data and the session.
     * Returns false (and keeps everything) if changes couldn't be uploaded,
     * unless [force] is set.
     */
    suspend fun signOut(force: Boolean = false): Boolean {
        runCatching { syncNow() }
        if (!force && sync.outbox().isNotEmpty()) return false
        SyncWorker.cancel(context)
        runCatching { client.get().auth.signOut() }
        lock.withLock { withContext(Dispatchers.IO) { db.clearAllTables() } }
        _status.update { SyncStatus() }
        return true
    }

    private class Table<T>(
        val name: String,
        val serializer: KSerializer<T>,
        /** Column holding the signed-in user's id, to pull only own rows. */
        val owner: String?,
        val key: (T) -> String,
        val load: suspend (List<String>) -> List<T>,
        val save: suspend (List<T>) -> Unit,
        /** Whose row it is, when the table holds other people's rows too. */
        val mineOf: ((T) -> String)? = null,
    ) {
        fun encode(row: T): JsonObject = SupabaseModule.json.encodeToJsonElement(serializer, row).jsonObject
        fun same(a: T, b: T) = encode(a) - "updated_at" == encode(b) - "updated_at"
    }

    companion object {
        const val LAST_SYNC = "last_sync"
        private const val CO_QALB = "co_qalb"
        private const val QALB_SENT = "qalb_sent"
        private const val CHUNK = 400
        private const val PAGE = 1000L
        /** Re-pull the last minute each time, in case a slow write landed behind the cursor. */
        private const val OVERLAP_MS = 60_000L

        private val ProfileSer = app.amaltracker.data.local.ProfileEntity.serializer()
        private val TemplateSer = app.amaltracker.data.local.TemplateEntity.serializer()
        private val VersionSer = app.amaltracker.data.local.VersionEntity.serializer()
        private val UserAmalSer = app.amaltracker.data.local.UserAmalEntity.serializer()
        private val HistorySer = app.amaltracker.data.local.UserAmalHistoryEntity.serializer()
        private val ExcuseSer = app.amaltracker.data.local.ExcuseEntity.serializer()
        private val LogSer = app.amaltracker.data.local.LogEntity.serializer()
        private val GroupSer = app.amaltracker.data.local.GroupEntity.serializer()
        private val MemberSer = app.amaltracker.data.local.GroupMemberEntity.serializer()
        private val GroupAmalSer = app.amaltracker.data.local.GroupAmalEntity.serializer()
    }
}
