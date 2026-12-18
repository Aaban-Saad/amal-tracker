package app.amaltracker.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import app.amaltracker.BuildConfig
import app.amaltracker.data.repo.AmalState
import app.amaltracker.data.repo.Snapshot
import app.amaltracker.domain.AsrMethod
import app.amaltracker.domain.Levels
import app.amaltracker.domain.PrayerCalculator
import app.amaltracker.domain.PrayerMethod
import app.amaltracker.domain.SalahProfile
import app.amaltracker.ui.MainViewModel
import app.amaltracker.ui.account.rememberGoogleSignIn
import app.amaltracker.data.sync.SyncStatus
import app.amaltracker.update.UpdateChecker
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.amaltracker.notify.canExactAlarm
import app.amaltracker.notify.canNotify
import app.amaltracker.notify.exactAlarmSettings
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.amaltracker.ui.amals.fieldColors
import app.amaltracker.ui.common.Chip
import app.amaltracker.ui.common.Divider
import app.amaltracker.ui.common.GlassCard
import app.amaltracker.ui.common.Glyph
import app.amaltracker.ui.common.GlyphIcon
import app.amaltracker.ui.common.ScreenHeader
import app.amaltracker.ui.common.SectionTitle
import app.amaltracker.ui.common.Segmented
import app.amaltracker.ui.common.SettingRow
import app.amaltracker.ui.common.Tag
import app.amaltracker.ui.common.ToggleRow
import app.amaltracker.ui.theme.AmalColors
import app.amaltracker.ui.today.TIME_AMPM

