package app.amaltracker.ui.onboarding

import app.amaltracker.i18n.tr
import app.amaltracker.i18n.I18n
import app.amaltracker.i18n.Lang
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.amaltracker.domain.AsrMethod
import app.amaltracker.domain.NafsMood
import app.amaltracker.domain.PrayerCalculator
import app.amaltracker.domain.PrayerMethod
import app.amaltracker.domain.SalahProfile
import app.amaltracker.ui.MainViewModel
import app.amaltracker.ui.account.rememberGoogleSignIn
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.amaltracker.ui.amals.fieldColors
import app.amaltracker.ui.common.GlassCard
import app.amaltracker.ui.common.Glyph
import app.amaltracker.ui.common.GlyphIcon
import app.amaltracker.ui.common.PrimaryButton
import app.amaltracker.ui.common.SecondaryButton
import app.amaltracker.ui.common.SectionTitle
import app.amaltracker.ui.common.Segmented
import app.amaltracker.ui.common.SettingRow
import app.amaltracker.ui.nafs.NafsIsland
import app.amaltracker.ui.profile.LocationPicker
import app.amaltracker.ui.profile.Place
import app.amaltracker.ui.theme.AmalColors
import app.amaltracker.ui.common.IconTile
import app.amaltracker.ui.common.Sky
import app.amaltracker.ui.common.SkyScene
import app.amaltracker.ui.theme.AmalRadii
import app.amaltracker.ui.theme.StatusBarIcons
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import java.time.LocalTime
import app.amaltracker.ui.theme.BackdropBox

/**
 * First run: a welcome with Google sign-in (which restores an existing
 * account), then name, salah profile and location for a new one.
 */
