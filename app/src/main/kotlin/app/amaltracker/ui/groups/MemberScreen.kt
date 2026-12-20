package app.amaltracker.ui.groups

import app.amaltracker.i18n.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.amaltracker.data.repo.MemberStats
import app.amaltracker.data.repo.Snapshot
import app.amaltracker.domain.AmalSummary
import app.amaltracker.domain.Prayer
import app.amaltracker.domain.SalahProfile
import app.amaltracker.domain.SalahTier
import app.amaltracker.domain.ScoreItem
import app.amaltracker.domain.Stats
import app.amaltracker.domain.Streaks
import app.amaltracker.domain.TrackingType
import app.amaltracker.ui.MainViewModel
import app.amaltracker.data.sync.QalbState
import app.amaltracker.ui.nafs.NafsIsland
import app.amaltracker.ui.today.displayHealth
import androidx.compose.ui.text.style.TextAlign
import app.amaltracker.ui.common.AmalTile
import app.amaltracker.ui.common.Avatar
import app.amaltracker.ui.common.Divider
import app.amaltracker.ui.common.GlassCard
import app.amaltracker.ui.common.Glyph
import app.amaltracker.ui.common.InfoCard
import app.amaltracker.ui.common.MeterBar
import app.amaltracker.ui.common.ScreenHeader
import app.amaltracker.ui.common.SecondaryButton
import app.amaltracker.ui.common.Segmented
import app.amaltracker.ui.common.Tag
import app.amaltracker.ui.common.Tone
import app.amaltracker.ui.stats.Card
import app.amaltracker.ui.stats.Empty
import app.amaltracker.ui.stats.Heatmap
import app.amaltracker.ui.stats.Kpi
import app.amaltracker.ui.stats.Legend
import app.amaltracker.ui.stats.TrendChart
import app.amaltracker.ui.stats.tierColor
import app.amaltracker.ui.stats.tierLabel
import app.amaltracker.ui.theme.AmalColors
import app.amaltracker.ui.theme.AmalSpacing
import app.amaltracker.ui.theme.PillShape
import app.amaltracker.ui.theme.press
import app.amaltracker.ui.today.pct
import app.amaltracker.ui.today.shortLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private enum class MemberRange(val label: String, val days: Long?) { WEEK("Week", 7), MONTH("Month", 30), QUARTER("3 months", 90), ALL("All", null) }

private val LONG_DAY: DateTimeFormatter get() = DateTimeFormatter.ofPattern("EEE d MMM", app.amaltracker.i18n.I18n.locale)
private val JOINED: DateTimeFormatter get() = DateTimeFormatter.ofPattern("d MMM yyyy", app.amaltracker.i18n.I18n.locale)

private class RangeData(
    val avg: Double?,
    val fullDays: Int,
    val perAmal: Map<String, AmalSummary>,
    val salah: Map<Prayer, Map<SalahTier, Int>>,
)

/**
 * A group member's own page: how they're doing on the group's amals, over a
 * range. Score-only members show their score, never which amals they did.
 */