@Composable
fun ProfileScreen(s: Snapshot, xp: Long, vm: MainViewModel, onMyAmals: () -> Unit, onExcuses: () -> Unit, onPrayer: () -> Unit) {
    val p = s.profile
    var renaming by remember { mutableStateOf(false) }
    var signingOut by remember { mutableStateOf(false) }
    var unsynced by remember { mutableStateOf(false) }
    val sync by vm.sync.collectAsStateWithLifecycle()
    val update by vm.update.collectAsStateWithLifecycle()
    val uri = LocalUriHandler.current
    val signIn = rememberGoogleSignIn(vm) { vm.signedIn() }

    Column(
        Modifier.statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 120.dp),
    ) {
        Text("Profile", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(vertical = 12.dp))
        GlassCard(onClick = { renaming = true }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(Brush.verticalGradient(listOf(AmalColors.GlowLight, AmalColors.GlowDeep))),
                    contentAlignment = Alignment.Center,
                ) { Text(p.displayName.take(1).uppercase(), style = MaterialTheme.typography.titleLarge, color = AmalColors.OnGlow) }
                Column(Modifier.weight(1f)) {
                    Text(p.displayName, style = MaterialTheme.typography.titleMedium)
                    Text(sync.email ?: "On this phone only", style = MaterialTheme.typography.bodySmall, color = AmalColors.TextSubtle)
                }
                Tag("Level ${Levels.levelFor(xp)}", AmalColors.GoldText)
            }
        }

        SectionTitle("Account")
        GlassCard(padding = 0.dp) {
            if (sync.userId == null) {
                SettingRow(
                    "Sign in with Google", "Back up your amals and use them on another phone.",
                    leading = { Bubble("☁️") }, onClick = signIn,
                )
            } else {
                SettingRow("Sync", syncLine(sync), leading = { Bubble("☁️") }, onClick = { vm.syncNow() })
                Divider()
                SettingRow("Sign out", "Your data stays in your account.", leading = { Bubble("🚪") }, onClick = { signingOut = true })
            }
        }

        SectionTitle("Salah profile")
        Segmented(SalahProfile.entries, s.scale, { if (it == SalahProfile.MOSQUE) "Mosque" else "Home" }) { sc ->
            vm.act { updateProfile { it.copy(salahProfile = sc.name) } }
        }
        Text(
            "Changes how each salah is graded. Your score is always out of your own best day.",
            style = MaterialTheme.typography.bodySmall, color = AmalColors.TextSubtle, modifier = Modifier.padding(top = 8.dp),
        )

        SectionTitle("Settings")
        GlassCard(padding = 0.dp) {
            val tracked = s.amals.count { it.state == AmalState.ACTIVE }
            SettingRow("My amals", "$tracked on your list", leading = { Bubble("📿") }, onClick = onMyAmals)
            Divider()
            SettingRow("Excused days", "Private. Keeps your tree and streaks.", leading = { Bubble("🌙") }, onClick = onExcuses)
            Divider()
            SettingRow(
                "Prayer times",
                p.locationName?.let { "$it · ${PrayerMethod.valueOf(p.prayerMethod).label}" } ?: "Set your location",
                leading = { Bubble("🕌") }, onClick = onPrayer,
            )
        }

        SectionTitle("Reminders")
        Reminders(s)

        SectionTitle("Privacy")
        GlassCard(padding = 0.dp) {
            ToggleRow("Show only my score to groups", "Your groups see your score and tree, not which amals you did.", p.privacy == "score_only") { on ->
                vm.act { updateProfile { it.copy(privacy = if (on) "score_only" else "details") } }
            }
        }
        update?.let { u ->
            SectionTitle("Update")
            GlassCard(padding = 0.dp) {
                SettingRow(
                    "A new version is ready", "Download it, then open the file to install over this one. Your data stays.",
                    leading = { Bubble("⬇️") }, onClick = { uri.openUri(u.downloadUrl) },
                )
            }
        }
        Text(
            "Version ${BuildConfig.VERSION_NAME}" + when {
                !UpdateChecker.enabled -> " · local build"
                update == null -> ""
                else -> " · update available"
            } + (BuildConfig.GIT_SHA.take(7).takeIf { it.isNotEmpty() }?.let { " · $it" } ?: ""),
            style = MaterialTheme.typography.bodySmall, color = AmalColors.TextFaint, modifier = Modifier.padding(top = 20.dp),
        )
    }

    if (signingOut) {
        AlertDialog(
            onDismissRequest = { signingOut = false },
            containerColor = AmalColors.NightRaised,
            title = { Text("Sign out?") },
            text = { Text("Your amals stay in your account. This phone's copy is removed until you sign in again.") },
            confirmButton = {
                TextButton(onClick = { signingOut = false; vm.signOut(force = false) { unsynced = true } }) { Text("Sign out") }
            },
            dismissButton = { TextButton(onClick = { signingOut = false }) { Text("Cancel") } },
        )
    }
    if (unsynced) {
        AlertDialog(
            onDismissRequest = { unsynced = false },
            containerColor = AmalColors.NightRaised,
            title = { Text("Changes not uploaded") },
            text = { Text("${sync.pending} changes haven't reached your account yet, maybe because you're offline. Signing out now deletes them.") },
            confirmButton = {
                TextButton(onClick = { unsynced = false; vm.signOut(force = true) {} }) { Text("Sign out anyway", color = AmalColors.Error) }
            },
            dismissButton = { TextButton(onClick = { unsynced = false }) { Text("Keep me signed in") } },
        )
    }

    if (renaming) {
        var name by remember { mutableStateOf(p.displayName) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            containerColor = AmalColors.NightRaised,
            title = { Text("Your name") },
            text = {
                OutlinedTextField(name, { name = it.take(30) }, singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(16.dp))
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    val n = name.trim()
                    vm.act { updateProfile { it.copy(displayName = n) } }
                    renaming = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancel") } },
        )
    }
}

