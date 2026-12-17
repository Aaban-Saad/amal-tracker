package app.amaltracker.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface AmalDao {
    // Profile
    @Query("SELECT * FROM profiles LIMIT 1")
    fun observeProfile(): Flow<ProfileEntity?>

    @Query("SELECT * FROM profiles LIMIT 1")
    suspend fun profile(): ProfileEntity?

    @Upsert
    suspend fun upsertProfile(p: ProfileEntity)

    // Seed data
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(items: List<CategoryEntity>)

    @Query("SELECT * FROM categories ORDER BY sortOrder")
    fun observeCategories(): Flow<List<CategoryEntity>>

    // Templates and versions
    @Query("SELECT * FROM amal_templates WHERE deletedAt IS NULL")
    fun observeTemplates(): Flow<List<TemplateEntity>>

    @Query("SELECT * FROM amal_templates WHERE id = :id")
    suspend fun template(id: String): TemplateEntity?

    @Upsert
    suspend fun upsertTemplate(t: TemplateEntity)

    @Upsert
    suspend fun upsertTemplates(t: List<TemplateEntity>)

    @Query("SELECT * FROM amal_versions")
    fun observeVersions(): Flow<List<VersionEntity>>

    @Query("SELECT * FROM amal_versions WHERE templateId = :id ORDER BY effectiveFrom")
    suspend fun versions(id: String): List<VersionEntity>

    @Upsert
    suspend fun upsertVersion(v: VersionEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertVersionsIfMissing(v: List<VersionEntity>)

    // What the person tracks
    @Query("SELECT * FROM user_amals WHERE userId = :userId")
    fun observeUserAmals(userId: String): Flow<List<UserAmalEntity>>

    @Query("SELECT * FROM user_amals WHERE userId = :userId AND templateId = :templateId")
    suspend fun userAmal(userId: String, templateId: String): UserAmalEntity?

    @Upsert
    suspend fun upsertUserAmal(u: UserAmalEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUserAmalsIfMissing(u: List<UserAmalEntity>)

    @Query("SELECT * FROM user_amal_history WHERE userId = :userId")
    fun observeHistory(userId: String): Flow<List<UserAmalHistoryEntity>>

    @Upsert
    suspend fun upsertHistory(h: UserAmalHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertHistoryIfMissing(h: List<UserAmalHistoryEntity>)

    // Logs
    @Query("SELECT * FROM logs WHERE userId = :userId AND deleted = 0")
    fun observeLogs(userId: String): Flow<List<LogEntity>>

    @Query("SELECT * FROM logs WHERE id = :id")
    suspend fun log(id: String): LogEntity?

    @Upsert
    suspend fun upsertLog(l: LogEntity)

    @Query("SELECT COUNT(*) FROM logs WHERE userId = :userId AND templateId = :templateId AND deleted = 0")
    suspend fun logCount(userId: String, templateId: String): Int

    @Query("UPDATE logs SET deleted = 1, updatedAt = :now WHERE userId = :userId AND templateId = :templateId")
    suspend fun softDeleteLogs(userId: String, templateId: String, now: Long)

    // Excuses
    @Query("SELECT * FROM excuses WHERE userId = :userId AND deleted = 0 ORDER BY startDate DESC")
    fun observeExcuses(userId: String): Flow<List<ExcuseEntity>>

    @Upsert
    suspend fun upsertExcuse(e: ExcuseEntity)

    @Query("SELECT * FROM excuses WHERE id = :id")
    suspend fun excuse(id: String): ExcuseEntity?

    // Score cache
    @Query("SELECT * FROM day_scores ORDER BY date")
    fun observeDayScores(): Flow<List<DayScoreEntity>>

    @Query("SELECT * FROM day_scores WHERE date < :date ORDER BY date DESC LIMIT 1")
    suspend fun dayScoreBefore(date: String): DayScoreEntity?

    @Query("SELECT MAX(date) FROM day_scores")
    suspend fun lastScoredDate(): String?

    @Upsert
    suspend fun upsertDayScores(rows: List<DayScoreEntity>)

    @Query("DELETE FROM day_scores WHERE date >= :date")
    suspend fun deleteDayScoresFrom(date: String)
}
