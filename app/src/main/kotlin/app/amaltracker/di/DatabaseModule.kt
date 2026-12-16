package app.amaltracker.di

import android.content.Context
import androidx.room.Room
import app.amaltracker.data.local.AmalDatabase
import app.amaltracker.data.local.CategoryDao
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
        Room.databaseBuilder(context, AmalDatabase::class.java, "amal.db").build()

    @Provides
    fun categoryDao(db: AmalDatabase): CategoryDao = db.categoryDao()
}
