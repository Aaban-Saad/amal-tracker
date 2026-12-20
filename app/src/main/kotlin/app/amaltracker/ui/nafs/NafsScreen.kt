package app.amaltracker.ui.nafs

import app.amaltracker.i18n.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontWeight
import app.amaltracker.ui.common.Divider
import app.amaltracker.ui.common.Glyph
import app.amaltracker.ui.common.GlyphIcon
import app.amaltracker.ui.common.Sky
import app.amaltracker.ui.common.SkyScene
import app.amaltracker.ui.common.StatTile
import app.amaltracker.ui.common.Tone
import app.amaltracker.ui.theme.AmalRadii
import app.amaltracker.ui.common.SkyColumn
import app.amaltracker.ui.theme.boxShadow
import app.amaltracker.ui.theme.press
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.amaltracker.data.local.DayScoreEntity
import app.amaltracker.data.repo.AmalState
import app.amaltracker.data.repo.Snapshot
import app.amaltracker.data.repo.toDomain
import app.amaltracker.domain.Badge
import app.amaltracker.domain.Badges
import app.amaltracker.domain.GrowthStage
import app.amaltracker.domain.Levels
import app.amaltracker.domain.NafsMood
import app.amaltracker.domain.StreakSummary
import app.amaltracker.domain.Streaks
import app.amaltracker.ui.common.Chip
import app.amaltracker.ui.common.GlassCard
import app.amaltracker.ui.common.MeterBar
import app.amaltracker.ui.common.SectionTitle
import app.amaltracker.ui.common.Tag
import app.amaltracker.ui.theme.AmalColors
import app.amaltracker.ui.theme.glass
import app.amaltracker.ui.theme.glassSelected
import app.amaltracker.ui.today.displayHealth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.roundToInt

private class NafsData(val badges: List<Badge>, val streaks: List<Pair<String, StreakSummary>>, val bestDayStreak: Int)

private val BADGE_ICON = mapOf("full_day" to "🌕", "week" to "🔥", "forty" to "🌳", "fajr40" to "🌅", "khatm" to "📖", "ayyam" to "🌙")

