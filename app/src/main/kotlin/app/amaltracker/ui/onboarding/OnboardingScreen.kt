package app.amaltracker.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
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
import app.amaltracker.ui.theme.Backdrop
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

    BackdropBox(Backdrop.Dawn) {
        if (step == 0) {
            Column(
                Modifier.statusBarsPadding().navigationBarsPadding().padding(24.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(40.dp))
                NafsIsland(NafsMood.FLOURISHING, Modifier.width(260.dp))
                Spacer(Modifier.height(24.dp))
                Text("Grow your qalb,\none amal at a time.", style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Text(
                    "Every salah, every page of Quran, every dhikr grows a leaf on your tree.",
                    style = MaterialTheme.typography.bodyLarge, color = AmalColors.TextSecondary, textAlign = TextAlign.Center,
                )
                Spacer(Modifier.weight(1f))
                PrimaryButton("Get started", enabled = !busy) { step = 1 }
                Spacer(Modifier.height(8.dp))
                SecondaryButton(if (busy) "Restoring…" else "Sign in with Google", enabled = !busy) { signIn() }
                Text(
                    "Sign in to keep your amals safe and use them on another phone. You can also start now and sign in later from Profile.",
                    style = MaterialTheme.typography.bodySmall, color = AmalColors.TextSubtle, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        } else {
            Column(
                Modifier.statusBarsPadding().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("A few things first", style = MaterialTheme.typography.headlineSmall)
                sync.email?.let {
                    Text("Signed in as $it", style = MaterialTheme.typography.bodySmall, color = AmalColors.TextSubtle)
                }
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(30) }, singleLine = true,
                    label = { Text("Your name") }, modifier = Modifier.fillMaxWidth(), colors = fieldColors(), shape = RoundedCornerShape(16.dp),
                )
                SectionTitle("Where do you usually pray?")
                Segmented(SalahProfile.entries, scale, { if (it == SalahProfile.MOSQUE) "Mosque" else "Home" }) { scale = it }
                Text(
                    if (scale == SalahProfile.MOSQUE) "Graded on jamaat: takbir-e-ula is the best tier."
                    else "Graded on timing: praying early with the sunnah is the best tier. Both scales reach 100%.",
                    style = MaterialTheme.typography.bodySmall, color = AmalColors.TextSubtle,
                )
                SectionTitle("Your location, for prayer times")
                val p = place
                if (p != null) {
                    GlassCard(padding = 0.dp) {
                        SettingRow(
                            p.name, PrayerCalculator.suggest(p.latitude, p.longitude).first.label,
                            leading = { GlyphIcon(Glyph.Pin, size = 20.dp, color = AmalColors.GlowText) },
                            trailing = { Text("Change", color = AmalColors.GlowText, style = MaterialTheme.typography.labelMedium) },
                            onClick = { place = null },
                        )
                    }
                } else {
                    LocationPicker { place = it }
                }
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Start", enabled = name.isNotBlank() && !busy) {
                    busy = true
                    val (m, a) = p?.let { PrayerCalculator.suggest(it.latitude, it.longitude) } ?: (PrayerMethod.MUSLIM_WORLD_LEAGUE to AsrMethod.STANDARD)
                    vm.act { createGuestProfile(name, scale, p?.latitude, p?.longitude, p?.name, m, a, accountId = sync.userId) }
                }
                if (p == null) {
                    Text(
                        "You can skip the location and set it later in Profile. Without it there are no prayer times or tier suggestions.",
                        style = MaterialTheme.typography.bodySmall, color = AmalColors.TextSubtle,
                    )
                }
                SecondaryButton("Back") { step = 0 }
            }
        }
    }
}

private val placeSaver = androidx.compose.runtime.saveable.Saver<Place?, List<Any>>(
    save = { it?.let { p -> listOf(p.latitude, p.longitude, p.name) } ?: emptyList() },
    restore = { if (it.size == 3) Place(it[0] as Double, it[1] as Double, it[2] as String) else null },
)
