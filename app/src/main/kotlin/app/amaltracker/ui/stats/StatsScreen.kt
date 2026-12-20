package app.amaltracker.ui.stats

import app.amaltracker.i18n.tr
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
import app.amaltracker.ui.common.Glyph
import app.amaltracker.ui.common.GlyphIcon
import app.amaltracker.ui.common.Segmented
import app.amaltracker.ui.common.Sky
import app.amaltracker.ui.common.SkyColumn
import app.amaltracker.ui.common.SkyHeader
import app.amaltracker.ui.theme.AmalRadii
import app.amaltracker.ui.theme.AmalSpacing
import app.amaltracker.ui.theme.PillShape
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

// Getters, not vals: the palette changes with the chosen theme.
internal val Excused get() = AmalColors.rest
private val MEMBER_COLORS get() = listOf(AmalColors.accent, AmalColors.warm, AmalColors.rest, Color(0xFFFF8FB8), AmalColors.accent2, Color(0xFFF27A6B))
private val DAY: DateTimeFormatter get() = DateTimeFormatter.ofPattern("d MMM", app.amaltracker.i18n.I18n.locale)

internal fun tierColor(t: SalahTier): Color = when (t) {
    SalahTier.BEST -> AmalColors.accent
    SalahTier.VERY_GOOD -> AmalColors.accent2
    SalahTier.GOOD -> AmalColors.rest
    SalahTier.ALONE_ON_TIME -> Color(0xFFB7B0F0)
    SalahTier.QADA -> AmalColors.warm
    SalahTier.MISSED -> AmalColors.line
}

internal fun tierLabel(t: SalahTier, scale: SalahProfile) = when (scale) {
    SalahProfile.MOSQUE -> when (t) { SalahTier.BEST -> tr("Takbir-e-ula"); SalahTier.VERY_GOOD -> tr("Jamaat"); SalahTier.GOOD -> tr("Masbuq"); SalahTier.ALONE_ON_TIME -> tr("Alone"); SalahTier.QADA -> tr("Qada"); SalahTier.MISSED -> tr("Missed") }
    SalahProfile.HOME -> when (t) { SalahTier.BEST -> tr("Early"); SalahTier.VERY_GOOD -> tr("On time"); SalahTier.GOOD -> tr("Late"); SalahTier.QADA -> tr("Qada"); SalahTier.MISSED -> tr("Missed"); else -> t.name }
}

/**
 * Am I improving, where am I weak, and how do I compare with my group.
 * Everything reads from this phone, so it works offline. Excused days show
 * their credited score in blue, never as zero.
 */