@Composable
fun MemberScreen(s: Snapshot, vm: MainViewModel, gid: String, uid: String, onBack: () -> Unit) {
    val groups by vm.groups.groups.collectAsStateWithLifecycle()
    val g = groups.firstOrNull { it.id == gid }
    val m = g?.members?.firstOrNull { it.userId == uid }
    val version by vm.groups.dataVersion.collectAsStateWithLifecycle(null)
    val st by produceState<MemberStats?>(null, gid, uid, version) { value = runCatching { vm.groups.memberStats(gid, uid) }.getOrNull() }
    var range by rememberSaveable { mutableStateOf(MemberRange.MONTH) }
    var day by remember { mutableStateOf<LocalDate?>(null) }
    var managing by remember { mutableStateOf(false) }

    Column {
        ScreenHeader(m?.name ?: tr("Member"), onBack = onBack)
        if (g == null || m == null) {
            Text(tr("They're no longer in this group."), style = MaterialTheme.typography.bodyMedium, color = AmalColors.ink2, modifier = Modifier.padding(20.dp))
            return@Column
        }
        val details = m.isMe || !m.scoreOnly
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = AmalSpacing.screen).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Avatar(m.name, 56.dp, highlight = m.isMe)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            // The name gives way first, so a role tag like "Admin" is never cut.
                            Text(
                                m.name + if (m.isMe) tr(" (you)") else "", style = MaterialTheme.typography.titleLarge, maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                            )
                            if (m.role != "member") Tag(tr(m.role.replaceFirstChar { it.uppercase() }), Tone.Warm)
                        }
                        val since = java.time.Instant.ofEpochMilli(m.joinedAt).atZone(ZoneId.systemDefault()).toLocalDate()
                        Text(tr("In {0} since {1}", g.group.name, since.format(JOINED)), style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)
                        if (m.scoreOnly) Text(if (m.isMe) tr("You share only your score") else tr("Shares only their score"), style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)
                    }
                }
                if (!m.isMe && (g.isOwner || (g.isAdmin && m.role == "member"))) {
                    Spacer(Modifier.height(12.dp))
                    SecondaryButton(tr("Manage member")) { managing = true }
                }
            }

            MemberTree(s, vm, m.name, uid, m.isMe)

            Segmented(MemberRange.entries, range, { tr(it.label) }) { range = it; day = null }

            val stats = st
            if (stats == null) {
                Empty(tr("Scoring…"))
                return@Column
            }
            if (g.set.isEmpty()) InfoCard(Glyph.Tree, tr("No amals yet"), tr("The group scores only its own amal set. Add some under Amals."))
            val today = stats.today
            val from = maxOf(stats.from, range.days?.let { today.minusDays(it - 1) } ?: stats.from)
            val data by produceState<RangeData?>(null, stats, range) {
                value = withContext(Dispatchers.Default) {
                    if (from > today) RangeData(null, 0, emptyMap(), emptyMap())
                    else RangeData(
                        avg = stats.calc.period(from..today, today).score,
                        fullDays = stats.days.filterKeys { it >= from }.values.count { (it.score ?: 0.0) >= 0.999 },
                        perAmal = Stats.perAmal(stats.calc, from..today, today),
                        salah = Stats.salahQuality(stats.calc, stats.amals, from..today, today),
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Kpi(Glyph.Bars, tr("Avg score"), data?.avg?.let { "${(it * 100).roundToInt()}%" } ?: "–", tr(range.label).lowercase(), Modifier.weight(1f))
                Kpi(Glyph.Flame, tr("Streak"), "${stats.streak}", tr("best {0}", stats.bestStreak), Modifier.weight(1f))
                Kpi(Glyph.Star, tr("Full days"), "${data?.fullDays ?: 0}", tr("100% days"), Modifier.weight(1f))
            }

            Card(tr("Daily score"), tr("On the group's amals. Dashes are the 7-day average.")) {
                TrendChart(stats.days, maxOf(stats.from, today.minusDays(maxOf(range.days ?: 365, 14) - 1)), today)
            }

            val weeks = if (range == MemberRange.ALL) 53 else if (range == MemberRange.QUARTER) 13 else 12
            Card(tr("Consistency"), tr("Last {0} weeks. Tap a day for details.", weeks)) {
                Heatmap(
                    stats.days, stats.calc.engine.weekStartOf(today).minusWeeks(weeks - 1L), weeks, today, stats.from,
                    selected = day, onDay = { day = if (day == it) null else it },
                )
                Legend(listOf(tr("Low") to AmalColors.accent.copy(alpha = 0.25f), tr("Full day") to AmalColors.accent, tr("Excused") to AmalColors.rest.copy(alpha = 0.6f)))
                day?.let { DayDetail(s, stats, it, details) }
            }

            if (!details) {
                InfoCard(Glyph.Lock, tr("Only the score is shared"), tr("{0} chose to show groups their score, not which amals they did.", m.name))
                return@Column
            }

            Card(tr("Each amal"), tr("Done, out of the times it was due")) {
                val per = data?.perAmal.orEmpty()
                val shown = stats.amals.filter { per[it.id] != null }
                if (shown.isEmpty()) Empty(tr("Nothing due in this range yet."))
                shown.forEachIndexed { i, a ->
                    if (i > 0) Divider()
                    AmalRow(s, stats, a.id, per.getValue(a.id))
                }
            }

            val salah = data?.salah.orEmpty()
            if (salah.values.any { it.isNotEmpty() }) {
                Card(tr("Salah quality"), if (stats.scale == SalahProfile.MOSQUE) tr("Mosque scale, share of prayers") else tr("Home scale, share of prayers")) {
                    val tiers = SalahTier.forProfile(stats.scale)
                    Prayer.entries.forEach { p ->
                        val counts = salah[p] ?: return@forEach
                        val total = counts.values.sum().coerceAtLeast(1)
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(p.displayName, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(64.dp))
                            Row(Modifier.weight(1f).height(12.dp).clip(PillShape).background(AmalColors.surface2)) {
                                tiers.forEach { t ->
                                    val n = counts[t] ?: 0
                                    if (n > 0) Box(Modifier.weight(n.toFloat() / total).height(12.dp).background(tierColor(t)))
                                }
                                val rest = total - tiers.sumOf { counts[it] ?: 0 }
                                if (rest > 0) Spacer(Modifier.weight(rest.toFloat() / total))
                            }
                        }
                    }
                    Legend(tiers.map { tierLabel(it, stats.scale) to tierColor(it) })
                }
            }
        }
    }
    if (managing && g != null && m != null) MemberSheet(vm, g, m) { managing = false }
}

