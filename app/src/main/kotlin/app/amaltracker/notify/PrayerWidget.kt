package app.amaltracker.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import app.amaltracker.MainActivity
import app.amaltracker.R
import app.amaltracker.domain.DayPrayerTimes
import app.amaltracker.domain.Prayer
import app.amaltracker.i18n.tr
import app.amaltracker.ui.today.TIME
import app.amaltracker.ui.today.TIME_AMPM
import app.amaltracker.ui.today.waqtAt
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration
import java.time.LocalDateTime

/**
 * Home-screen widget with the day's prayer times: time left in the current
 * waqt (a Chronometer, so it ticks every second with no work from the app),
 * the start and end of all five prayers, and sunrise and sunset. It redraws
 * itself when a time begins or ends.
 */
class PrayerWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val result = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try { refresh(context) } finally { result.finish() }
        }
    }

    companion object {
        private val lock = Mutex()
        private val COLS = listOf(
            Triple(R.id.pw_c0, R.id.pw_n0, R.id.pw_s0) to R.id.pw_e0,
            Triple(R.id.pw_c1, R.id.pw_n1, R.id.pw_s1) to R.id.pw_e1,
            Triple(R.id.pw_c2, R.id.pw_n2, R.id.pw_s2) to R.id.pw_e2,
            Triple(R.id.pw_c3, R.id.pw_n3, R.id.pw_s3) to R.id.pw_e3,
            Triple(R.id.pw_c4, R.id.pw_n4, R.id.pw_s4) to R.id.pw_e4,
        )

        suspend fun refresh(context: Context) = lock.withLock {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, PrayerWidget::class.java))
            if (ids.isEmpty()) return@withLock
            val repo = EntryPointAccessors.fromApplication(context, TodayWidget.Deps::class.java).repo()
            val s = repo.load()
            val now = s?.now() ?: LocalDateTime.now()
            val times = s?.let { runCatching { it.prayers?.times(it.today()) }.getOrNull() }
            val views = runCatching { build(context, times, now) }
                .onFailure { Log.w("PrayerWidget", "build failed", it) }.getOrNull() ?: return@withLock
            for (id in ids) runCatching { manager.updateAppWidget(id, views) }
                .onFailure { Log.w("PrayerWidget", "update failed", it) }
            if (times != null) scheduleNext(context, times, now, ids, s?.zone ?: java.time.ZoneId.systemDefault())
        }

        private fun build(context: Context, t: DayPrayerTimes?, now: LocalDateTime): RemoteViews {
            val v = RemoteViews(context.packageName, R.layout.widget_prayer)
            val open = PendingIntent.getActivity(
                context, 2, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE,
            )
            v.setOnClickPendingIntent(R.id.pw_root, open)
            if (t == null) {
                v.setTextViewText(R.id.pw_label, tr("Prayer times"))
                v.setViewVisibility(R.id.pw_timer, View.GONE)
                v.setTextViewText(R.id.pw_range, tr("Open the app to set your location"))
                v.setViewVisibility(R.id.pw_row, View.GONE)
                v.setViewVisibility(R.id.pw_sun, View.GONE)
                return v
            }
            val w = waqtAt(t, now)
            if (w != null) {
                val target = if (w.current) w.end else w.start
                val left = Duration.between(now, target).toMillis().coerceAtLeast(0)
                v.setViewVisibility(R.id.pw_timer, View.VISIBLE)
                v.setChronometer(R.id.pw_timer, SystemClock.elapsedRealtime() + left, null, true)
                v.setChronometerCountDown(R.id.pw_timer, true)
                v.setTextViewText(R.id.pw_label, if (w.current) tr("{0} ends in", w.prayer.displayName) else tr("{0} starts in", w.prayer.displayName))
                v.setTextViewText(
                    R.id.pw_range,
                    if (w.current) app.amaltracker.i18n.digits("${w.start.format(TIME_AMPM)} –\n${w.end.format(TIME_AMPM)}")
                    else tr("Starts {0} · ends {1}", w.start.format(TIME_AMPM), w.end.format(TIME_AMPM)),
                )
            } else {
                v.setViewVisibility(R.id.pw_timer, View.GONE)
            }
            Prayer.entries.forEachIndexed { i, p ->
                val (ids, end) = COLS[i]
                val (col, name, start) = ids
                val glow = w != null && w.prayer == p
                v.setInt(col, "setBackgroundResource", if (glow) R.drawable.widget_now else 0)
                v.setTextViewText(name, p.displayName)
                v.setTextViewText(start, app.amaltracker.i18n.digits(t.start(p).format(TIME)))
                v.setTextViewText(end, tr("to {0}", t.end(p).format(TIME)))
            }
            v.setTextViewText(R.id.pw_sunrise, tr("Sunrise") + " " + t.sunrise.format(TIME_AMPM))
            v.setTextViewText(R.id.pw_sunset, tr("Sunset") + " " + t.sunset.format(TIME_AMPM))
            v.setContentDescription(
                R.id.pw_root,
                Prayer.entries.joinToString(". ") { "${it.displayName} ${t.start(it).format(TIME_AMPM)}" } +
                    ". " + tr("Sunrise") + " " + t.sunrise.format(TIME_AMPM) + ". " + tr("Sunset") + " " + t.sunset.format(TIME_AMPM),
            )
            return v
        }

        /** Wakes the widget when the next prayer time starts or ends, so the countdown moves on to the next one. */
        private fun scheduleNext(context: Context, t: DayPrayerTimes, now: LocalDateTime, ids: IntArray, zone: java.time.ZoneId) {
            val next = listOf(t.fajr, t.sunrise, t.dhuhr, t.asr, t.maghrib, t.isha, t.nextFajr).sorted().firstOrNull { it > now } ?: return
            val at = next.atZone(zone).toInstant().toEpochMilli() + 1_000
            val intent = Intent(context, PrayerWidget::class.java)
                .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            val pi = PendingIntent.getBroadcast(context, 8, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val am = context.getSystemService(AlarmManager::class.java) ?: return
            if (canExactAlarm(context)) am.setExact(AlarmManager.RTC, at, pi) else am.set(AlarmManager.RTC, at, pi)
        }
    }
}
