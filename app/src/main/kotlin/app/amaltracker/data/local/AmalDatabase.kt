package app.amaltracker.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

/** Local source of truth. The app works fully offline against this. */
@Database(
    entities = [
        ProfileEntity::class,
        CategoryEntity::class,
        TemplateEntity::class,
        VersionEntity::class,
        UserAmalEntity::class,
        UserAmalHistoryEntity::class,
        LogEntity::class,
        ExcuseEntity::class,
        DayScoreEntity::class,
        OutboxEntity::class,
        SyncStateEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class AmalDatabase : RoomDatabase() {
    abstract fun amalDao(): AmalDao
    abstract fun syncDao(): SyncDao
}
