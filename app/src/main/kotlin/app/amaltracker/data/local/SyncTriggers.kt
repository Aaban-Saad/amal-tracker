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

    private fun rowFilter(table: String, row: String) = when (table) {
        "amal_templates" -> "$row.ownerType != 'system'"
        "amal_versions" -> "$row.templateId NOT IN (SELECT id FROM amal_templates WHERE ownerType = 'system')"
        else -> "1"
    }

    private const val NOT_PULLING = "NOT EXISTS (SELECT 1 FROM sync_state WHERE key = 'pulling')"

    val CREATE: List<String> = KEYS.flatMap { (table, key) ->
        val newKey = key.split(" || '|' || ").joinToString(" || '|' || ") { if (it.startsWith("'")) it else "NEW.$it" }
        listOf("INSERT", "UPDATE").map { op ->
            """CREATE TRIGGER IF NOT EXISTS outbox_${table}_${op.lowercase()} AFTER $op ON $table
               WHEN $NOT_PULLING AND ${rowFilter(table, "NEW")}
               BEGIN INSERT OR REPLACE INTO outbox (tbl, `key`) VALUES ('$table', $newKey); END"""
        }
    }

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
            CREATE.forEach(db::execSQL)
        }
    }
}
