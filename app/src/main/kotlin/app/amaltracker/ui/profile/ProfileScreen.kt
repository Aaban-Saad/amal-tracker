package app.amaltracker.ui.profile

import app.amaltracker.i18n.trRaw
import app.amaltracker.i18n.I18n
import app.amaltracker.i18n.Lang
import app.amaltracker.i18n.tr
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import app.amaltracker.ui.common.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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
import app.amaltracker.notify.TodayWidget
import app.amaltracker.notify.PrayerWidget
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.amaltracker.ui.amals.fieldColors
import app.amaltracker.ui.common.Avatar
import app.amaltracker.ui.common.Chip
import app.amaltracker.ui.common.IconTile
import app.amaltracker.ui.common.Sky
import app.amaltracker.ui.common.SkyColumn
import app.amaltracker.ui.common.SkyHeader
import app.amaltracker.ui.common.Tone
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
import app.amaltracker.ui.theme.AmalPalette
import app.amaltracker.ui.theme.AmalRadii
import app.amaltracker.ui.theme.AmalSpacing
import app.amaltracker.ui.theme.AmalThemes
import app.amaltracker.ui.theme.ThemeState
import app.amaltracker.ui.theme.boxShadow
import app.amaltracker.ui.theme.glass
import app.amaltracker.ui.theme.glassSelected
import app.amaltracker.ui.theme.press
import app.amaltracker.ui.today.TIME_AMPM