@Composable
fun OnboardingScreen(vm: MainViewModel) {
    var step by rememberSaveable { mutableStateOf(0) }
    var name by rememberSaveable { mutableStateOf("") }
    var scale by rememberSaveable { mutableStateOf(SalahProfile.MOSQUE) }
    var place by rememberSaveable(stateSaver = placeSaver) { mutableStateOf<Place?>(null) }
    var busy by rememberSaveable { mutableStateOf(false) }
    val sync by vm.sync.collectAsStateWithLifecycle()
    val signIn = rememberGoogleSignIn(vm) {
        busy = true
        vm.signedIn { restored ->
            busy = false
            // A restored account goes straight to Today; a new one still needs its settings.
            if (!restored) {
                name = name.ifBlank { vm.sync.value.name.orEmpty() }
                step = 1
            }
        }
    }

    BackdropBox {
        if (!I18n.chosen) {
            LanguageStep()
        } else if (step == 0) {
            val sky = remember { Sky.byHour(LocalTime.now().hour) }
            val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            StatusBarIcons(dark = sky.light)
            SkyScene(sky, Modifier.fillMaxWidth().height(top + 430.dp), moon = Offset(312f, 120f), moonR = 22f, mosqueX = 58f, mosqueY = 96f)
            // Fills the screen so the buttons sit at the bottom, but scrolls when the
            // content is taller than the space left by the bars (3-button navigation
            // takes twice the height of the gesture bar), so the last line stays visible.
            BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            val minH = maxHeight
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = minH).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(64.dp))
                NafsIsland(NafsMood.FLOURISHING, Modifier.width(260.dp))
                Spacer(Modifier.height(20.dp))
                Text(tr("Grow your qalb,\none amal at a time."), style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Text(
                    tr("Every salah, every page of Quran, every dhikr grows a leaf on your tree."),
                    style = MaterialTheme.typography.bodyLarge, color = AmalColors.ink2, textAlign = TextAlign.Center,
                )
                // At least 28dp between the words and the button, even on a short screen.
                Spacer(Modifier.height(28.dp))
                Spacer(Modifier.weight(1f))
                PrimaryButton(tr("Get started"), enabled = !busy) { step = 1 }
                Spacer(Modifier.height(8.dp))
                SecondaryButton(if (busy) tr("Restoring…") else tr("Sign in with Google"), enabled = !busy) { signIn() }
                Text(
                    tr("Sign in to keep your amals safe and use them on another phone. You can also start now and sign in later from Profile."),
                    style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            }
        } else {
            StatusBarIcons(dark = !AmalColors.isDark)
            Column(
                Modifier.statusBarsPadding().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(tr("A few things first"), style = MaterialTheme.typography.headlineSmall)
                sync.email?.let {
                    Text(tr("Signed in as {0}", it), style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)
                }
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(30) }, singleLine = true,
                    label = { Text(tr("Your name")) }, modifier = Modifier.fillMaxWidth(), colors = fieldColors(), shape = RoundedCornerShape(AmalRadii.Field),
                )
                SectionTitle(tr("Where do you usually pray?"))
                Segmented(SalahProfile.entries, scale, { if (it == SalahProfile.MOSQUE) tr("Mosque") else tr("Home") }) { scale = it }
                Text(
                    if (scale == SalahProfile.MOSQUE) tr("Graded on jamaat: takbir-e-ula is the best tier.")
                    else tr("Graded on timing: praying early with the sunnah is the best tier. Both scales reach 100%."),
                    style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2,
                )
                SectionTitle(tr("Your location, for prayer times"))
                val p = place
                if (p != null) {
                    GlassCard(padding = 0.dp) {
                        SettingRow(
                            p.name, PrayerCalculator.suggest(p.latitude, p.longitude).first.label,
                            leading = { IconTile(Glyph.Pin, AmalColors.onAccentSoft, AmalColors.accentSoft, 40.dp) },
                            trailing = { Text(tr("Change"), color = AmalColors.accent, style = MaterialTheme.typography.labelMedium) },
                            onClick = { place = null },
                        )
                    }
                } else {
                    LocationPicker { place = it }
                }
                Spacer(Modifier.height(12.dp))
                PrimaryButton(tr("Start"), enabled = name.isNotBlank() && !busy) {
                    busy = true
                    val (m, a) = p?.let { PrayerCalculator.suggest(it.latitude, it.longitude) } ?: (PrayerMethod.MUSLIM_WORLD_LEAGUE to AsrMethod.STANDARD)
                    vm.act { createGuestProfile(name, scale, p?.latitude, p?.longitude, p?.name, m, a, accountId = sync.userId) }
                }
                if (p == null) {
                    Text(
                        tr("You can skip the location and set it later in Profile. Without it there are no prayer times or tier suggestions."),
                        style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2,
                    )
                }
                SecondaryButton(tr("Back")) { step = 0 }
            }
        }
    }
}

/** First of all, before any words: English or Bangla. Changeable later in Profile. */
@Composable
private fun LanguageStep() {
    val context = LocalContext.current
    val sky = remember { Sky.byHour(LocalTime.now().hour) }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    StatusBarIcons(dark = sky.light)
    SkyScene(sky, Modifier.fillMaxWidth().height(top + 430.dp), moon = Offset(312f, 120f), moonR = 22f, mosqueX = 58f, mosqueY = 96f)
    BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        val minH = maxHeight
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = minH).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(64.dp))
            NafsIsland(NafsMood.FLOURISHING, Modifier.width(260.dp))
            Spacer(Modifier.height(20.dp))
            Text("Choose your language", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text("ভাষা বেছে নিন", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(
                "You can change it later in Profile.\nপরে প্রোফাইল থেকে বদলাতে পারবেন।",
                style = MaterialTheme.typography.bodyMedium, color = AmalColors.ink2, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(28.dp))
            Spacer(Modifier.weight(1f))
            PrimaryButton(Lang.BN.label) { I18n.set(context, Lang.BN) }
            Spacer(Modifier.height(8.dp))
            SecondaryButton(Lang.EN.label) { I18n.set(context, Lang.EN) }
        }
    }
}

private val placeSaver = androidx.compose.runtime.saveable.Saver<Place?, List<Any>>(
    save = { it?.let { p -> listOf(p.latitude, p.longitude, p.name) } ?: emptyList() },
    restore = { if (it.size == 3) Place(it[0] as Double, it[1] as Double, it[2] as String) else null },
)
