package app.amaltracker.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.amaltracker.data.local.DayScoreEntity
import app.amaltracker.data.repo.MemberView
import app.amaltracker.data.repo.Snapshot
import app.amaltracker.data.repo.toDomain
import app.amaltracker.domain.Badges
import app.amaltracker.domain.Category
import app.amaltracker.domain.Khatm
import app.amaltracker.domain.Prayer
import app.amaltracker.domain.SalahProfile
import app.amaltracker.domain.SalahTier
import app.amaltracker.domain.Stats
import app.amaltracker.ui.MainViewModel
import app.amaltracker.ui.common.Chip
import app.amaltracker.ui.common.GlassCard
import app.amaltracker.ui.common.MeterBar
import app.amaltracker.ui.common.Segmented
import app.amaltracker.ui.theme.AmalColors
import app.amaltracker.ui.theme.glass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private enum class Range(val label: String, val days: Long) { WEEK("Week", 7), MONTH("Month", 30), YEAR("Year", 365) }

private class StatsData(
    val avg: Double?,
    val salah: Map<Prayer, Map<SalahTier, Int>>,
    val categories: Map<Category, Double>,
    val pages: Map<LocalDate, Int>,
    val khatm: Khatm,
)

private val Excused = AmalColors.SkyLight
private val MEMBER_COLORS = listOf(AmalColors.Glow, AmalColors.Gold, AmalColors.Sky, Color(0xFFFF8FB8), AmalColors.Haze, Color(0xFFF27A6B))
private val DAY = DateTimeFormatter.ofPattern("d MMM")

private fun tierColor(t: SalahTier): Color = when (t) {
    SalahTier.BEST -> AmalColors.Glow
    SalahTier.VERY_GOOD -> Color(0xFF7FD9B0)
    SalahTier.GOOD -> AmalColors.SkyLight
    SalahTier.ALONE_ON_TIME -> Color(0xFFC7C2F5)
    SalahTier.QADA -> Color(0xFFF2A64A)
    SalahTier.MISSED -> Color(0x33FFFFFF)
}

private fun tierLabel(t: SalahTier, scale: SalahProfile) = when (scale) {
    SalahProfile.MOSQUE -> when (t) { SalahTier.BEST -> "Takbir-e-ula"; SalahTier.VERY_GOOD -> "Jamaat"; SalahTier.GOOD -> "Masbuq"; SalahTier.ALONE_ON_TIME -> "Alone"; SalahTier.QADA -> "Qada"; SalahTier.MISSED -> "Missed" }
    SalahProfile.HOME -> when (t) { SalahTier.BEST -> "Early"; SalahTier.VERY_GOOD -> "On time"; SalahTier.GOOD -> "Late"; SalahTier.QADA -> "Qada"; SalahTier.MISSED -> "Missed"; else -> t.name }
}

/**
 * Am I improving, where am I weak, and how do I compare with my group.
 * Everything reads from this phone, so it works offline. Excused days show
 * their credited score in blue, never as zero.
 */
