package app.amaltracker.notify

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import app.amaltracker.MainActivity
import app.amaltracker.R
import app.amaltracker.data.repo.AmalRepository
import app.amaltracker.ui.today.buildToday
import app.amaltracker.ui.today.pct
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Home-screen widget: today's score, how many required amals are done, and what is left. */
class TodayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val result = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try { refresh(context) } finally { result.finish() }
        }
    }

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps { fun repo(): AmalRepository }

    companion object {
        suspend fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidget::class.java))
            if (ids.isEmpty()) return
            val repo = EntryPointAccessors.fromApplication(context, Deps::class.java).repo()
            val s = repo.load()
            val views = RemoteViews(context.packageName, R.layout.widget_today)
            if (s == null) {
                views.setTextViewText(R.id.widget_done, "Open the app to start")
            } else {
                val m = buildToday(s, s.today(), repo.dayScores.value)
                val left = m.salah.filter { it.log?.tier == null && !it.excused }.map { it.prayer.displayName } +
                    m.groups.flatMap { it.second }.filter { !it.done && !it.excused && it.required && !it.isQuota }.map { it.amal.name }
                views.setTextViewText(R.id.widget_score, pct(m.score) + if (m.score != null) "%" else "")
                views.setTextViewText(R.id.widget_done, "${m.done} of ${m.due} done" + if (m.streak > 0) " · ${m.streak} day streak" else "")
                views.setProgressBar(R.id.widget_bar, 100, ((m.score ?: 0.0) * 100).toInt(), false)
                views.setTextViewText(
                    R.id.widget_next,
                    when {
                        m.excusedDay -> "Excused day. Rest well."
                        left.isEmpty() -> "All done for today. Alhamdulillah."
                        else -> "Left: " + left.joinToString(", ")
                    },
                )
            }
            val open = PendingIntent.getActivity(
                context, 1, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, open)
            manager.updateAppWidget(ids, views)
        }
    }
}