@Composable
fun StatsScreen(s: Snapshot, cache: Map<LocalDate, DayScoreEntity>, vm: MainViewModel, sky: Sky) {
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

    SkyColumn(sky, 138.dp) {
        SkyHeader(sky, tr("Stats"), tr("Your history, at a glance"))
        Column(Modifier.padding(horizontal = AmalSpacing.screen), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Segmented(Range.entries, range, { tr(it.label) }) { range = it }

            val rangePages = data?.pages?.filterKeys { it in from..today }?.values?.sum() ?: 0
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Kpi(Glyph.Bars, tr("Avg score"), data?.avg?.let { "${(it * 100).roundToInt()}%" } ?: "–", tr("last {0} days", range.days), Modifier.weight(1f))
                Kpi(Glyph.Flame, tr("Best streak"), "${cache.values.maxOfOrNull { it.overallStreak } ?: 0}", tr("days at 70%+"), Modifier.weight(1f))
                Kpi(Glyph.Book, tr("Quran"), "$rangePages", tr("pages"), Modifier.weight(1f))
            }

            Card(tr("Daily score"), tr("Line is each day, dashes the 7-day average")) {
                TrendChart(cache, maxOf(s.startDate, today.minusDays(maxOf(range.days, 14) - 1)), today)
            }

            val weeks = if (range == Range.YEAR) 53 else 12
            Card(tr("Consistency"), tr("Last {0} weeks, one square a day", weeks)) {
                Heatmap(cache, s.engine.weekStartOf(today).minusWeeks(weeks - 1L), weeks, today, s.startDate)
                Legend(listOf(tr("Low") to AmalColors.accent.copy(alpha = 0.25f), tr("Full day") to AmalColors.accent, tr("Excused") to Excused.copy(alpha = 0.6f)))
            }

            Card(tr("Salah quality"), if (s.scale == SalahProfile.MOSQUE) tr("Mosque scale, share of prayers") else tr("Home scale, share of prayers")) {
                val tiers = SalahTier.forProfile(s.scale)
                val salah = data?.salah.orEmpty()
                if (salah.values.all { it.isEmpty() }) Empty(tr("No prayers in this range yet."))
                else {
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
                    Legend(tiers.map { tierLabel(it, s.scale) to tierColor(it) })
                }
            }

            Card(tr("By category"), tr("Completion in this range")) {
                val cats = data?.categories.orEmpty()
                if (cats.isEmpty()) Empty(tr("Nothing due in this range yet."))
                cats.entries.sortedBy { it.key.ordinal }.forEach { (c, f) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(c.displayName, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(64.dp))
                        MeterBar(f.toFloat(), if (f >= 0.8) null else if (f >= 0.5) AmalColors.warm else AmalColors.rest, Modifier.weight(1f))
                        Text("${(f * 100).roundToInt()}%", style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2, modifier = Modifier.width(44.dp).padding(start = 8.dp))
                    }
                }
            }

            val k = data?.khatm
            Card(tr("Quran khatm"), k?.let {
                tr("{0} of {1} pages", it.pagesInto, Badges.KHATM_PAGES) + (if (it.completed > 0) tr(" · {0} completed", it.completed) else "") +
                    (it.daysLeft?.takeIf { d -> d <= 3650 }?.let { d -> tr(" · about {0} days to finish at your pace", d) } ?: "")
            } ?: "") {
                MeterBar((k?.pagesInto ?: 0).toFloat() / Badges.KHATM_PAGES, AmalColors.rest, height = 12.dp)
                Spacer(Modifier.height(12.dp))
                Text(tr("Pages per day"), style = MaterialTheme.typography.labelSmall, color = AmalColors.ink2)
                PagesChart(data?.pages.orEmpty(), maxOf(s.startDate, today.minusDays(maxOf(range.days, 14) - 1)), today)
            }

            GroupComparison(vm)
        }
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
    Card(tr("Group comparison"), tr("{0}, weekly score over 8 weeks", g.group.name)) {
        if (groups.size > 1) Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            groups.forEach { Chip(it.group.name, it.id == g.id) { gid = it.id } }
        }
        val list = series
        if (list == null) Empty(tr("Scoring…"))
        else {
            LinesChart(list.map { it.second.map { p -> p.second } }, MEMBER_COLORS)
            Legend(list.mapIndexed { i, (m, _) -> (m.name + if (m.isMe) tr(" (you)") else "") to MEMBER_COLORS[i % MEMBER_COLORS.size] })
        }
    }
}

// ---------------------------------------------------------------- pieces

@Composable
internal fun Card(title: String, subtitle: String, content: @Composable () -> Unit) {
    GlassCard {
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (subtitle.isNotEmpty()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2, modifier = Modifier.padding(top = 2.dp, bottom = 12.dp))
        content()
    }
}

@Composable
internal fun Kpi(glyph: Glyph, label: String, value: String, sub: String, modifier: Modifier) {
    Column(modifier.glass(RoundedCornerShape(AmalRadii.Row)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            GlyphIcon(glyph, size = 14.dp, color = AmalColors.accent, stroke = 2.2f)
            Text(label, style = MaterialTheme.typography.labelSmall, color = AmalColors.ink2, maxLines = 1)
        }
        Text(value, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Normal))
        Text(sub, style = MaterialTheme.typography.labelSmall, color = AmalColors.ink3, maxLines = 1)
    }
}

