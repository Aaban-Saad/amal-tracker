package app.amaltracker.ui.amals

import app.amaltracker.i18n.tr
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.amaltracker.domain.Prayer
import app.amaltracker.notify.canExactAlarm
import app.amaltracker.notify.canNotify
import app.amaltracker.notify.exactAlarmSettings
import app.amaltracker.domain.Reminder
import app.amaltracker.ui.common.Chip
import app.amaltracker.ui.common.GlassCard
import app.amaltracker.ui.common.Segmented
import app.amaltracker.ui.common.SettingRow
import app.amaltracker.ui.common.Stepper
import app.amaltracker.ui.theme.AmalColors
import java.time.LocalTime

private enum class Mode(val label: String) { OFF("Off"), TIME("At a time"), PRAYER("Around a prayer") }

/** Off, a clock time, or minutes before or after a prayer. Asks for the notification permission when one is set. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderPicker(value: Reminder?, hasPrayerTimes: Boolean, defaultPrayer: Prayer?, onChange: (Reminder?) -> Unit) {
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    fun set(r: Reminder?) {
        if (r != null && !canNotify(context) && Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        onChange(r)
    }
    var picking by remember { mutableStateOf(false) }
    val mode = when (value) { null -> Mode.OFF; is Reminder.At -> Mode.TIME; is Reminder.AroundPrayer -> Mode.PRAYER }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Segmented(Mode.entries, mode, { tr(it.label) }) { m ->
            when (m) {
                Mode.OFF -> set(null)
                Mode.TIME -> if (mode != Mode.TIME) picking = true
                Mode.PRAYER -> if (mode != Mode.PRAYER) set(Reminder.AroundPrayer(defaultPrayer ?: Prayer.FAJR, if (defaultPrayer != null) 0 else 15))
            }
        }
        when (value) {
            is Reminder.At -> GlassCard(padding = 0.dp) {
                SettingRow(tr("Remind me at {0}", value.describe()), tr("Every day it is due. Tap to change."), onClick = { picking = true })
            }
            is Reminder.AroundPrayer -> {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Prayer.entries.forEach { p -> Chip(p.displayName, value.prayer == p) { set(value.copy(prayer = p)) } }
                }
                Segmented(listOf(-1, 1), if (value.minutes < 0) -1 else 1, { if (it < 0) tr("Before") else tr("After") }) { sign ->
                    set(value.copy(minutes = sign * kotlin.math.abs(value.minutes)))
                }
                Stepper(tr("Minutes"), kotlin.math.abs(value.minutes), 0, 180, step = 5) { m ->
                    set(value.copy(minutes = if (value.minutes < 0) -m else m))
                }
                Text(
                    if (hasPrayerTimes) value.describe() else tr("Set your location under Prayer times, or this reminder can't be timed."),
                    style = MaterialTheme.typography.bodySmall, color = if (hasPrayerTimes) AmalColors.ink2 else AmalColors.error,
                )
            }
            null -> {}
        }
        if (value != null && !canExactAlarm(context)) {
            GlassCard(padding = 0.dp) {
                SettingRow(
                    tr("Allow exact alarms"), tr("Without it, Android may deliver reminders some minutes late."),
                    onClick = { context.startActivity(exactAlarmSettings(context)) },
                )
            }
        }
    }

    if (picking) {
        val start = (value as? Reminder.At)?.time ?: LocalTime.of(7, 0)
        val state = rememberTimePickerState(start.hour, start.minute, is24Hour = false)
        AlertDialog(
            onDismissRequest = { picking = false },
            containerColor = AmalColors.surface,
            text = {
                TimePicker(
                    state,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = AmalColors.surface2,
                        selectorColor = AmalColors.accent,
                        timeSelectorSelectedContainerColor = AmalColors.accent.copy(alpha = 0.25f),
                        periodSelectorSelectedContainerColor = AmalColors.accent.copy(alpha = 0.25f),
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = { set(Reminder.At(LocalTime.of(state.hour, state.minute))); picking = false }) { Text(tr("Set")) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(tr("Cancel")) } },
        )
    }
}