@Composable
fun ProfileScreen(s: Snapshot, xp: Long, vm: MainViewModel, sky: Sky, onMyAmals: () -> Unit, onExcuses: () -> Unit, onPrayer: () -> Unit) {
    val p = s.profile
    var renaming by remember { mutableStateOf(false) }
    var signingOut by remember { mutableStateOf(false) }
    var unsynced by remember { mutableStateOf(false) }
    val sync by vm.sync.collectAsStateWithLifecycle()
    val update by vm.update.collectAsStateWithLifecycle()
    val uri = LocalUriHandler.current
    val signIn = rememberGoogleSignIn(vm) { vm.signedIn() }

    SkyColumn(sky, 138.dp) {
        SkyHeader(sky, tr("Profile"), tr("Your account and settings"))
        Column(Modifier.padding(horizontal = AmalSpacing.screen)) {
            GlassCard(onClick = { renaming = true }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.boxShadow(AmalColors.glow, 18.dp, 28.dp, offsetY = 6.dp)) { Avatar(p.displayName, 56.dp, highlight = true) }
                    Column(Modifier.weight(1f)) {
                        Text(p.displayName, style = MaterialTheme.typography.titleMedium)
                        Text(sync.email ?: tr("On this phone only"), style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2, maxLines = 1)
                    }
                    Tag(tr("Level {0}", Levels.levelFor(xp)), Tone.Warm, glyph = Glyph.Star)
                }
            }

            SectionTitle(tr("Appearance"), trailing = tr(AmalColors.name))
            ThemePicker()

            SectionTitle(tr("Language"))
            val langContext = LocalContext.current
            Segmented(Lang.entries, I18n.lang, { it.label }) { l ->
                I18n.set(langContext, l)
                // The widget speaks the same language.
                val app = langContext.applicationContext
                CoroutineScope(Dispatchers.Default).launch { TodayWidget.refresh(app); PrayerWidget.refresh(app) }
            }

            SectionTitle(tr("Account"))
            GlassCard(padding = 0.dp) {
                if (sync.userId == null) {
                    SettingRow(
                        tr("Sign in with Google"), tr("Back up your amals and use them on another phone."),
                        leading = { Bubble(Glyph.Cloud) }, onClick = signIn,
                    )
                } else {
                    SettingRow(tr("Sync"), syncLine(sync), leading = { Bubble(Glyph.Cloud) }, onClick = { vm.syncNow() })
                    Divider()
                    SettingRow(tr("Sign out"), tr("Your data stays in your account."), leading = { Bubble(Glyph.Logout) }, onClick = { signingOut = true })
                }
            }

            SectionTitle(tr("Salah profile"))
            Segmented(SalahProfile.entries, s.scale, { if (it == SalahProfile.MOSQUE) tr("Mosque") else tr("Home") }) { sc ->
                vm.act { updateProfile { it.copy(salahProfile = sc.name) } }
            }
            Text(
                tr("Changes how each salah is graded. Your score is always out of your own best day."),
                style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2, modifier = Modifier.padding(top = 8.dp),
            )

            SectionTitle(tr("Settings"))
            GlassCard(padding = 0.dp) {
                val tracked = s.amals.count { it.state == AmalState.ACTIVE }
                SettingRow(tr("My amals"), tr("{0} on your list", tracked), leading = { Bubble(Glyph.List) }, onClick = onMyAmals)
                Divider()
                SettingRow(tr("Excused days"), tr("Private. Keeps your tree and streaks."), leading = { Bubble(Glyph.Moon) }, onClick = onExcuses)
                Divider()
                SettingRow(
                    tr("Prayer times"),
                    p.locationName?.let { "$it · ${PrayerMethod.valueOf(p.prayerMethod).label}" } ?: tr("Set your location"),
                    leading = { Bubble(Glyph.Mosque) }, onClick = onPrayer,
                )
            }

            SectionTitle(tr("Reminders"))
            Reminders(s)

            SectionTitle(tr("Privacy"))
            GlassCard(padding = 0.dp) {
                ToggleRow(tr("Show only my score to groups"), tr("Your groups see your score and tree, not which amals you did."), p.privacy == "score_only") { on ->
                    vm.act { updateProfile { it.copy(privacy = if (on) "score_only" else "details") } }
                }
            }
            update?.let { u ->
                SectionTitle(tr("Update"))
                GlassCard(padding = 0.dp) {
                    SettingRow(
                        tr("A new version is ready"), tr("Download it, then open the file to install over this one. Your data stays."),
                        leading = { Bubble(Glyph.Download, highlight = true) }, onClick = { uri.openUri(u.downloadUrl) },
                    )
                }
            }
            // Version and commit stay in Latin digits in any language, as on GitHub.
            androidx.compose.material3.Text(
                trRaw("Version {0}", BuildConfig.VERSION_NAME) + when {
                    !UpdateChecker.enabled -> tr(" · local build")
                    update == null -> ""
                    else -> tr(" · update available")
                } + (BuildConfig.GIT_SHA.take(7).takeIf { it.isNotEmpty() }?.let { " · $it" } ?: ""),
                style = MaterialTheme.typography.bodySmall, color = AmalColors.ink3, modifier = Modifier.padding(top = 20.dp),
            )
        }
    }

    if (signingOut) {
        AlertDialog(
            onDismissRequest = { signingOut = false },
            containerColor = AmalColors.surface,
            shape = RoundedCornerShape(AmalRadii.Sheet),
            title = { Text(tr("Sign out?")) },
            text = { Text(tr("Your amals stay in your account. This phone's copy is removed until you sign in again.")) },
            confirmButton = {
                TextButton(onClick = { signingOut = false; vm.signOut(force = false) { unsynced = true } }) { Text(tr("Sign out")) }
            },
            dismissButton = { TextButton(onClick = { signingOut = false }) { Text(tr("Cancel")) } },
        )
    }
    if (unsynced) {
        AlertDialog(
            onDismissRequest = { unsynced = false },
            containerColor = AmalColors.surface,
            shape = RoundedCornerShape(AmalRadii.Sheet),
            title = { Text(tr("Changes not uploaded")) },
            text = { Text(tr("{0} changes haven't reached your account yet, maybe because you're offline. Signing out now deletes them.", sync.pending)) },
            confirmButton = {
                TextButton(onClick = { unsynced = false; vm.signOut(force = true) {} }) { Text(tr("Sign out anyway"), color = AmalColors.error) }
            },
            dismissButton = { TextButton(onClick = { unsynced = false }) { Text(tr("Keep me signed in")) } },
        )
    }

    if (renaming) {
        var name by remember { mutableStateOf(p.displayName) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            containerColor = AmalColors.surface,
            shape = RoundedCornerShape(AmalRadii.Sheet),
            title = { Text(tr("Your name")) },
            text = {
                OutlinedTextField(name, { name = it.take(30) }, singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(AmalRadii.Field))
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    val n = name.trim()
                    vm.act { updateProfile { it.copy(displayName = n) } }
                    renaming = false
                }) { Text(tr("Save")) }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text(tr("Cancel")) } },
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
            tr("Notifications"), if (notify) tr(if (count == 1) "On · 1 amal has a reminder. Set them in My amals." else "On · {0} amals have a reminder. Set them in My amals.", count) else tr("Off. Tap to allow, or reminders stay silent."),
            leading = { Bubble(Glyph.Bell) },
            onClick = {
                if (!notify && Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                else context.startActivity(appSettings)
            },
        )
        Divider()
        SettingRow(
            tr("Exact alarms"), if (exact) tr("Allowed. Reminders come on the minute.") else tr("Not allowed. Reminders may come some minutes late. Tap to allow."),
            leading = { Bubble(Glyph.Clock) }, onClick = { context.startActivity(exactAlarmSettings(context)) },
        )
        Divider()
        SettingRow(
            tr("Battery saver"),
            tr("Some phones (Realme, Xiaomi, Oppo, Samsung) pause apps to save battery. In App info, open Battery and choose Unrestricted or allow background activity."),
            leading = { Bubble(Glyph.Battery) }, onClick = { context.startActivity(appSettings) },
        )
    }
}

