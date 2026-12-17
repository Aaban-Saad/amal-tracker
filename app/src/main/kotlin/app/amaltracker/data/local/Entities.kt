package app.amaltracker.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/*
 * Local tables mirror the Supabase schema in the plan, so M2 sync can push
 * and pull them row for row: the synced entities are @Serializable and their
 * fields, in snake_case, are the server's columns. Dates are ISO strings (yyyy-MM-dd), moments are
 * epoch milliseconds, enums are their names, rules are JSON.
 */

/** The person using the app. M1 has one local guest profile; M2 moves it to the account. */
@Serializable
@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val salahProfile: String,
    val timezone: String,
    val hijriOffset: Int = 0,
    val prayerMethod: String,
    val asrMethod: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationName: String? = null,
    val privacy: String = "details",
    /** First day that can be tracked or backfilled. */
    val startDate: String,
    /** Local only: a pulled profile is never a guest. */
    @Transient val isGuest: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val key: String,
    val name: String,
    val icon: String,
    val color: Long,
    val sortOrder: Int,
)

/** Built-in, personal and group amals in one table. */
@Serializable
@Entity(tableName = "amal_templates")
data class TemplateEntity(
    @PrimaryKey val id: String,
    /** system, user or group */
    val ownerType: String,
    val ownerUserId: String? = null,
    val ownerGroupId: String? = null,
    val builtinKey: String? = null,
    val name: String,
    val icon: String,
    val categoryKey: String,
    val trackingType: String,
    val unit: String? = null,
    /** For the five daily prayers. */
    val prayer: String? = null,
    val archivedAt: Long? = null,
    val deletedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

/** The scoring rules in force from a date. */
@Serializable
@Entity(tableName = "amal_versions", primaryKeys = ["templateId", "effectiveFrom"])
data class VersionEntity(
    val templateId: String,
    val effectiveFrom: String,
    val target: Int,
    val weight: Int,
    val required: Boolean,
    val recurrence: String,
    val tiers: String = "{}",
    val updatedAt: Long,
)

/** What a person tracks now. State: active, hidden (built-ins) or archived. */
@Serializable
@Entity(tableName = "user_amals", primaryKeys = ["userId", "templateId"])
data class UserAmalEntity(
    val userId: String,
    val templateId: String,
    val state: String,
    val requiredOverride: Boolean? = null,
    /** Shown only on excused days, counted as optional. */
    val replacement: Boolean = false,
    val reminder: String? = null,
    val sortOrder: Int = 0,
    val updatedAt: Long,
)

/**
 * When a person's own settings for an amal changed (hidden, archived,
 * restored, made optional), so past days keep scoring as they were.
 */
@Serializable
@Entity(tableName = "user_amal_history", primaryKeys = ["userId", "templateId", "effectiveFrom"])
data class UserAmalHistoryEntity(
    val userId: String,
    val templateId: String,
    val effectiveFrom: String,
    val active: Boolean,
    val requiredOverride: Boolean? = null,
    val updatedAt: Long,
)

@Serializable
@Entity(
    tableName = "logs",
    indices = [Index(value = ["userId", "templateId", "periodKey"], unique = true)],
)
data class LogEntity(
    /** Derived from user, amal and period key. */
    @PrimaryKey val id: String,
    val userId: String,
    val templateId: String,
    val periodKey: String,
    val value: Int = 0,
    val tier: String? = null,
    /** Local date-time the salah was prayed, ISO. */
    val prayedAt: String? = null,
    val withSunnah: Boolean = false,
    val scale: String? = null,
    val scaleReason: String? = null,
    /** Saved after its day (or period) ended. */
    val late: Boolean = false,
    val boardValue: Int? = null,
    val boardTier: String? = null,
    val loggedAt: Long,
    val updatedAt: Long,
    val deleted: Boolean = false,
)

@Serializable
@Entity(tableName = "excuses")
data class ExcuseEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val startDate: String,
    val endDate: String,
    val reason: String,
    val scope: String,
    val updatedAt: Long,
    val deleted: Boolean = false,
)

/** Cache of computed results per day. Never synced: every phone computes its own. */
@Entity(tableName = "day_scores")
data class DayScoreEntity(
    @PrimaryKey val date: String,
    val score: Double?,
    val excused: Boolean,
    val health: Double,
    val xp: Long,
    val overallStreak: Int,
    val goodRun: Int,
)

/**
 * Rows changed on this phone that the server hasn't seen yet. Filled by
 * SQLite triggers (see [SyncTriggers]) in the same transaction as the change.
 * A newer change to the same row replaces the entry and gets a new seq.
 */
@Entity(tableName = "outbox", indices = [Index(value = ["tbl", "key"], unique = true)])
data class OutboxEntity(
    @PrimaryKey(autoGenerate = true) val seq: Long = 0,
    val tbl: String,
    /** The row's primary key; composite keys are joined with '|'. */
    val key: String,
)

/** Sync bookkeeping: pull cursors per table, last sync time, the "pulling" flag. */
@Entity(tableName = "sync_state")
data class SyncStateEntity(
    @PrimaryKey val key: String,
    val value: String,
)
