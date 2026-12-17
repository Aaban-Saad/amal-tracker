package app.amaltracker.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Outbox, cursors and the bulk reads and writes sync needs. */
@Dao
interface SyncDao {
    @Query("SELECT * FROM outbox ORDER BY seq")
    suspend fun outbox(): List<OutboxEntity>

    @Query("SELECT COUNT(*) FROM outbox")
    fun observeOutboxCount(): Flow<Int>

    @Query("DELETE FROM outbox WHERE seq IN (:seqs)")
    suspend fun deleteOutbox(seqs: List<Long>)

    @Query("DELETE FROM outbox")
    suspend fun clearOutbox()

    @Query("SELECT `key` FROM outbox WHERE tbl = :table")
    suspend fun pendingKeys(table: String): List<String>

    @Query("SELECT value FROM sync_state WHERE `key` = :key")
    suspend fun state(key: String): String?

    @Query("SELECT value FROM sync_state WHERE `key` = :key")
    fun observeState(key: String): Flow<String?>

    @Upsert
    suspend fun putState(s: SyncStateEntity)

    @Query("DELETE FROM sync_state WHERE `key` = :key")
    suspend fun deleteState(key: String)

    // Rows by outbox key, for pushing
    @Query("SELECT * FROM profiles WHERE id IN (:keys)")
    suspend fun profiles(keys: List<String>): List<ProfileEntity>

    @Query("SELECT * FROM amal_templates WHERE id IN (:keys)")
    suspend fun templates(keys: List<String>): List<TemplateEntity>

    @Query("SELECT * FROM amal_versions WHERE templateId || '|' || effectiveFrom IN (:keys)")
    suspend fun versions(keys: List<String>): List<VersionEntity>

    @Query("SELECT * FROM user_amals WHERE userId || '|' || templateId IN (:keys)")
    suspend fun userAmals(keys: List<String>): List<UserAmalEntity>

    @Query("SELECT * FROM user_amal_history WHERE userId || '|' || templateId || '|' || effectiveFrom IN (:keys)")
    suspend fun history(keys: List<String>): List<UserAmalHistoryEntity>

    @Query("SELECT * FROM excuses WHERE id IN (:keys)")
    suspend fun excuses(keys: List<String>): List<ExcuseEntity>

    @Query("SELECT * FROM logs WHERE id IN (:keys)")
    suspend fun logs(keys: List<String>): List<LogEntity>

    // Pulled rows
    @Upsert suspend fun upsertProfiles(r: List<ProfileEntity>)
    @Upsert suspend fun upsertTemplates(r: List<TemplateEntity>)
    @Upsert suspend fun upsertVersions(r: List<VersionEntity>)
    @Upsert suspend fun upsertUserAmals(r: List<UserAmalEntity>)
    @Upsert suspend fun upsertHistory(r: List<UserAmalHistoryEntity>)
    @Upsert suspend fun upsertExcuses(r: List<ExcuseEntity>)
    @Upsert suspend fun upsertLogs(r: List<LogEntity>)

    // Moving guest data to the signed-in account
    @Query("UPDATE profiles SET id = :new, isGuest = 0 WHERE id = :old")
    suspend fun moveProfile(old: String, new: String)

    @Query("UPDATE amal_templates SET ownerUserId = :new WHERE ownerUserId = :old")
    suspend fun moveTemplates(old: String, new: String)

    @Query("UPDATE user_amals SET userId = :new WHERE userId = :old")
    suspend fun moveUserAmals(old: String, new: String)

    @Query("UPDATE user_amal_history SET userId = :new WHERE userId = :old")
    suspend fun moveHistory(old: String, new: String)

    @Query("UPDATE excuses SET userId = :new WHERE userId = :old")
    suspend fun moveExcuses(old: String, new: String)

    @Query("SELECT * FROM logs WHERE userId = :userId")
    suspend fun allLogs(userId: String): List<LogEntity>

    @Query("UPDATE logs SET id = :newId, userId = :newUser WHERE id = :oldId")
    suspend fun moveLog(oldId: String, newId: String, newUser: String)
}
