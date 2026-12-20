package app.amaltracker.notify

import app.amaltracker.i18n.tr
import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.RemoteViews
import app.amaltracker.MainActivity
import app.amaltracker.R
import app.amaltracker.data.repo.AmalRepository
import app.amaltracker.data.repo.Snapshot
import app.amaltracker.domain.GrowthStage
import app.amaltracker.domain.NafsMood
import app.amaltracker.ui.common.Sky
import app.amaltracker.ui.theme.ThemeState
import app.amaltracker.ui.today.buildToday
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/**
 * Home-screen widget: the top of the Today tab in small. Sky by prayer time,
 * the Qalb tree, today's score, streak and what is left, in the user's theme.
 */
class TodayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = later(context)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = later(context)

    private fun later(context: Context) {
        val result = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try { refresh(context) } finally { result.finish() }
        }
    }

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps { fun repo(): AmalRepository }

    companion object {
        private val DAY: DateTimeFormatter get() = DateTimeFormatter.ofPattern("EEE d MMM", app.amaltracker.i18n.I18n.locale)
        private val lock = Mutex()

        suspend fun refresh(context: Context) = lock.withLock {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidget::class.java))
            if (ids.isEmpty()) return@withLock
            val repo = EntryPointAccessors.fromApplication(context, Deps::class.java).repo()
            val s = repo.load()
            val content = content(context, s, repo)
            val open = PendingIntent.getActivity(
                context, 1, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE,
            )
            for (id in ids) {
                val (w, h) = sizeDp(manager, id)
                for (quality in floatArrayOf(1f, 0.7f, 0.5f)) {
                    val ok = runCatching {
                        val views = RemoteViews(context.packageName, R.layout.widget_today)
                        views.setImageViewBitmap(R.id.widget_art, WidgetArt.render(context, content, w, h, quality))
                        views.setContentDescription(R.id.widget_art, describe(content))
                        views.setInt(R.id.widget_root, "setBackgroundResource", 0)
                        views.setOnClickPendingIntent(R.id.widget_root, open)
                        manager.updateAppWidget(id, views)
                    }.onFailure { Log.w("TodayWidget", "update at quality $quality failed", it) }.isSuccess
                    if (ok) break
                }
            }
            scheduleNextSky(context, s, ids)
        }

        private fun content(context: Context, s: Snapshot?, repo: AmalRepository): WidgetArt.Content {
            val palette = ThemeState.saved(context)
            if (s == null) return WidgetArt.Content(
                Sky.byHour(LocalDateTime.now().hour), palette, tr("Amal Tracker"), null, tr("Plant your first amal"),
                0, 0, 0, NafsMood.HEALTHY, GrowthStage.SEEDLING, false, tr("Open the app to start"),
            )
            val m = buildToday(s, s.today(), repo.dayScores.value)
            val left = m.salah.filter { it.log?.tier == null && !it.excused }.map { it.prayer.displayName } +
                m.groups.flatMap { it.second }.filter { !it.done && !it.excused && it.required && !it.isQuota }.map { it.amal.name }
            val score = m.score
            return WidgetArt.Content(
                sky = Sky.at(s),
                palette = palette,
                title = tr("Today · ") + m.date.format(DAY),
                score = score,
                message = when {
                    score == null -> tr("Nothing due yet")
                    score >= 0.999 -> tr("A full day. Alhamdulillah.")
                    m.excusedDay -> tr("Rest is part of the path.")
                    score >= 0.75 -> tr("A strong day so far.")
                    score >= 0.45 -> tr("A steady day.")
                    else -> tr("Every amal grows a leaf.")
                },
                streak = m.streak,
                done = m.done,
                due = m.due,
                mood = NafsMood.fromHealth(m.health.roundToInt()),
                stage = GrowthStage.forLevel(m.level),
                resting = m.excusedDay,
                footer = when {
                    m.excusedDay -> tr("Excused day. Rest well.")
                    left.isEmpty() -> tr("All done for today. Alhamdulillah.")
                    else -> tr("Left: ") + left.joinToString(", ")
                },
            )
        }

        private fun describe(c: WidgetArt.Content) =
            tr("Today's score {0}, {1} of {2} done, ", c.score?.let { tr("{0} percent", (it * 100).roundToInt()) } ?: tr("not started"), c.done, c.due) +
                tr("{0} day streak. {1}", c.streak, c.footer)

        /** The widget's size in dp: width of the portrait cell span and its tallest height. */
        private fun sizeDp(manager: AppWidgetManager, id: Int): Pair<Float, Float> {
            val o = manager.getAppWidgetOptions(id)
            val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
            val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
            return (if (w > 0) w.toFloat() else 260f) to (if (h > 0) h.toFloat() else 180f)
        }

        /** Wakes the widget when the sky next turns (Fajr also starts a new amal day), so it never shows yesterday's sky for long. */
        private fun scheduleNextSky(context: Context, s: Snapshot?, ids: IntArray) {
            val now = s?.now() ?: return
            val t = runCatching { s.prayers?.times(now.toLocalDate()) }.getOrNull() ?: return
            val next = listOf(t.fajr, t.sunrise.plusMinutes(20), t.maghrib, t.isha, t.nextFajr).firstOrNull { it > now } ?: return
            val at = next.atZone(s.zone).toInstant().toEpochMilli() + 30_000
            val intent = Intent(context, TodayWidget::class.java)
                .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            val pi = PendingIntent.getBroadcast(context, 7, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            context.getSystemService(AlarmManager::class.java)?.set(AlarmManager.RTC, at, pi)
        }
    }
}