@Composable
internal fun Empty(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)

@Composable
internal fun Legend(items: List<Pair<String, Color>>) {
    FlowRow(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEach { (label, c) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(c))
                Text(label, style = MaterialTheme.typography.labelSmall, color = AmalColors.ink2)
            }
        }
    }
}

/** Daily score with its 7-day average; excused days get a moon-blue dot at their credited score. */
@Composable
internal fun TrendChart(cache: Map<LocalDate, DayScoreEntity>, from: LocalDate, to: LocalDate) {
    val days = generateSequence(from) { it.plusDays(1) }.takeWhile { it <= to }.toList()
    val values = days.map { cache[it]?.score }
    val avg = Stats.movingAverage(values)
    val last = values.lastOrNull { it != null }
    val desc = tr("Daily score from {0} to {1}", from.format(DAY), to.format(DAY)) + (last?.let { tr(", latest {0} percent", (it * 100).roundToInt()) } ?: "")
    val p = AmalColors
    Canvas(Modifier.fillMaxWidth().height(150.dp).semantics { contentDescription = desc }) {
        val n = (days.size - 1).coerceAtLeast(1)
        fun x(i: Int) = size.width * i / n
        fun y(v: Double) = (size.height - 10f) * (1f - v.toFloat()) + 5f
        listOf(0.0, 0.5, 1.0).forEach { g -> drawLine(p.line, Offset(0f, y(g)), Offset(size.width, y(g)), 1f) }
        val main = linePath(values, ::x, ::y)
        // Soft area under the line, as the template's charts.
        areaPaths(values, ::x, ::y, size.height).forEach { drawPath(it, Brush.verticalGradient(listOf(p.accent.copy(alpha = 0.28f), p.accent.copy(alpha = 0f)))) }
        drawPath(linePath(avg, ::x, ::y), p.warm.copy(alpha = 0.85f), style = Stroke(2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))))
        drawPath(main, Brush.horizontalGradient(listOf(p.accent2, p.accent)), style = Stroke(6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        values.forEachIndexed { i, v ->
            if (v != null && cache[days[i]]?.excused == true) drawCircle(Excused, 7f, Offset(x(i), y(v)))
        }
        val li = values.indexOfLast { it != null }
        if (li >= 0) {
            drawCircle(p.accent.copy(alpha = 0.25f), 18f, Offset(x(li), y(values[li]!!)))
            drawCircle(p.bg, 8f, Offset(x(li), y(values[li]!!)))
            drawCircle(p.accent, 8f, Offset(x(li), y(values[li]!!)), style = Stroke(4f))
        }
    }
}