/** "5 min ago", in the app's language. */
private fun ago(ms: Long): String {
    val min = ((System.currentTimeMillis() - ms) / 60_000).coerceAtLeast(0)
    return when {
        min < 1 -> tr("just now")
        min < 60 -> tr("{0} min ago", min)
        min < 60 * 24 -> if (min / 60 == 1L) tr("1 hour ago") else tr("{0} hours ago", min / 60)
        min / (60 * 24) == 1L -> tr("1 day ago")
        else -> tr("{0} days ago", min / (60 * 24))
    }
}

private fun syncLine(s: SyncStatus): String = when {
    s.running -> tr("Syncing…")
    s.error != null -> tr("Couldn't sync: {0}. Tap to retry.", s.error.take(80))
    s.pending > 0 -> tr("{0} changes waiting to upload", s.pending)
    s.lastSync != null -> tr("Up to date · ") + ago(s.lastSync)
    else -> tr("Tap to sync now")
}

@Composable
private fun Bubble(glyph: Glyph, highlight: Boolean = false) =
    if (highlight) IconTile(glyph, AmalColors.onAccentSoft, AmalColors.accentSoft, 40.dp) else IconTile(glyph, AmalColors.ink, AmalColors.surface2, 40.dp)

/** The four themes from the template, each as a small preview of its night sky. */
@Composable
private fun ThemePicker() {
    val context = LocalContext.current
    val current = AmalColors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AmalThemes.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { t ->
                    val on = t.key == current.key
                    Column(
                        Modifier.weight(1f)
                            .then(if (on) Modifier.glassSelected(RoundedCornerShape(AmalRadii.Row)) else Modifier.glass(RoundedCornerShape(AmalRadii.Row)))
                            .press(label = tr("{0} theme", tr(t.name)), role = Role.RadioButton, scale = 0.97f) {
                                ThemeState.set(context, t)
                                // The widget follows the theme too.
                                val app = context.applicationContext
                                CoroutineScope(Dispatchers.Default).launch { TodayWidget.refresh(app); PrayerWidget.refresh(app) }
                            }
                            .semantics { selected = on }
                            .padding(8.dp),
                    ) {
                        ThemeSwatch(t)
                        Row(Modifier.padding(start = 4.dp, top = 8.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(tr(t.name), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            if (on) GlyphIcon(Glyph.Check, size = 18.dp, color = AmalColors.accent, stroke = 2.6f)
                        }
                        Text(
                            tr(t.note), style = MaterialTheme.typography.labelSmall, color = AmalColors.ink2,
                            modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 2.dp), minLines = 2, maxLines = 2,
                        )
                    }
                }
            }
        }
    }
}

/** A tiny scene in [t]'s own colours: its sky, a crescent, a glass card and an accent pill. */
@Composable
private fun ThemeSwatch(t: AmalPalette) {
    Box(
        Modifier.fillMaxWidth().height(78.dp).clip(RoundedCornerShape(AmalRadii.Tile))
            .background(Brush.linearGradient(listOf(t.bg2, t.bg)))
            .background(Brush.radialGradient(listOf(t.bgGlow, Color.Transparent), center = Offset(260f, 0f), radius = 260f)),
    ) {
        Box(Modifier.padding(start = 10.dp, top = 10.dp).size(14.dp).clip(CircleShape).background(t.warm))
        Box(Modifier.padding(start = 15.dp, top = 7.dp).size(13.dp).clip(CircleShape).background(t.bg2))
        Column(
            Modifier.align(Alignment.BottomStart).padding(8.dp).fillMaxWidth()
                .clip(RoundedCornerShape(10.dp)).background(t.glass).padding(horizontal = 8.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(Modifier.fillMaxWidth(0.6f).height(5.dp).clip(CircleShape).background(t.ink.copy(alpha = 0.8f)))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.width(30.dp).height(8.dp).clip(CircleShape).background(Brush.horizontalGradient(listOf(t.accent, t.accent2))))
                Box(Modifier.size(8.dp).clip(CircleShape).background(t.rest))
                Box(Modifier.size(8.dp).clip(CircleShape).background(t.warm))
            }
        }
    }
}

