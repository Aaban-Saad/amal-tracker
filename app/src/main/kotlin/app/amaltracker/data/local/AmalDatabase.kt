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
        GroupEntity::class,
        GroupMemberEntity::class,
        GroupAmalEntity::class,
        CoProfileEntity::class,
        CoExcuseEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
abstract class AmalDatabase : RoomDatabase() {
    abstract fun amalDao(): AmalDao
    abstract fun syncDao(): SyncDao
    abstract fun groupDao(): GroupDao
}