@Composable
fun NafsScreen(s: Snapshot, cache: Map<LocalDate, DayScoreEntity>, liveSky: Sky, onIntro: () -> Unit = {}) {
    val today = s.today()
    val latest = cache[today] ?: cache.maxByOrNull { it.key }?.value
    val health = displayHealth(cache, today, today)
    val xp = latest?.xp ?: 0
    val level = Levels.levelFor(xp)
    val stage = GrowthStage.forLevel(level)
    val live = NafsMood.fromHealth(health.roundToInt())
    val resting = s.calc.isExcusedDay(today)
    var preview by rememberSaveable { mutableStateOf<NafsMood?>(null) }
    val mood = preview ?: live
    var previewStage by rememberSaveable { mutableStateOf<GrowthStage?>(null) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    // A dormant tree rests under a night sky.
    val sky = if (mood == NafsMood.DORMANT) Sky.NIGHT else liveSky
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    // Badges and best runs walk all of history: off the main thread.
    val data by produceState<NafsData?>(null, s, cache) {
        value = withContext(Dispatchers.Default) {
            val bestDay = cache.values.maxOfOrNull { it.overallStreak } ?: 0
            val fullDays = cache.values.count { (it.score ?: 0.0) >= 0.999 }
            // Seasonal amals (Ramadan, Arafah) out of season have nothing to show.
            val active = s.amals.filter { a -> a.state == AmalState.ACTIVE && a.tracked.rulesOn(today)?.let { s.engine.inSeason(it.recurrence, today) } == true }
            NafsData(
                badges = Badges.evaluate(s.calc, s.amals.map { it.tracked }, s.logRows.filterNot { it.deleted }.map { it.toDomain() }, bestDay, fullDays, today),
                streaks = active.mapNotNull { a -> Streaks.summary(s.calc, a.tracked, today)?.let { "${a.icon} ${a.name}" to it } },
                bestDayStreak = bestDay,
            )
        }
    }

    SkyColumn(sky, 498.dp, scroll) {
        val shownStage = previewStage ?: stage
        Box(Modifier.fillMaxWidth().height(top + 498.dp)) {
            SkyScene(sky, Modifier.fillMaxSize(), moon = Offset(318f, 150f), moonR = 24f, mosqueX = 52f, mosqueY = 100f)
            Column(
                Modifier.fillMaxWidth().padding(top = top + 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(tr("Your qalb"), style = MaterialTheme.typography.bodyMedium, color = sky.ink2)
                Text(
                    if (resting && preview == null && previewStage == null) tr("Resting") else tr(mood.name.lowercase().replaceFirstChar { it.uppercase() }),
                    style = MaterialTheme.typography.headlineLarge.copy(shadow = Shadow(sky.textGlow, Offset.Zero, 40f)),
                    color = sky.ink,
                )
                Text(
                    previewStage?.let { tr("Preview: {0}", it.label) } ?: tr("{0}, level {1}", stage.label, level),
                    style = MaterialTheme.typography.bodyMedium, color = sky.ink2,
                )
            }
            NafsIsland(
                mood, Modifier.align(Alignment.TopCenter).padding(top = top + 108.dp).width(300.dp),
                stage = shownStage, resting = resting && preview == null && previewStage == null, lantern = shownStage.hasLantern,
            )
        }

        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NafsMood.entries.forEach { m ->
                Chip(tr(m.name.lowercase().replaceFirstChar { it.uppercase() }), preview == m) { preview = if (preview == m) null else m; previewStage = null }
            }
        }
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text(
                tr("Preview each mood, or tap a stage below. Tap again to go back to live."),
                style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2, modifier = Modifier.padding(top = 6.dp, start = 4.dp),
            )

            Spacer(Modifier.height(12.dp))
            GlassCard {
                MeterRow(tr("Health"), "${health.roundToInt()} / 100")
                MeterBar(health.toFloat() / 100f, modifier = Modifier.boxShadow(AmalColors.glow, 8.dp, 5.dp))
                Spacer(Modifier.height(14.dp))
                val next = stage.next
                if (next != null) {
                    MeterRow(tr("Growth"), tr("{0} / {1} XP to {2}", xp, next.minXp, next.label))
                    MeterBar((xp - stage.minXp).toFloat() / (next.minXp - stage.minXp), AmalColors.warm)
                } else {
                    MeterRow(tr("Growth"), tr("{0} XP, fully grown", xp))
                    MeterBar(1f, AmalColors.warm)
                }
                Text(
                    tr("Next level at {0} XP. While health is 40 or more, each day adds its score as XP; below that, growth pauses. Health follows your last week. ", Levels.xpFor(level + 1)) +
                        tr("The tree never dies: at its lowest it rests under snow, and three days at 60% or more revive it."),
                    style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2, modifier = Modifier.padding(top = 12.dp),
                )
                Text(
                    tr("How the tree works"),
                    style = MaterialTheme.typography.labelLarge, color = AmalColors.accent,
                    modifier = Modifier.padding(top = 6.dp).press(label = tr("How the tree works")) { onIntro() }.padding(vertical = 8.dp),
                )
            }

            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(Glyph.Flame, "${latest?.overallStreak ?: 0}", tr("day streak"), Modifier.weight(1f))
                StatTile(Glyph.Star, "${data?.bestDayStreak ?: 0}", tr("best streak"), Modifier.weight(1f))
                StatTile(Glyph.Trophy, "${data?.badges?.count { it.earned } ?: 0}", tr("badges"), Modifier.weight(1f))
            }

            SectionTitle(tr("Badges"), trailing = tr("Judged on your best runs"))
            data?.badges?.chunked(2)?.forEach { pair ->
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { BadgeTile(it, Modifier.weight(1f)) }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }

            SectionTitle(tr("Streaks"), trailing = tr("Current, best"))
            GlassCard {
                val list = data?.streaks.orEmpty()
                if (list.isEmpty()) Text(tr("Required amals show their streaks here."), style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)
                list.forEachIndexed { i, (name, st) ->
                    if (i > 0) Divider()
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1)
                        Text("${st.current}", style = MaterialTheme.typography.titleSmall, color = if (st.current > 0) AmalColors.warm else AmalColors.ink3)
                        Text("  ${st.best}", style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)
                    }
                }
            }

            SectionTitle(tr("Growth journey"), trailing = tr("Only ever grows"))
            GlassCard(padding = 0.dp) {
                GrowthStage.entries.forEachIndexed { i, st ->
                    val reached = st <= stage
                    if (i > 0) Divider()
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 64.dp)
                            .then(if (st == previewStage) Modifier.background(AmalColors.accentSoft) else Modifier)
                            .press(label = tr("Preview {0}", st.label), scale = 0.985f) {
                                previewStage = if (previewStage == st) null else st
                                scope.launch { scroll.animateScrollTo(0) }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        NafsIsland(
                            if (reached) NafsMood.HEALTHY else NafsMood.STEADY, Modifier.width(52.dp).alpha(if (reached) 1f else 0.45f),
                            stage = st, animate = false, fruit = if (st == GrowthStage.FRUITING) 5 else 0,
                        )
                        Column(Modifier.weight(1f)) {
                            Text(st.label, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                            Text(
                                tr("Level {0}", st.minLevel) + when {
                                    st == stage -> tr(", you are here")
                                    reached -> tr(", reached")
                                    else -> tr(", {0} XP", st.minXp)
                                } + if (st == GrowthStage.YOUNG) tr(", lantern") else "",
                                style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2,
                            )
                        }
                        when {
                            reached -> GlyphIcon(Glyph.Check, size = 20.dp, color = AmalColors.accent, stroke = 2.4f)
                            else -> GlyphIcon(Glyph.Lock, size = 18.dp, color = AmalColors.ink3)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MeterRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = AmalColors.ink2)
    }
}

@Composable
private fun BadgeTile(b: Badge, modifier: Modifier) {
    Column(
        modifier.then(if (b.earned) Modifier.glassSelected(RoundedCornerShape(AmalRadii.Row)) else Modifier.glass(RoundedCornerShape(AmalRadii.Row))).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(BADGE_ICON[b.key] ?: "🏅", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (b.earned) Tag(tr("Earned"), Tone.Accent) else Text("${b.progress.coerceAtMost(b.goal)} / ${b.goal}", style = MaterialTheme.typography.labelSmall, color = AmalColors.ink2)
        }
        Text(tr(b.title), style = MaterialTheme.typography.titleSmall, color = if (b.earned) AmalColors.ink else AmalColors.ink2)
        Text(tr(b.description), style = MaterialTheme.typography.labelSmall, color = AmalColors.ink2, minLines = 2)
        if (!b.earned) MeterBar(b.progress.toFloat() / b.goal, AmalColors.warm, height = 5.dp)
    }
}
