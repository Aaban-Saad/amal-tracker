package app.amaltracker.ui.nafs

import app.amaltracker.i18n.tr
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.amaltracker.domain.GrowthStage
import app.amaltracker.domain.NafsMood
import app.amaltracker.ui.common.PrimaryButton
import app.amaltracker.ui.common.SecondaryButton
import app.amaltracker.ui.common.Sky
import app.amaltracker.ui.common.SkyScene
import app.amaltracker.ui.theme.AmalColors
import app.amaltracker.ui.theme.BackdropBox
import app.amaltracker.ui.theme.StatusBarIcons
import app.amaltracker.ui.theme.press
import app.amaltracker.ui.theme.glass
import app.amaltracker.ui.theme.PillShape
import java.time.LocalTime

/** Whether this phone has shown the qalb tree introduction. */
object QalbIntroPrefs {
    private const val PREFS = "intro"
    private const val KEY = "qalb_intro_seen_v1"

    fun seen(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false)

    fun markSeen(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, true).apply()
    }
}

private class IntroPage(val title: String, val body: String, val art: @Composable () -> Unit)

private val PAGES = listOf(
    IntroPage(
        tr("Meet your qalb tree"),
        tr("This tree grows in your heart. Every salah, every page of Quran and every dhikr you tick nourishes it."),
    ) { NafsIsland(NafsMood.FLOURISHING, Modifier.width(250.dp), stage = GrowthStage.MATURE, lantern = true) },
    IntroPage(
        tr("Its mood follows your week"),
        tr("Keep up your amals and it flourishes. Slip for a few days and it wilts. It never dies: at its lowest it sleeps under snow, ") +
            tr("and three days at 60% or more wake it up again."),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            listOf(NafsMood.FLOURISHING to tr("Flourishing"), NafsMood.WILTING to tr("Wilting"), NafsMood.DORMANT to tr("Dormant")).forEach { (m, label) ->
                Labelled(label) { NafsIsland(m, Modifier.width(104.dp), stage = GrowthStage.YOUNG) }
            }
        }
    },
    IntroPage(
        tr("It only ever grows"),
        tr("While your tree is steady or better, each day's score adds XP, and XP never goes down. A wilting tree pauses its growth. From a seedling to a fruiting tree takes about a year of steady effort, ") +
            tr("with a lantern once it's a young tree."),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            listOf(GrowthStage.SEEDLING, GrowthStage.YOUNG, GrowthStage.FRUITING).forEach { st ->
                Labelled(st.label) {
                    NafsIsland(
                        NafsMood.HEALTHY, Modifier.width(104.dp), stage = st, lantern = st.hasLantern,
                        fruit = if (st == GrowthStage.FRUITING) 5 else 0,
                    )
                }
            }
        }
    },
    IntroPage(
        tr("Rest days are protected"),
        tr("On days you're excused, the tree rests in the moonlight and your amals count at your own recent average, ") +
            tr("so you never fall behind. The people in your groups can see your tree too, and you can see theirs."),
    ) { NafsIsland(NafsMood.HEALTHY, Modifier.width(250.dp), stage = GrowthStage.YOUNG, resting = true, lantern = true) },
)

@Composable
private fun Labelled(label: String, art: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        art()
        // On a glass pill in full ink, so the label reads against any sky.
        Text(
            label, style = MaterialTheme.typography.labelMedium, color = AmalColors.ink, maxLines = 1,
            modifier = Modifier.padding(top = 6.dp).glass(PillShape).padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/**
 * A short walk through how the qalb tree works, shown once after sign-in
 * or setup, and again from the Qalb tab.
 */
@Composable
fun QalbIntro(onDone: () -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    val sky = remember { Sky.byHour(LocalTime.now().hour) }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    BackHandler { if (page > 0) page-- else onDone() }
    BackdropBox(Modifier.fillMaxSize()) {
        StatusBarIcons(dark = sky.light)
        SkyScene(sky, Modifier.fillMaxWidth().height(top + 430.dp), moon = Offset(312f, 120f), moonR = 22f, mosqueX = 58f, mosqueY = 96f)
        Column(
            Modifier.statusBarsPadding().navigationBarsPadding().padding(24.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (page < PAGES.lastIndex) Text(
                    tr("Skip"), style = MaterialTheme.typography.labelLarge, color = AmalColors.ink,
                    // A glass pill, so it stays readable over the moon's glow.
                    modifier = Modifier.press(label = tr("Skip")) { onDone() }.glass(PillShape).padding(horizontal = 16.dp, vertical = 8.dp),
                ) else Spacer(Modifier.height(36.dp))
            }
            Crossfade(page, animationSpec = tween(350), label = "intro", modifier = Modifier.weight(1f)) { i ->
                val p = PAGES[i]
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().height(250.dp), contentAlignment = Alignment.Center) { p.art() }
                    Spacer(Modifier.height(28.dp))
                    Text(p.title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Text(p.body, style = MaterialTheme.typography.bodyLarge, color = AmalColors.ink2, textAlign = TextAlign.Center)
                }
            }
            Row(Modifier.padding(vertical = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PAGES.indices.forEach { i ->
                    Box(
                        Modifier.size(if (i == page) 22.dp else 8.dp, 8.dp).clip(CircleShape)
                            .background(if (i == page) AmalColors.accent else AmalColors.ink3),
                    )
                }
            }
            val last = page == PAGES.lastIndex
            PrimaryButton(if (last) tr("Start growing") else tr("Next")) { if (last) onDone() else page++ }
            if (page > 0) {
                Spacer(Modifier.height(8.dp))
                SecondaryButton(tr("Back")) { page-- }
            } else Spacer(Modifier.height(56.dp))
        }
    }
}
