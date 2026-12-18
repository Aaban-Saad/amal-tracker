package app.amaltracker.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface GroupDao {
    @Query("SELECT * FROM groups WHERE deletedAt IS NULL ORDER BY createdAt")
    fun observeGroups(): Flow<List<GroupEntity>>

    @Query("SELECT * FROM group_members")
    fun observeMembers(): Flow<List<GroupMemberEntity>>

    @Query("SELECT * FROM group_amals")
    fun observeSets(): Flow<List<GroupAmalEntity>>

    @Query("SELECT * FROM co_profiles")
    fun observeCoProfiles(): Flow<List<CoProfileEntity>>

    /** Changes whenever any log is written, here or by a pull. */
    @Query("SELECT MAX(updatedAt) FROM logs")
    fun observeLogsVersion(): Flow<Long?>

    @Query("SELECT * FROM co_excuses")
    fun observeCoExcuses(): Flow<List<CoExcuseEntity>>

    /** Groups the user is in now. */
    @Query(
        "SELECT g.id FROM groups g JOIN group_members m ON m.groupId = g.id " +
            "WHERE g.deletedAt IS NULL AND m.userId = :userId AND m.leftAt IS NULL"
    )
    suspend fun myGroupIds(userId: String): List<String>

    @Query("SELECT * FROM group_amals WHERE groupId IN (:groupIds) AND removedAt IS NULL")
    suspend fun currentSets(groupIds: List<String>): List<GroupAmalEntity>

    /** Logs of these people for these amals, deleted ones too: a deleted log can keep a frozen board value. */
    @Query("SELECT * FROM logs WHERE userId IN (:userIds) AND templateId IN (:templateIds)")
    suspend fun boardLogs(userIds: List<String>, templateIds: List<String>): List<LogEntity>

    @Query("SELECT * FROM groups WHERE id IN (:keys)") suspend fun groups(keys: List<String>): List<GroupEntity>
    @Query("SELECT * FROM group_members WHERE groupId || '|' || userId IN (:keys)") suspend fun members(keys: List<String>): List<GroupMemberEntity>
    @Query("SELECT * FROM group_amals WHERE groupId || '|' || templateId IN (:keys)") suspend fun sets(keys: List<String>): List<GroupAmalEntity>

    @Upsert suspend fun upsertGroups(r: List<GroupEntity>)
    @Upsert suspend fun upsertMembers(r: List<GroupMemberEntity>)
    @Upsert suspend fun upsertSets(r: List<GroupAmalEntity>)

    @Query("DELETE FROM co_profiles") suspend fun clearCoProfiles()
    @Insert suspend fun insertCoProfiles(r: List<CoProfileEntity>)
    @Query("DELETE FROM co_excuses") suspend fun clearCoExcuses()
    @Insert suspend fun insertCoExcuses(r: List<CoExcuseEntity>)

    @Transaction
    suspend fun replaceCoMembers(profiles: List<CoProfileEntity>, excuses: List<CoExcuseEntity>) {
        clearCoProfiles()
        insertCoProfiles(profiles)
        clearCoExcuses()
        insertCoExcuses(excuses)
    }
}
