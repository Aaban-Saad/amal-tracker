package app.amaltracker.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.amaltracker.data.remote.SupabaseConfig
import app.amaltracker.domain.NafsMood
import app.amaltracker.ui.nafs.NafsIsland
import app.amaltracker.ui.theme.AmalColors
import app.amaltracker.ui.theme.AmalSpacing
import app.amaltracker.ui.theme.AmalTheme
import app.amaltracker.ui.theme.Backdrop
import app.amaltracker.ui.theme.BackdropBox
import app.amaltracker.ui.theme.PillShape
import app.amaltracker.ui.theme.glass
import app.amaltracker.ui.theme.glassSelected
import app.amaltracker.ui.theme.glow
import app.amaltracker.ui.theme.orbBrush

/**
 * M0 placeholder home. It exists to show the theme tokens on a real phone:
 * backdrop, glass, glow, the nafs moods and the floating pill nav. The real
 * Today screen replaces it in M1.
 */
@Composable
fun HomeScreen() {
    var mood by rememberSaveable { mutableStateOf(NafsMood.FLOURISHING) }
    var tab by rememberSaveable { mutableStateOf(0) }

    BackdropBox(Backdrop.Today) {
        Column(
            Modifier
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 120.dp),
        ) {
            Column(Modifier.padding(horizontal = AmalSpacing.screen, vertical = AmalSpacing.md)) {
                Text("Assalamu alaikum", style = MaterialTheme.typography.bodyMedium, color = AmalColors.TextSubtle)
                Text("Your nafs today", style = MaterialTheme.typography.headlineSmall)
            }

            NafsIsland(
                mood = mood,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(260.dp),
            )

            Text(
                mood.name.lowercase().replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                "Tap a mood to preview the tree",
                style = MaterialTheme.typography.bodyMedium,
                color = AmalColors.TextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = AmalSpacing.screen, vertical = AmalSpacing.lg),
                horizontalArrangement = Arrangement.spacedBy(AmalSpacing.sm),
            ) {
                NafsMood.entries.forEach { m -> Chip(m.name.lowercase().replaceFirstChar { it.uppercase() }, m == mood) { mood = m } }
            }

            Column(
                Modifier.padding(horizontal = AmalSpacing.screen),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SampleRow("Fajr", "Takbir-e-ula in jamaat", done = true)
                SampleRow("Morning azkar", "Before sunrise", done = false)
                StatusCard()
            }
        }

        PillNav(
            selected = tab,
            onSelect = { tab = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = AmalSpacing.screen, vertical = AmalSpacing.navInset),
        )
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    val m = Modifier
        .heightIn(min = 38.dp)
        .clip(PillShape)
        .then(
            if (selected) Modifier.background(AmalColors.Glow.copy(alpha = 0.2f)).border(1.dp, AmalColors.Glow.copy(alpha = 0.6f), PillShape)
            else Modifier.glass(PillShape),
        )
        .clickable(onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 8.dp)
    Box(m, contentAlignment = Alignment.Center) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) AmalColors.TextPrimary else AmalColors.TextSecondary)
    }
}

@Composable
private fun SampleRow(title: String, subtitle: String, done: Boolean) {
    var ticked by rememberSaveable(title) { mutableStateOf(done) }
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (ticked) Modifier.glassSelected() else Modifier.glass())
            .clickable { ticked = !ticked }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AmalColors.TextSubtle)
        }
        TickOrb(ticked)
    }
}

@Composable
private fun TickOrb(on: Boolean) {
    val px = with(androidx.compose.ui.platform.LocalDensity.current) { 30.dp.toPx() }
    Box(
        Modifier
            .size(30.dp)
            .then(if (on) Modifier.glow(AmalColors.Glow, 0.55f) else Modifier)
            .clip(CircleShape)
            .then(
                if (on) Modifier.background(orbBrush(AmalColors.GlowLight, AmalColors.GlowDeep, AmalColors.GlowDeeper, px))
                else Modifier.border(2.dp, AmalColors.TextPrimary.copy(alpha = 0.22f), CircleShape),
            ),
    )
}

@Composable
private fun StatusCard() {
    Column(
        Modifier
            .fillMaxWidth()
            .glass()
            .padding(16.dp),
    ) {
        Text("Setup check", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(4.dp))
        Text(
            if (SupabaseConfig.isConfigured) "Supabase keys are in this build." else "No Supabase keys in this build. The app runs offline.",
            style = MaterialTheme.typography.bodySmall,
            color = AmalColors.TextMuted,
        )
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(PillShape)
                .background(Brush.verticalGradient(listOf(AmalColors.GlowLight, AmalColors.Glow)))
                .padding(vertical = 15.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("Primary button", style = MaterialTheme.typography.labelLarge, color = AmalColors.OnGlow)
        }
    }
}

private val Tabs = listOf("Today", "Groups", "Stats", "Nafs", "Profile")

@Composable
private fun PillNav(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .height(AmalSpacing.navHeight)
            .glass(PillShape, fill = AmalColors.NavSurface)
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Tabs.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .size(width = 60.dp, height = 52.dp)
                    .then(if (on) Modifier.glow(AmalColors.Glow, 0.35f) else Modifier)
                    .clip(PillShape)
                    .clickable { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = if (on) AmalColors.TextPrimary else AmalColors.TextFaint)
            }
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun HomePreview() {
    AmalTheme { HomeScreen() }
}
