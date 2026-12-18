package app.amaltracker.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * SQLite triggers that queue every local change into the outbox, so no write
 * path in the app can forget to. Rows written by a pull are skipped while the
 * "pulling" flag row exists in sync_state. Built-in amals (owner "system")
 * live only in the app and are never queued.
 */
object SyncTriggers {
    /** Synced tables in push order (parents before children), with the SQL that builds each row's outbox key. */
    val KEYS = linkedMapOf(
        "profiles" to "id",
        "amal_templates" to "id",
        "amal_versions" to "templateId || '|' || effectiveFrom",
        "user_amals" to "userId || '|' || templateId",
        "user_amal_history" to "userId || '|' || templateId || '|' || effectiveFrom",
        "excuses" to "id",
        "logs" to "id",
    )

    /** M2 (version 3): everything but built-ins. */
    private fun rowFilterV3(table: String, row: String) = when (table) {
        "amal_templates" -> "$row.ownerType != 'system'"
        "amal_versions" -> "$row.templateId NOT IN (SELECT id FROM amal_templates WHERE ownerType = 'system')"
        else -> "1"
    }

    /**
     * From M3 (version 4): only the user's own rows. Group amals and
     * co-members' logs arrive by pull, and group changes go straight to the
     * server, so none of them may be queued.
     */
    private fun rowFilter(table: String, row: String) = when (table) {
        "profiles" -> "1"
        "amal_templates" -> "$row.ownerType = 'user' AND $row.ownerUserId IN (SELECT id FROM profiles)"
        "amal_versions" -> "$row.templateId IN (SELECT id FROM amal_templates WHERE ownerType = 'user' AND ownerUserId IN (SELECT id FROM profiles))"
        else -> "$row.userId IN (SELECT id FROM profiles)"
    }

    private const val NOT_PULLING = "NOT EXISTS (SELECT 1 FROM sync_state WHERE key = 'pulling')"

    private fun triggers(filter: (String, String) -> String): List<String> = KEYS.flatMap { (table, key) ->
        val newKey = key.split(" || '|' || ").joinToString(" || '|' || ") { if (it.startsWith("'")) it else "NEW.$it" }
        listOf("INSERT", "UPDATE").map { op ->
            """CREATE TRIGGER IF NOT EXISTS outbox_${table}_${op.lowercase()} AFTER $op ON $table
               WHEN $NOT_PULLING AND ${filter(table, "NEW")}
               BEGIN INSERT OR REPLACE INTO outbox (tbl, `key`) VALUES ('$table', $newKey); END"""
        }
    }

    val CREATE: List<String> = triggers(::rowFilter)
    private val CREATE_V3: List<String> = triggers(::rowFilterV3)
    private val DROP: List<String> = KEYS.keys.flatMap { t -> listOf("insert", "update").map { "DROP TRIGGER IF EXISTS outbox_${t}_$it" } }

    /** Queue every own row, for the first upload after signing in. */
    val ENQUEUE_ALL: List<String> = KEYS.map { (table, key) ->
        "INSERT OR REPLACE INTO outbox (tbl, `key`) SELECT '$table', $key FROM $table AS r WHERE ${rowFilter(table, "r")}"
    }

    /** Room version 2 (M1) to 3 (M2): the outbox, sync state and the triggers. */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `outbox` (`seq` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `tbl` TEXT NOT NULL, `key` TEXT NOT NULL)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_outbox_tbl_key` ON `outbox` (`tbl`, `key`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `sync_state` (`key` TEXT NOT NULL, `value` TEXT NOT NULL, PRIMARY KEY(`key`))")
            CREATE_V3.forEach(db::execSQL)
        }
    }

    /** Version 3 (M2) to 4 (M3): group tables, the group that added an amal, own-rows-only triggers. */
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `user_amals` ADD COLUMN `viaGroup` TEXT")
            GROUP_TABLES.forEach(db::execSQL)
            DROP.forEach(db::execSQL)
            CREATE.forEach(db::execSQL)
        }
    }

    /** As Room generates them for version 4 (schemas/4.json). */
    private val GROUP_TABLES = listOf(
        "CREATE TABLE IF NOT EXISTS `groups` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `ownerId` TEXT NOT NULL, `inviteCode` TEXT NOT NULL, `weekStart` TEXT NOT NULL, `tierOverrides` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`id`))",
        "CREATE TABLE IF NOT EXISTS `group_members` (`groupId` TEXT NOT NULL, `userId` TEXT NOT NULL, `role` TEXT NOT NULL, `joinedAt` INTEGER NOT NULL, `leftAt` INTEGER, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`groupId`, `userId`))",
        "CREATE TABLE IF NOT EXISTS `group_amals` (`groupId` TEXT NOT NULL, `templateId` TEXT NOT NULL, `weightOverride` INTEGER, `required` INTEGER, `addedAt` INTEGER NOT NULL, `removedAt` INTEGER, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`groupId`, `templateId`))",
        "CREATE TABLE IF NOT EXISTS `co_profiles` (`id` TEXT NOT NULL, `displayName` TEXT NOT NULL, `salahProfile` TEXT NOT NULL, `timezone` TEXT NOT NULL, `hijriOffset` INTEGER NOT NULL, `privacy` TEXT NOT NULL, `startDate` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        "CREATE TABLE IF NOT EXISTS `co_excuses` (`rowId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `userId` TEXT NOT NULL, `startDate` TEXT NOT NULL, `endDate` TEXT NOT NULL, `scope` TEXT NOT NULL, `deleted` INTEGER NOT NULL)",
    )
}
