package app.amaltracker.notify

import app.amaltracker.i18n.tr
import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.amaltracker.MainActivity
import app.amaltracker.R
import app.amaltracker.data.repo.AmalInfo
import app.amaltracker.data.repo.AmalRepository
import app.amaltracker.data.repo.AmalState
import app.amaltracker.data.repo.Snapshot
import app.amaltracker.data.repo.toDomain
import app.amaltracker.domain.Reminder
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

/** Android 13+ needs the person's yes to show notifications. */
fun canNotify(c: Context) = Build.VERSION.SDK_INT < 33 ||
    ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

/** Android 12+ needs a special permission for alarms at the exact minute. */
fun canExactAlarm(c: Context) = Build.VERSION.SDK_INT < 31 || c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

fun exactAlarmSettings(c: Context) = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${c.packageName}"))

/** One reminder that fires at [at] for [amal]. */
data class DueReminder(val amal: AmalInfo, val reminder: Reminder, val at: LocalDateTime)

/**
 * Reminders that still matter on the current or next amal day: the amal is on
 * the list and due, not excused, and not done yet.
 */
fun upcomingReminders(s: Snapshot): List<DueReminder> {
    val today = s.today()
    val calc = s.calc
    val out = ArrayList<DueReminder>()
    for (date in listOf(today, today.plusDays(1))) {
        val excusedDay = calc.isExcusedDay(date)
        for (a in s.amals) {
            if (a.state != AmalState.ACTIVE) continue
            val rem = Reminder.parse(a.user?.reminder) ?: continue
            val r = a.tracked.rulesOn(date) ?: continue
            val due = if (r.recurrence.isQuota) s.engine.quotaOpenOn(r.recurrence, date) else s.engine.isDueOn(r.recurrence, date)
            if (!due || (a.replacement && !excusedDay) || (r.required && calc.isExcused(a.tracked, date))) continue
            val log = s.log(a.id, s.engine.periodKey(r.recurrence, date))?.takeIf { !it.deleted }
            if (log?.tier != null || (log != null && calc.fraction(a.tracked, r, log.toDomain()) >= 1.0)) continue
            val at = rem.fireAt(date) { d -> runCatching { s.prayers?.times(d) }.getOrNull() } ?: continue
            out += DueReminder(a, rem, at)
        }
    }
    return out
}

/**
 * Keeps one alarm set: the next reminder, or a check a day ahead when none is
 * near. Each firing shows what is due and sets the next one, so no list of
 * alarms needs cancelling when amals change.
 */
@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repo: AmalRepository,
) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    private fun pending(at: LocalDateTime?): PendingIntent = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, ReminderReceiver::class.java).setAction(ACTION_FIRE).putExtra(EXTRA_AT, at?.toString()),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    suspend fun reschedule(s: Snapshot? = null) {
        val snap = s ?: repo.load() ?: return alarms.cancel(pending(null))
        val now = snap.now()
        val next = upcomingReminders(snap).filter { it.at > now }.minOfOrNull { it.at }
        val fireAt = next ?: now.plusDays(1)
        val millis = fireAt.atZone(snap.zone).toInstant().toEpochMilli()
        val pi = pending(next)
        if (next != null && canExactAlarm(context)) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
    }

    /** Shows every reminder set for [at], the time the alarm was set for (it may arrive late). */
    suspend fun fire(at: LocalDateTime) {
        val s = repo.load() ?: return
        val due = upcomingReminders(s).filter { it.at == at }
        if (due.isEmpty() || !canNotify(context)) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, tr("Amal reminders"), NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        for (d in due) {
            val text = when (val r = d.reminder) {
                is Reminder.AroundPrayer -> r.describe()
                is Reminder.At -> tr("Tap to log it")
            }
            nm.notify(
                d.amal.id.hashCode(),
                NotificationCompat.Builder(context, CHANNEL)
                    .setSmallIcon(R.drawable.ic_notify)
                    .setContentTitle("${d.amal.icon} ${d.amal.name}".trim())
                    .setContentText(text)
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .build(),
            )
        }
    }

    companion object {
        const val ACTION_FIRE = "app.amaltracker.REMINDER"
        const val EXTRA_AT = "at"
        const val CHANNEL = "reminders"
    }
}

/** Fires reminders, and sets the next alarm after a reboot, a clock change or an app update. */
@AndroidEntryPoint
class ReminderReceiver : BroadcastReceiver() {
    @Inject lateinit var scheduler: ReminderScheduler

    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                if (intent.action == ReminderScheduler.ACTION_FIRE) {
                    intent.getStringExtra(ReminderScheduler.EXTRA_AT)?.let { scheduler.fire(LocalDateTime.parse(it)) }
                }
                scheduler.reschedule()
                TodayWidget.refresh(context)
                PrayerWidget.refresh(context)
            } finally {
                result.finish()
            }
        }
    }
}