/** The filled areas under each unbroken run of [values]. */
private fun areaPaths(values: List<Double?>, x: (Int) -> Float, y: (Double) -> Float, bottom: Float): List<Path> {
    val out = mutableListOf<Path>()
    var i = 0
    while (i < values.size) {
        if (values[i] == null) { i++; continue }
        val start = i
        val path = Path().apply { moveTo(x(i), bottom) }
        while (i < values.size && values[i] != null) { path.lineTo(x(i), y(values[i]!!)); i++ }
        path.lineTo(x(i - 1), bottom)
        path.close()
        if (i - start > 1) out += path
    }
    return out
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
internal fun Heatmap(
    cache: Map<LocalDate, DayScoreEntity>, firstWeek: LocalDate, weeks: Int, today: LocalDate, start: LocalDate,
    selected: LocalDate? = null, onDay: ((LocalDate) -> Unit)? = null,
) {
    val full = cache.filterKeys { it >= firstWeek }.values.count { (it.score ?: 0.0) >= 0.999 }
    val p = AmalColors
    val gapFor = { w: Int -> if (w > 20) 2f else 5f }
    val tap = if (onDay == null) Modifier else Modifier.pointerInput(firstWeek, weeks) {
        detectTapGestures { o ->
            val gap = gapFor(weeks)
            val w = (o.x / ((size.width + gap) / weeks)).toInt().coerceIn(0, weeks - 1)
            val d = (o.y / ((size.height + gap) / 7)).toInt().coerceIn(0, 6)
            val day = firstWeek.plusDays(w * 7L + d)
            if (day in start..today) onDay(day)
        }
    }
    Canvas(Modifier.fillMaxWidth().height(if (weeks > 20) 70.dp else 130.dp).then(tap).semantics { contentDescription = tr("Consistency over {0} weeks: {1} full days", weeks, full) }) {
        val gap = gapFor(weeks)
        val cw = (size.width - gap * (weeks - 1)) / weeks
        val ch = (size.height - gap * 6) / 7
        for (w in 0 until weeks) for (d in 0 until 7) {
            val day = firstWeek.plusDays(w * 7L + d)
            val row = cache[day]
            val c = when {
                day > today || day < start -> p.surface2.copy(alpha = 0.35f)
                row?.excused == true -> p.rest.copy(alpha = 0.45f)
                row?.score == null -> p.surface2
                else -> p.accent.copy(alpha = 0.15f + 0.85f * row.score.toFloat())
            }
            drawRoundRect(c, Offset(w * (cw + gap), d * (ch + gap)), Size(cw, ch), CornerRadius(minOf(cw, ch) * 0.3f))
            if (day == selected) drawRoundRect(p.ink, Offset(w * (cw + gap), d * (ch + gap)), Size(cw, ch), CornerRadius(minOf(cw, ch) * 0.3f), style = Stroke(3f))
        }
    }
}

@Composable
private fun PagesChart(pages: Map<LocalDate, Int>, from: LocalDate, to: LocalDate) {
    val days = generateSequence(from) { it.plusDays(1) }.takeWhile { it <= to }.toList()
    val max = days.maxOfOrNull { pages[it] ?: 0 }?.coerceAtLeast(1) ?: 1
    val total = days.sumOf { pages[it] ?: 0 }
    val p = AmalColors
    Canvas(Modifier.fillMaxWidth().height(64.dp).padding(top = 6.dp).semantics { contentDescription = tr("{0} Quran pages from {1} to {2}", total, from.format(DAY), to.format(DAY)) }) {
        val bw = size.width / days.size.coerceAtLeast(1)
        days.forEachIndexed { i, d ->
            val h = size.height * (pages[d] ?: 0) / max
            if (h > 0) drawRoundRect(
                Brush.verticalGradient(listOf(p.rest, p.rest.copy(alpha = 0.45f)), startY = size.height - h, endY = size.height),
                Offset(i * bw + bw * 0.15f, size.height - h), Size(bw * 0.7f, h), CornerRadius(bw * 0.2f),
            )
        }
        drawLine(p.line, Offset(0f, size.height), Offset(size.width, size.height), 1f)
    }
}

@Composable
private fun LinesChart(series: List<List<Double?>>, colors: List<Color>) {
    val grid = AmalColors.line
    Canvas(Modifier.fillMaxWidth().height(140.dp).semantics { contentDescription = tr("Weekly scores of {0} members", series.size) }) {
        val n = ((series.maxOfOrNull { it.size } ?: 1) - 1).coerceAtLeast(1)
        fun x(i: Int) = size.width * i / n
        fun y(v: Double) = (size.height - 8f) * (1f - v.toFloat()) + 4f
        listOf(0.0, 0.5, 1.0).forEach { g -> drawLine(grid, Offset(0f, y(g)), Offset(size.width, y(g)), 1f) }
        series.forEachIndexed { si, vals ->
            val c = colors[si % colors.size]
            drawPath(linePath(vals, ::x, ::y), c, style = Stroke(4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            vals.forEachIndexed { i, v -> if (v != null) drawCircle(c, 5f, Offset(x(i), y(v))) }
        }
    }
}
