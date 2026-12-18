package app.amaltracker.ui.nafs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.text.style.TextAlign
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
fun NafsScreen(s: Snapshot, cache: Map<LocalDate, DayScoreEntity>) {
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

    Column(
        Modifier.statusBarsPadding().verticalScroll(scroll).padding(horizontal = 20.dp).padding(bottom = 120.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Your qalb", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp))
        val shownStage = previewStage ?: stage
        NafsIsland(mood, Modifier.width(300.dp), stage = shownStage, resting = resting && preview == null && previewStage == null, lantern = shownStage.hasLantern)
        Text(
            if (resting && preview == null) "Your qalb is resting" else "Your qalb is ${mood.name.lowercase()}",
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(previewStage?.let { "Preview: ${it.label}" } ?: "${stage.label} · Level $level", style = MaterialTheme.typography.bodyMedium, color = AmalColors.TextMuted)

        Row(Modifier.padding(top = 12.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NafsMood.entries.forEach { m ->
                Chip(m.name.lowercase().replaceFirstChar { it.uppercase() }, preview == m) { preview = if (preview == m) null else m; previewStage = null }
            }
        }
        Text(
            "Preview each mood, or tap a stage below. Tap again to go back to live.",
            style = MaterialTheme.typography.labelSmall, color = AmalColors.TextFaint, modifier = Modifier.padding(top = 6.dp),
        )

        Spacer(Modifier.height(14.dp))
        GlassCard {
            MeterRow("Health", "${health.roundToInt()} / 100")
            MeterBar(health.toFloat() / 100f, AmalColors.Glow)
            Spacer(Modifier.height(14.dp))
            val next = stage.next
            if (next != null) {
                MeterRow("Growth", "$xp / ${next.minXp} XP to ${next.label}")
                MeterBar((xp - stage.minXp).toFloat() / (next.minXp - stage.minXp), AmalColors.Gold)
            } else {
                MeterRow("Growth", "$xp XP · fully grown")
                MeterBar(1f, AmalColors.Gold)
            }
            Text(
                "Next level at ${Levels.xpFor(level + 1)} XP. Each day adds its score as XP.",
                style = MaterialTheme.typography.labelSmall, color = AmalColors.TextSubtle, modifier = Modifier.padding(top = 8.dp),
            )
        }

        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile("🔥", "${latest?.overallStreak ?: 0}", "day streak", Modifier.weight(1f))
            Tile("🏔️", "${data?.bestDayStreak ?: 0}", "best streak", Modifier.weight(1f))
            Tile("🏅", "${data?.badges?.count { it.earned } ?: 0}", "badges", Modifier.weight(1f))
        }

        SectionTitle("Badges", trailing = "Judged on your best runs")
        data?.badges?.chunked(2)?.forEach { pair ->
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { BadgeTile(it, Modifier.weight(1f)) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        SectionTitle("Streaks", trailing = "Current · best")
        GlassCard {
            val list = data?.streaks.orEmpty()
            if (list.isEmpty()) Text("Required amals show their streaks here.", style = MaterialTheme.typography.bodySmall, color = AmalColors.TextSubtle)
            list.forEach { (name, st) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1)
                    Text("${st.current}", style = MaterialTheme.typography.titleSmall, color = if (st.current > 0) AmalColors.GoldText else AmalColors.TextFaint)
                    Text(" · ${st.best}", style = MaterialTheme.typography.bodySmall, color = AmalColors.TextSubtle)
                }
            }
        }

        SectionTitle("Growth journey", trailing = "Never dies, only rests")
        GrowthStage.entries.forEach { st ->
            val reached = st <= stage
            Row(
                Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    .then(if (st == (previewStage ?: stage)) Modifier.glassSelected() else Modifier.glass())
                    .clickable(onClickLabel = "Preview ${st.label}") {
                        previewStage = if (previewStage == st) null else st
                        scope.launch { scroll.animateScrollTo(0) }
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                NafsIsland(
                    if (reached) NafsMood.HEALTHY else NafsMood.STEADY, Modifier.width(56.dp),
                    stage = st, animate = false, fruit = if (st == GrowthStage.FRUITING) 5 else 0,
                )
                Column(Modifier.weight(1f)) {
                    Text(st.label, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Level ${st.minLevel}" + when {
                            st == stage -> " · you are here"
                            reached -> " · reached"
                            else -> " · ${st.minXp} XP"
                        } + if (st == GrowthStage.YOUNG) " · lantern" else "",
                        style = MaterialTheme.typography.bodySmall, color = AmalColors.TextSubtle,
                    )
                }
                if (reached) Text("✓", color = AmalColors.GlowText, style = MaterialTheme.typography.titleMedium)
            }
        }
        Text(
            "Health follows your last week. The tree never dies: at its lowest it rests under snow, and three days at 60% or more revive it. Excused days keep it resting calmly.",
            style = MaterialTheme.typography.bodySmall, color = AmalColors.TextSubtle, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

@Composable
private fun MeterRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodySmall, color = AmalColors.TextSecondary)
    }
}

@Composable
private fun Tile(icon: String, value: String, label: String, modifier: Modifier) {
    Column(modifier.glass().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(icon, style = MaterialTheme.typography.titleMedium)
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.labelSmall, color = AmalColors.TextSubtle)
    }
}

@Composable
private fun BadgeTile(b: Badge, modifier: Modifier) {
    Column(
        modifier.then(if (b.earned) Modifier.glassSelected() else Modifier.glass()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(BADGE_ICON[b.key] ?: "🏅", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (b.earned) Tag("Earned") else Text("${b.progress.coerceAtMost(b.goal)} / ${b.goal}", style = MaterialTheme.typography.labelSmall, color = AmalColors.TextSubtle)
        }
        Text(b.title, style = MaterialTheme.typography.titleSmall, color = if (b.earned) AmalColors.TextPrimary else AmalColors.TextSecondary)
        Text(b.description, style = MaterialTheme.typography.labelSmall, color = AmalColors.TextSubtle, minLines = 2)
        if (!b.earned) MeterBar(b.progress.toFloat() / b.goal, AmalColors.Gold, height = 4.dp)
    }
}
