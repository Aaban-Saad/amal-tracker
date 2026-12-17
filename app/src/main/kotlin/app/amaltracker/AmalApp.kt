package app.amaltracker

import android.app.Application
import app.amaltracker.data.sync.Syncer
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class AmalApp : Application() {
    @Inject lateinit var syncer: Syncer

    override fun onCreate() {
        super.onCreate()
        syncer.start()
    }
}