/** One amal's line: how often it was done, and on tap its run and last two weeks. */
@Composable
private fun AmalRow(s: Snapshot, st: MemberStats, id: String, sum: AmalSummary) {
    var open by remember { mutableStateOf(false) }
    val info = s.amal(id)
    val tracked = st.amals.first { it.id == id }
    Column(Modifier.fillMaxWidth().press(scale = 0.985f) { open = !open }.padding(vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (info != null) AmalTile(info, size = 36.dp)
            Column(Modifier.weight(1f)) {
                Text(info?.name ?: tr("Amal"), style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                Text(
                    tr("{0} of {1} done", sum.done, sum.due) + if (sum.excused > 0) tr(" · {0} excused", sum.excused) else "",
                    style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2,
                )
            }
            Text(sum.average?.let { "${(it * 100).roundToInt()}%" } ?: "–", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(8.dp))
        val f = sum.average ?: 0.0
        MeterBar(f.toFloat(), if (f >= 0.8) null else if (f >= 0.5) AmalColors.warm else AmalColors.rest, height = 6.dp)
        if (open) {
            val days = st.calc.engine.let { e ->
                (13L downTo 0L).map { st.today.minusDays(it) }.filter { it >= st.from }.map { d ->
                    val r = tracked.rulesOn(d)
                    d to if (r == null || r.recurrence.isQuota || !e.isDueOn(r.recurrence, d)) null else st.calc.fractionOn(tracked, d)
                }
            }
            val run = Streaks.summary(st.calc, tracked, st.today, maxDays = (java.time.temporal.ChronoUnit.DAYS.between(st.from, st.today) + 1).toInt())
            Spacer(Modifier.height(10.dp))
            Text(tr("Last 14 days"), style = MaterialTheme.typography.labelSmall, color = AmalColors.ink2)
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                days.forEach { (d, f) ->
                    val c = when {
                        f == null -> AmalColors.surface2.copy(alpha = 0.35f)
                        st.calc.isExcused(tracked, d) && f < 1.0 -> AmalColors.rest.copy(alpha = 0.6f)
                        f <= 0.0 -> AmalColors.surface2
                        else -> AmalColors.accent.copy(alpha = 0.2f + 0.8f * f.toFloat())
                    }
                    Box(Modifier.weight(1f).height(16.dp).clip(RoundedCornerShape(4.dp)).background(c))
                }
            }
            if (run != null) Text(
                tr("Current run {0} · best {1}", run.current, run.best),
                style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2, modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/** What a tapped day held. Excused days say so, never why. */
@Composable
private fun DayDetail(s: Snapshot, st: MemberStats, d: LocalDate, details: Boolean) {
    val score = st.calc.day(d)
    Column(Modifier.fillMaxWidth().padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Divider()
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(d.format(LONG_DAY), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            if (score.excused) Tag(tr("Excused"), Tone.Rest)
            Text(pct(st.days[d]?.score) + if (st.days[d]?.score != null) "%" else "", style = MaterialTheme.typography.titleMedium)
        }
        if (!details) return@Column
        if (score.items.isEmpty()) Empty(tr("Nothing was due."))
        score.items.forEach { item ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(s.amal(item.amalId)?.name ?: tr("Amal"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1)
                val text = result(s, st, item, d < st.today)
                Text(text, style = MaterialTheme.typography.bodySmall, color = if (item.fraction >= 1.0) AmalColors.accent else if (item.excused) AmalColors.rest else AmalColors.ink2)
            }
        }
    }
}

private fun result(s: Snapshot, st: MemberStats, item: ScoreItem, past: Boolean): String {
    val log = st.calc.log(item.amalId, item.periodKey)
    log?.tier?.let { return it.shortLabel(log.scale ?: st.scale) }
    if (item.excused && item.fraction < 1.0) return tr("Excused")
    val info = s.amal(item.amalId)
    return when {
        log != null && log.value > 0 && info?.trackingType == TrackingType.COUNT -> listOfNotNull(log.value, info.template.unit?.let { tr(it) }).joinToString(" ")
        log != null && log.value > 0 && info?.trackingType == TrackingType.DURATION -> tr("{0} min", log.value)
        item.fraction >= 1.0 -> tr("Done")
        item.fraction > 0 -> "${(item.fraction * 100).roundToInt()}%"
        !item.required -> tr("Optional")
        past -> tr("Missed")
        else -> tr("Not yet")
    }
}

/**
 * Their qalb tree, as their own phone last worked it out: the same tree they
 * see on their Qalb tab. Your own comes straight from this phone.
 */
@Composable
private fun MemberTree(s: Snapshot, vm: MainViewModel, name: String, uid: String, isMe: Boolean) {
    val trees by vm.syncer.coQalb.collectAsStateWithLifecycle(emptyMap())
    val cache by vm.dayScores.collectAsStateWithLifecycle()
    val today = s.today()
    val q: QalbState? = if (isMe) {
        val latest = cache[today] ?: cache.maxByOrNull { it.key }?.value
        latest?.let { QalbState(uid, displayHealth(cache, today, today), it.xp, it.overallStreak, s.calc.isExcusedDay(today), today.toString()) }
    } else trees[uid]
    val first = name.substringBefore(' ')
    if (q == null) {
        InfoCard(Glyph.Tree, tr("{0}'s qalb tree", first), tr("Shows here once {0} opens an up-to-date version of the app.", first))
        return
    }
    val resting = q.resting && q.date == today
    GlassCard {
        Text(
            if (isMe) tr("Your qalb") else tr("{0}'s qalb", first),
            style = MaterialTheme.typography.labelMedium, color = AmalColors.ink2,
            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
        )
        Text(
            if (resting) tr("Resting") else tr(q.mood.name.lowercase().replaceFirstChar { it.uppercase() }),
            style = MaterialTheme.typography.headlineSmall, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
        )
        Text(
            tr("{0}, level {1}", q.stage.label, q.level),
            style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
        )
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            NafsIsland(q.mood, Modifier.width(230.dp), stage = q.stage, resting = resting, lantern = q.stage.hasLantern)
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
            Text(tr("Health"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text("${q.health.roundToInt()} / 100", style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)
        }
        MeterBar(q.health.toFloat() / 100f)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
            Text(tr("Growth"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            val next = q.stage.next
            Text(
                if (next == null) tr("{0} XP, fully grown", q.xp) else tr("{0} / {1} XP to {2}", q.xp, next.minXp, next.label),
                style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2,
            )
        }
        val next = q.stage.next
        MeterBar(if (next == null) 1f else (q.xp - q.stage.minXp).toFloat() / (next.minXp - q.stage.minXp), AmalColors.warm)
        val stale = !isMe && q.date < today
        Text(
            tr("{0}-day streak", q.streak) + if (stale) tr(" · as of {0}", q.date.format(LONG_DAY)) else "",
            style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2, modifier = Modifier.padding(top = 10.dp),
        )
    }
}
