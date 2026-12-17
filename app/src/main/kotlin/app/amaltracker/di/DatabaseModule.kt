package app.amaltracker.di

import android.content.Context
import androidx.room.Room
import app.amaltracker.data.local.AmalDatabase
import app.amaltracker.data.local.AmalDao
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
            .build()

    @Provides
    fun amalDao(db: AmalDatabase): AmalDao = db.amalDao()
}