/** Location, calculation method, Asr method and Hijri offset. */
@Composable
fun PrayerSettingsScreen(s: Snapshot, vm: MainViewModel, onBack: () -> Unit, onQibla: () -> Unit) {
    val p = s.profile
    var changingPlace by remember { mutableStateOf(p.latitude == null) }
    Column {
        ScreenHeader(tr("Prayer times"), onBack = onBack)
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = AmalSpacing.screen).padding(bottom = 32.dp),
        ) {
            SectionTitle(tr("Location"))
            GlassCard(padding = 0.dp) {
                SettingRow(
                    p.locationName ?: tr("Not set"),
                    if (p.latitude != null) tr("Prayer times are worked out on the phone, offline.") else tr("Needed for prayer times and salah tier suggestions."),
                    leading = { Bubble(Glyph.Pin, highlight = true) },
                    trailing = { Text(if (changingPlace) "" else tr("Change"), color = AmalColors.accent, style = MaterialTheme.typography.labelMedium) },
                    onClick = { changingPlace = !changingPlace },
                )
            }
            if (changingPlace) {
                Spacer(Modifier.height(10.dp))
                LocationPicker { place ->
                    val (m, a) = PrayerCalculator.suggest(place.latitude, place.longitude)
                    vm.act(tr("Location set. Suggested method: {0}", m.label)) {
                        updateProfile { it.copy(latitude = place.latitude, longitude = place.longitude, locationName = place.name, prayerMethod = m.name, asrMethod = a.name) }
                    }
                    changingPlace = false
                }
            }

            if (p.latitude != null && p.longitude != null) {
                Spacer(Modifier.height(10.dp))
                GlassCard(padding = 0.dp) {
                    val b = app.amaltracker.domain.Qibla.bearing(p.latitude, p.longitude)
                    SettingRow(
                        tr("Qibla"), tr("{0}° from north ({1}). Open the compass.", b.roundToInt(), app.amaltracker.domain.Qibla.point(b)),
                        leading = { Bubble(Glyph.Compass) }, onClick = onQibla,
                    )
                }
            }

            s.prayers?.let { calc ->
                val t = calc.times(s.today())
                SectionTitle(tr("Today"))
                GlassCard {
                    listOf(tr("Fajr") to t.fajr, tr("Sunrise") to t.sunrise, tr("Dhuhr") to t.dhuhr, tr("Asr") to t.asr, tr("Maghrib") to t.maghrib, tr("Isha") to t.isha).forEachIndexed { i, (n, time) ->
                        if (i > 0) Divider()
                        Row(Modifier.fillMaxWidth().padding(vertical = 9.dp)) {
                            Text(n, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Text(time.format(TIME_AMPM), style = MaterialTheme.typography.bodyLarge, color = AmalColors.ink2)
                        }
                    }
                }
            }

            SectionTitle(tr("Calculation method"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PrayerMethod.entries.forEach { m ->
                    Chip(m.label, p.prayerMethod == m.name) { vm.act { updateProfile { it.copy(prayerMethod = m.name) } } }
                }
            }
            SectionTitle(tr("Asr"))
            Segmented(AsrMethod.entries, AsrMethod.valueOf(p.asrMethod), { if (it == AsrMethod.HANAFI) tr("Hanafi") else tr("Standard") }) { a ->
                vm.act { updateProfile { it.copy(asrMethod = a.name) } }
            }

            SectionTitle(tr("Hijri date"))
            Segmented(listOf(-1, 0, 1), p.hijriOffset, { if (it == 0) tr("As calculated") else if (it < 0) tr("1 day earlier") else tr("1 day later") }) { o ->
                vm.act { updateProfile { it.copy(hijriOffset = o) } }
            }
            Text(
                tr("Today is {0}. Shift it to match the moon sighting where you live.", s.engine.hijri(s.today()) ?: tr("unknown")),
                style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2, modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}