@Composable
fun StatsScreen(s: Snapshot, cache: Map<LocalDate, DayScoreEntity>, vm: MainViewModel) {
    var range by rememberSaveable { mutableStateOf(Range.WEEK) }
    val today = s.today()
    val from = maxOf(s.startDate, today.minusDays(range.days - 1))
    val data by produceState<StatsData?>(null, s, range) {
        value = withContext(Dispatchers.Default) {
            val amals = s.amals.map { it.tracked }
            val pages = Badges.quranPages(s.logRows.filterNot { it.deleted }.map { it.toDomain() })
            StatsData(
                avg = if (from <= today) s.calc.period(from..today, today).score else null,
                salah = if (from <= today) Stats.salahQuality(s.calc, amals, from..today, today) else emptyMap(),
                categories = if (from <= today) Stats.categoryBalance(s.calc, amals, from..today, today) else emptyMap(),
                pages = pages,
                khatm = Stats.khatm(pages, today),
            )
        }
    }

    Column(
        Modifier.statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.padding(top = 12.dp)) {
            Text("Stats", style = MaterialTheme.typography.headlineSmall)
            Text("Your history, at a glance", style = MaterialTheme.typography.bodySmall, color = AmalColors.TextSubtle)
        }
        Segmented(Range.entries, range, { it.label }) { range = it }

        val rangePages = data?.pages?.filterKeys { it in from..today }?.values?.sum() ?: 0
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Kpi("Avg score", data?.avg?.let { "${(it * 100).roundToInt()}%" } ?: "–", "last ${range.days} days", Modifier.weight(1f))
            Kpi("Best streak", "${cache.values.maxOfOrNull { it.overallStreak } ?: 0}", "days at 70%+", Modifier.weight(1f))
            Kpi("Quran", "$rangePages", "pages", Modifier.weight(1f))
        }

        Card("Daily score", "Line is each day, dashes the 7-day average") {
            TrendChart(cache, maxOf(s.startDate, today.minusDays(maxOf(range.days, 14) - 1)), today)
        }

        val weeks = if (range == Range.YEAR) 53 else 12
        Card("Consistency", "Last $weeks weeks, one square a day") {
            Heatmap(cache, s.engine.weekStartOf(today).minusWeeks(weeks - 1L), weeks, today, s.startDate)
            Legend(listOf("Low" to AmalColors.Glow.copy(alpha = 0.2f), "Full day" to AmalColors.Glow, "Excused" to Excused.copy(alpha = 0.6f)))
        }

        Card("Salah quality", "${if (s.scale == SalahProfile.MOSQUE) "Mosque" else "Home"} scale, share of prayers") {
            val tiers = SalahTier.forProfile(s.scale)
            val salah = data?.salah.orEmpty()
            if (salah.values.all { it.isEmpty() }) Empty("No prayers in this range yet.")
            else {
                Prayer.entries.forEach { p ->
                    val counts = salah[p] ?: return@forEach
                    val total = counts.values.sum().coerceAtLeast(1)
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(p.displayName, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(64.dp))
                        Row(Modifier.weight(1f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(AmalColors.GlassFill)) {
                            tiers.forEach { t ->
                                val n = counts[t] ?: 0
                                if (n > 0) Box(Modifier.weight(n.toFloat() / total).height(12.dp).background(tierColor(t)))
                            }
                            val rest = total - tiers.sumOf { counts[it] ?: 0 }
                            if (rest > 0) Spacer(Modifier.weight(rest.toFloat() / total))
                        }
                    }
                }
                Legend(tiers.map { tierLabel(it, s.scale) to tierColor(it) })
            }
        }

        Card("By category", "Completion in this range") {
            val cats = data?.categories.orEmpty()
            if (cats.isEmpty()) Empty("Nothing due in this range yet.")
            cats.entries.sortedBy { it.key.ordinal }.forEach { (c, f) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(c.displayName, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(64.dp))
                    MeterBar(f.toFloat(), if (f >= 0.8) AmalColors.Glow else if (f >= 0.5) AmalColors.Gold else AmalColors.Sky, Modifier.weight(1f))
                    Text("${(f * 100).roundToInt()}%", style = MaterialTheme.typography.bodySmall, color = AmalColors.TextSecondary, modifier = Modifier.width(44.dp).padding(start = 8.dp))
                }
            }
        }

        val k = data?.khatm
        Card("Quran khatm", k?.let {
            "${it.pagesInto} of ${Badges.KHATM_PAGES} pages" + (if (it.completed > 0) " · ${it.completed} completed" else "") +
                (it.daysLeft?.takeIf { d -> d <= 3650 }?.let { d -> " · about $d days to finish at your pace" } ?: "")
        } ?: "") {
            MeterBar((k?.pagesInto ?: 0).toFloat() / Badges.KHATM_PAGES, AmalColors.Sky, height = 12.dp)
            Spacer(Modifier.height(12.dp))
            Text("Pages per day", style = MaterialTheme.typography.labelSmall, color = AmalColors.TextSubtle)
            PagesChart(data?.pages.orEmpty(), maxOf(s.startDate, today.minusDays(maxOf(range.days, 14) - 1)), today)
        }

        GroupComparison(vm)
    }
}

