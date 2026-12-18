package app.amaltracker.di

import android.content.Context
import androidx.room.Room
import app.amaltracker.data.local.AmalDatabase
import app.amaltracker.data.local.AmalDao
import app.amaltracker.data.local.SyncDao
import app.amaltracker.data.local.SyncTriggers
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AmalDatabase =
        Room.databaseBuilder(context, AmalDatabase::class.java, "amal.db")
            // Version 1 (M0) only held seed categories, so it can be dropped.
            // From version 2 on, every schema change ships with a migration.
            .fallbackToDestructiveMigrationFrom(dropAllTables = true, 1)
            .addMigrations(SyncTriggers.MIGRATION_2_3, SyncTriggers.MIGRATION_3_4)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) = SyncTriggers.CREATE.forEach(db::execSQL)
            })
            .build()

    @Provides
    fun amalDao(db: AmalDatabase): AmalDao = db.amalDao()

    @Provides
    fun syncDao(db: AmalDatabase): SyncDao = db.syncDao()

    @Provides
    fun groupDao(db: AmalDatabase): app.amaltracker.data.local.GroupDao = db.groupDao()
}