/** Permission state for reminders, and how to keep battery savers from holding them back. */
@Composable
private fun Reminders(s: Snapshot) {
    val context = LocalContext.current
    var resumed by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { resumed++; onPauseOrDispose {} }
    val notify = remember(resumed) { canNotify(context) }
    val exact = remember(resumed) { canExactAlarm(context) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { resumed++ }
    val appSettings = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
    val count = s.amals.count { it.state == AmalState.ACTIVE && it.user?.reminder != null }
    GlassCard(padding = 0.dp) {
        SettingRow(
            "Notifications", if (notify) "On · $count ${if (count == 1) "amal has" else "amals have"} a reminder. Set them in My amals." else "Off. Tap to allow, or reminders stay silent.",
            leading = { Bubble("🔔") },
            onClick = {
                if (!notify && Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                else context.startActivity(appSettings)
            },
        )
        Divider()
        SettingRow(
            "Exact alarms", if (exact) "Allowed. Reminders come on the minute." else "Not allowed. Reminders may come some minutes late. Tap to allow.",
            leading = { Bubble("⏰") }, onClick = { context.startActivity(exactAlarmSettings(context)) },
        )
        Divider()
        SettingRow(
            "Battery saver",
            "Some phones (Realme, Xiaomi, Oppo, Samsung) pause apps to save battery. In App info, open Battery and choose Unrestricted or allow background activity.",
            leading = { Bubble("🔋") }, onClick = { context.startActivity(appSettings) },
        )
    }
}

private fun syncLine(s: SyncStatus): String = when {
    s.running -> "Syncing…"
    s.error != null -> "Couldn't sync: ${s.error.take(80)}. Tap to retry."
    s.pending > 0 -> "${s.pending} changes waiting to upload"
    s.lastSync != null -> "Up to date · " + DateUtils.getRelativeTimeSpanString(s.lastSync)
    else -> "Tap to sync now"
}

@Composable
private fun Bubble(emoji: String) {
    Box(Modifier.size(36.dp).clip(CircleShape).background(AmalColors.GlassFillStrong), contentAlignment = Alignment.Center) {
        Text(emoji)
    }
}

/** Location, calculation method, Asr method and Hijri offset. */
@Composable
fun PrayerSettingsScreen(s: Snapshot, vm: MainViewModel, onBack: () -> Unit) {
    val p = s.profile
    var changingPlace by remember { mutableStateOf(p.latitude == null) }
    Column {
        ScreenHeader("Prayer times", onBack = onBack)
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 32.dp),
        ) {
            SectionTitle("Location")
            GlassCard(padding = 0.dp) {
                SettingRow(
                    p.locationName ?: "Not set",
                    if (p.latitude != null) "Prayer times are worked out on the phone, offline." else "Needed for prayer times and salah tier suggestions.",
                    leading = { GlyphIcon(Glyph.Pin, size = 20.dp, color = AmalColors.TextMuted) },
                    trailing = { Text(if (changingPlace) "" else "Change", color = AmalColors.GlowText, style = MaterialTheme.typography.labelMedium) },
                    onClick = { changingPlace = !changingPlace },
                )
            }
            if (changingPlace) {
                Spacer(Modifier.height(10.dp))
                LocationPicker { place ->
                    val (m, a) = PrayerCalculator.suggest(place.latitude, place.longitude)
                    vm.act("Location set. Suggested method: ${m.label}") {
                        updateProfile { it.copy(latitude = place.latitude, longitude = place.longitude, locationName = place.name, prayerMethod = m.name, asrMethod = a.name) }
                    }
                    changingPlace = false
                }
            }

            s.prayers?.let { calc ->
                val t = calc.times(s.today())
                SectionTitle("Today")
                GlassCard {
                    listOf("Fajr" to t.fajr, "Sunrise" to t.sunrise, "Dhuhr" to t.dhuhr, "Asr" to t.asr, "Maghrib" to t.maghrib, "Isha" to t.isha).forEach { (n, time) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Text(n, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(time.format(TIME_AMPM), style = MaterialTheme.typography.bodyMedium, color = AmalColors.TextSecondary)
                        }
                    }
                }
            }

            SectionTitle("Calculation method")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PrayerMethod.entries.forEach { m ->
                    Chip(m.label, p.prayerMethod == m.name) { vm.act { updateProfile { it.copy(prayerMethod = m.name) } } }
                }
            }
            SectionTitle("Asr")
            Segmented(AsrMethod.entries, AsrMethod.valueOf(p.asrMethod), { if (it == AsrMethod.HANAFI) "Hanafi" else "Standard" }) { a ->
                vm.act { updateProfile { it.copy(asrMethod = a.name) } }
            }

            SectionTitle("Hijri date")
            Segmented(listOf(-1, 0, 1), p.hijriOffset, { if (it == 0) "As calculated" else if (it < 0) "1 day earlier" else "1 day later" }) { o ->
                vm.act { updateProfile { it.copy(hijriOffset = o) } }
            }
            Text(
                "Today is ${s.engine.hijri(s.today()) ?: "unknown"}. Shift it to match the moon sighting where you live.",
                style = MaterialTheme.typography.bodySmall, color = AmalColors.TextSubtle, modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}