@Composable
private fun GroupComparison(vm: MainViewModel) {
    val groups by vm.groups.groups.collectAsStateWithLifecycle()
    if (groups.isEmpty()) return
    var gid by rememberSaveable { mutableStateOf<String?>(null) }
    val g = groups.firstOrNull { it.id == gid } ?: groups.first()
    val version by vm.groups.dataVersion.collectAsStateWithLifecycle(null)
    val series by produceState<List<Pair<MemberView, List<Pair<LocalDate, Double?>>>>?>(null, g.id, version) {
        value = runCatching { vm.groups.weeklyScores(g.id, 8) }.getOrDefault(emptyList())
    }
    Card("Group comparison", "${g.group.name}, weekly score over 8 weeks") {
        if (groups.size > 1) Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            groups.forEach { Chip(it.group.name, it.id == g.id) { gid = it.id } }
        }
        val list = series
        if (list == null) Empty("Scoring…")
        else {
            LinesChart(list.map { it.second.map { p -> p.second } }, MEMBER_COLORS)
            Legend(list.mapIndexed { i, (m, _) -> (m.name + if (m.isMe) " (you)" else "") to MEMBER_COLORS[i % MEMBER_COLORS.size] })
        }
    }
}

// ---------------------------------------------------------------- pieces

@Composable
private fun Card(title: String, subtitle: String, content: @Composable () -> Unit) {
    GlassCard {
        Text(title, style = MaterialTheme.typography.titleSmall)
        if (subtitle.isNotEmpty()) Text(subtitle, style = MaterialTheme.typography.labelSmall, color = AmalColors.TextSubtle, modifier = Modifier.padding(bottom = 10.dp))
        content()
    }
}

@Composable
private fun Kpi(label: String, value: String, sub: String, modifier: Modifier) {
    Column(modifier.glass().padding(12.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = AmalColors.TextSubtle)
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(sub, style = MaterialTheme.typography.labelSmall, color = AmalColors.TextFaint)
    }
}

@Composable
private fun Empty(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, color = AmalColors.TextSubtle)

@Composable
private fun Legend(items: List<Pair<String, Color>>) {
    FlowRow(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEach { (label, c) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(c))
                Text(label, style = MaterialTheme.typography.labelSmall, color = AmalColors.TextMuted)
            }
        }
    }
}

/** Daily score with its 7-day average; excused days get a moon-blue dot at their credited score. */
@Composable
private fun TrendChart(cache: Map<LocalDate, DayScoreEntity>, from: LocalDate, to: LocalDate) {
    val days = generateSequence(from) { it.plusDays(1) }.takeWhile { it <= to }.toList()
    val values = days.map { cache[it]?.score }
    val avg = Stats.movingAverage(values)
    val last = values.lastOrNull { it != null }
    val desc = "Daily score from ${from.format(DAY)} to ${to.format(DAY)}" + (last?.let { ", latest ${(it * 100).roundToInt()} percent" } ?: "")
    Canvas(Modifier.fillMaxWidth().height(140.dp).semantics { contentDescription = desc }) {
        val n = (days.size - 1).coerceAtLeast(1)
        fun x(i: Int) = size.width * i / n
        fun y(v: Double) = (size.height - 8f) * (1f - v.toFloat()) + 4f
        listOf(0.0, 0.5, 1.0).forEach { g -> drawLine(Color.White.copy(alpha = 0.07f), Offset(0f, y(g)), Offset(size.width, y(g)), 1f) }
        val main = linePath(values, ::x, ::y)
        drawPath(linePath(avg, ::x, ::y), AmalColors.Gold.copy(alpha = 0.8f), style = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))))
        drawPath(main, AmalColors.Glow, style = Stroke(5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        values.forEachIndexed { i, v ->
            if (v != null && cache[days[i]]?.excused == true) drawCircle(Excused, 7f, Offset(x(i), y(v)))
        }
        val li = values.indexOfLast { it != null }
        if (li >= 0) {
            drawCircle(Color.White, 8f, Offset(x(li), y(values[li]!!)))
            drawCircle(AmalColors.Glow, 8f, Offset(x(li), y(values[li]!!)), style = Stroke(4f))
        }
    }
}

