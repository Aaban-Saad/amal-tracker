package app.amaltracker.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Every Room schema change ships with a migration and a test, so an update never wipes data. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AmalDatabase::class.java)

    @Test
    fun m1DataSurvivesAndNewChangesAreQueued() {
        helper.createDatabase(DB, 2).use { db ->
            db.execSQL(
                "INSERT INTO logs (id, userId, templateId, periodKey, value, withSunnah, late, loggedAt, updatedAt, deleted) " +
                    "VALUES ('l1', 'u1', 't1', '2026-12-16', 1, 0, 0, 1, 1, 0)"
            )
        }
        helper.runMigrationsAndValidate(DB, 3, true, SyncTriggers.MIGRATION_2_3).use { db ->
            db.query("SELECT value FROM logs WHERE id = 'l1'").use { assertEquals(true, it.moveToFirst()); assertEquals(1, it.getInt(0)) }

            db.execSQL("UPDATE logs SET value = 2 WHERE id = 'l1'")
            db.execSQL(
                "INSERT INTO amal_templates (id, ownerType, name, icon, categoryKey, trackingType, createdAt, updatedAt) " +
                    "VALUES ('sys', 'system', 'Fajr', 'x', 'salah', 'TIERED', 1, 1)"
            )
            db.query("SELECT tbl || ':' || `key` FROM outbox ORDER BY seq").use {
                assertEquals(1, it.count)
                it.moveToFirst()
                assertEquals("logs:l1", it.getString(0))
            }

            // Pulled rows are written with the flag set and are not queued again.
            db.execSQL("DELETE FROM outbox")
            db.execSQL("INSERT INTO sync_state (`key`, value) VALUES ('pulling', '1')")
            db.execSQL("UPDATE logs SET value = 3 WHERE id = 'l1'")
            db.query("SELECT COUNT(*) FROM outbox").use { it.moveToFirst(); assertEquals(0, it.getInt(0)) }
        }
    }

    private companion object {
        const val DB = "migration-test.db"
    }
}
