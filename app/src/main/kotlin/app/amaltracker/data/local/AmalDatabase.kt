package app.amaltracker.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

/** Local source of truth. The app works fully offline against this. */
@Database(
    entities = [CategoryEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AmalDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
}