/** A polyline that lifts the pen over days with nothing due. */
private fun linePath(avg: List<Double?>, x: (Int) -> Float, y: (Double) -> Float) = Path().apply {
    var pen = false
    avg.forEachIndexed { i, v ->
        if (v == null) { pen = false; return@forEachIndexed }
        if (pen) lineTo(x(i), y(v)) else moveTo(x(i), y(v))
        pen = true
    }
}

/** One column per week, one row per weekday, from [firstWeek]. */
@Composable
private fun Heatmap(cache: Map<LocalDate, DayScoreEntity>, firstWeek: LocalDate, weeks: Int, today: LocalDate, start: LocalDate) {
    val full = cache.filterKeys { it >= firstWeek }.values.count { (it.score ?: 0.0) >= 0.999 }
    Canvas(Modifier.fillMaxWidth().height(if (weeks > 20) 70.dp else 130.dp).semantics { contentDescription = "Consistency over $weeks weeks: $full full days" }) {
        val gap = if (weeks > 20) 2f else 5f
        val cw = (size.width - gap * (weeks - 1)) / weeks
        val ch = (size.height - gap * 6) / 7
        for (w in 0 until weeks) for (d in 0 until 7) {
            val day = firstWeek.plusDays(w * 7L + d)
            val row = cache[day]
            val c = when {
                day > today || day < start -> Color.White.copy(alpha = 0.03f)
                row?.excused == true -> Excused.copy(alpha = 0.45f)
                row?.score == null -> Color.White.copy(alpha = 0.06f)
                else -> AmalColors.Glow.copy(alpha = 0.1f + 0.85f * row.score.toFloat())
            }
            drawRoundRect(c, Offset(w * (cw + gap), d * (ch + gap)), Size(cw, ch), CornerRadius(minOf(cw, ch) * 0.25f))
        }
    }
}

@Composable
private fun PagesChart(pages: Map<LocalDate, Int>, from: LocalDate, to: LocalDate) {
    val days = generateSequence(from) { it.plusDays(1) }.takeWhile { it <= to }.toList()
    val max = days.maxOfOrNull { pages[it] ?: 0 }?.coerceAtLeast(1) ?: 1
    val total = days.sumOf { pages[it] ?: 0 }
    Canvas(Modifier.fillMaxWidth().height(60.dp).padding(top = 6.dp).semantics { contentDescription = "$total Quran pages from ${from.format(DAY)} to ${to.format(DAY)}" }) {
        val bw = size.width / days.size.coerceAtLeast(1)
        days.forEachIndexed { i, d ->
            val h = size.height * (pages[d] ?: 0) / max
            if (h > 0) drawRoundRect(
                Brush.verticalGradient(listOf(AmalColors.SkyLight, AmalColors.SkyDeep), startY = size.height - h, endY = size.height),
                Offset(i * bw + bw * 0.15f, size.height - h), Size(bw * 0.7f, h), CornerRadius(bw * 0.2f),
            )
        }
        drawLine(Color.White.copy(alpha = 0.1f), Offset(0f, size.height), Offset(size.width, size.height), 1f)
    }
}

@Composable
private fun LinesChart(series: List<List<Double?>>, colors: List<Color>) {
    Canvas(Modifier.fillMaxWidth().height(140.dp).semantics { contentDescription = "Weekly scores of ${series.size} members" }) {
        val n = ((series.maxOfOrNull { it.size } ?: 1) - 1).coerceAtLeast(1)
        fun x(i: Int) = size.width * i / n
        fun y(v: Double) = (size.height - 8f) * (1f - v.toFloat()) + 4f
        listOf(0.0, 0.5, 1.0).forEach { g -> drawLine(Color.White.copy(alpha = 0.07f), Offset(0f, y(g)), Offset(size.width, y(g)), 1f) }
        series.forEachIndexed { si, vals ->
            val c = colors[si % colors.size]
            drawPath(linePath(vals, ::x, ::y), c, style = Stroke(4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            vals.forEachIndexed { i, v -> if (v != null) drawCircle(c, 5f, Offset(x(i), y(v))) }
        }
    }
}
