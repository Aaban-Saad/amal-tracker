package app.amaltracker

import android.app.Application
import app.amaltracker.data.repo.AmalRepository
import app.amaltracker.data.repo.AppState
import app.amaltracker.data.sync.Syncer
import app.amaltracker.notify.ReminderScheduler
import app.amaltracker.notify.TodayWidget
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class AmalApp : Application() {
    @Inject lateinit var syncer: Syncer
    @Inject lateinit var repo: AmalRepository
    @Inject lateinit var reminders: ReminderScheduler

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        app.amaltracker.i18n.I18n.load(this)
        syncer.start()
        // Any change to amals, logs or settings can move the next reminder or the widget's numbers.
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            combine(repo.state, repo.dayScores) { st, _ -> st }.debounce(1_000).collect { st ->
                reminders.reschedule((st as? AppState.Ready)?.snapshot)
                TodayWidget.refresh(this@AmalApp)
                app.amaltracker.notify.PrayerWidget.refresh(this@AmalApp)
            }
        }
    }
}
