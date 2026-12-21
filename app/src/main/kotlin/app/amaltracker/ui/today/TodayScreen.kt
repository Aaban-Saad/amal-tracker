package app.amaltracker.ui.today

import app.amaltracker.i18n.digits
import app.amaltracker.i18n.tr
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import app.amaltracker.ui.common.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import app.amaltracker.domain.DayPrayerTimes
import app.amaltracker.ui.common.Orb
import java.time.Duration
import java.time.LocalDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.amaltracker.data.local.DayScoreEntity
import app.amaltracker.data.repo.Snapshot
import app.amaltracker.domain.Category
import app.amaltracker.domain.GrowthStage
import app.amaltracker.domain.NafsMood
import app.amaltracker.domain.TrackingType
import app.amaltracker.ui.MainViewModel
import app.amaltracker.ui.common.AmalTile
import app.amaltracker.ui.common.Banner
import app.amaltracker.ui.common.Glyph
import app.amaltracker.ui.common.GlyphIcon
import app.amaltracker.ui.common.IconTile
import app.amaltracker.ui.common.InfoCard
import app.amaltracker.ui.common.MeterBar
import app.amaltracker.ui.common.OrbWell
import app.amaltracker.ui.common.RoundIconButton
import app.amaltracker.ui.common.SectionTitle
import app.amaltracker.ui.common.Sky
import app.amaltracker.ui.common.SkyScene
import app.amaltracker.ui.common.TickOrb
import app.amaltracker.ui.common.Tone
import app.amaltracker.ui.nafs.NafsIsland
import app.amaltracker.ui.theme.AmalColors
import app.amaltracker.ui.theme.AmalRadii
import app.amaltracker.ui.theme.PillShape
import app.amaltracker.ui.common.SkyColumn
import app.amaltracker.ui.theme.accentBrush
import app.amaltracker.ui.theme.boxShadow
import app.amaltracker.ui.theme.glass
import app.amaltracker.ui.theme.press
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

// Bangla weekday names are long: the short one keeps the header date on one line.
private val DAY_TITLE: DateTimeFormatter get() = DateTimeFormatter.ofPattern(if (app.amaltracker.i18n.I18n.lang == app.amaltracker.i18n.Lang.BN) "EEE, d MMM" else "EEEE, d MMM", app.amaltracker.i18n.I18n.locale)
private val STRIP_DOW: DateTimeFormatter get() = DateTimeFormatter.ofPattern("EEE", app.amaltracker.i18n.I18n.locale)
private val DOW: DateTimeFormatter get() = DateTimeFormatter.ofPattern("EEEE", app.amaltracker.i18n.I18n.locale)

@Composable
fun TodayScreen(
    s: Snapshot,
    cache: Map<LocalDate, DayScoreEntity>,
    vm: MainViewModel,
    sky: Sky,
    onNewAmal: () -> Unit,
    onOpenQalb: () -> Unit,
    onQibla: () -> Unit,
) {
    // One tick a second, only while Today is on screen. The page itself rebuilds once a minute
    // (so "in 2h 5m" and "Now" stay right); only the waqt timer reads every tick.
    val clock = remember(s) { secondTicks(s::now) }.collectAsStateWithLifecycle(initialValue = s.now())
    val minute by remember { derivedStateOf { clock.value.truncatedTo(ChronoUnit.MINUTES) } }
    val today = s.today(minute)
    var dateText by rememberSaveable { mutableStateOf(today.toString()) }
    // The amal day can be a day before the start date (a city whose Fajr comes later than here): never let the range invert.
    val first = minOf(s.startDate, today)
    val date = LocalDate.parse(dateText).coerceIn(first, today)
    val model = remember(s, date, cache, minute) { buildToday(s, date, cache) }
    var salahFor by remember { mutableStateOf<SalahCard?>(null) }
    var countFor by remember { mutableStateOf<AmalRow?>(null) }
    var showCalendar by remember { mutableStateOf(false) }
    val update by vm.updatePrompt.collectAsStateWithLifecycle()
    val uri = LocalUriHandler.current

    SkyColumn(sky, 330.dp) {
        Hero(s, model, sky, clock, onNewAmal = onNewAmal, onCalendar = { showCalendar = true }, onOpenQalb = onOpenQalb, onQibla = onQibla)
        DateStrip(first, today, date, cache) { dateText = it.toString() }

        update?.let { u ->
            UpdatePromptCard(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                onDownload = { uri.openUri(u.downloadUrl); vm.updateDownloading() },
                onLater = vm::updateLater,
            )
        }

        if (!model.isToday) {
            Banner(
                Glyph.Edit, tr("Changes are marked logged later"), Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                title = tr("Editing {0}", date.format(DAY_TITLE)), tone = Tone.Warm,
                action = tr("Back to today"), onAction = { dateText = today.toString() },
            )
        }

        if (model.excusedDay) {
            Banner(
                Glyph.Moon, tr("Excused amals count at your usual level, and your streak is kept. Replacement amals can lift the day further."),
                Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp), title = tr("Excused day"), tone = Tone.Rest,
            ) {
                Text(
                    "فَإِنَّ مَعَ الْعُسْرِ يُسْرًا", fontSize = 20.sp, color = AmalColors.onRestSoft,
                    style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Rtl),
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                )
                Text(tr("Surely with hardship comes ease. (94:5)"), style = MaterialTheme.typography.labelSmall, color = AmalColors.onRestSoft)
            }
        }

        if (model.salah.isNotEmpty()) {
            SectionTitle(
                tr("Salah"), Modifier.padding(horizontal = 20.dp),
                trailing = if (model.excusedDay) tr("Excused") else tr("{0} of {1}", model.salah.count { it.log?.tier != null && it.log.tier != "MISSED" }, model.salah.size),
            )
            // The prayer that matters now glows: the one in its time and not yet logged, else the next one.
            val glowing = if (!model.isToday || model.excusedDay) null
            else model.salah.firstOrNull { it.now && it.log?.tier == null } ?: model.salah.firstOrNull { it.log?.tier == null && it.upcoming }
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                model.salah.forEach { card -> SalahTile(card, card == glowing, Modifier.weight(1f)) { salahFor = card } }
            }
        }

        model.times?.let { t ->
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SunTime(Glyph.Sunrise, tr("Sunrise"), t.sunrise)
                SunTime(Glyph.Sunset, tr("Sunset"), t.sunset)
            }
        }

        if (model.replacements.isNotEmpty()) {
            SectionTitle(tr("For your excused day"), Modifier.padding(horizontal = 20.dp), trailing = tr("Optional"))
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                model.replacements.forEach { row -> AmalRowView(row, onPlusOne = plusOne(row, date, vm)) { onRowTap(row, date, vm) { countFor = it } } }
            }
        }

        model.groups.forEach { (category, rows) ->
            val title = if (category == Category.SALAH && model.salah.isNotEmpty()) tr("More salah") else category.displayName
            SectionTitle(title, Modifier.padding(horizontal = 20.dp), trailing = tr("{0} of {1}", rows.count { it.done }, rows.size))
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { row -> AmalRowView(row, onPlusOne = plusOne(row, date, vm)) { onRowTap(row, date, vm) { countFor = it } } }
            }
        }

        if (model.salah.isEmpty() && model.groups.isEmpty()) {
            Box(Modifier.padding(16.dp)) {
                InfoCard(Glyph.Leaf, tr("Nothing is due on this day"), tr("Add the amals you want to keep with the + button at the top."))
            }
        }
    }

    salahFor?.let { card ->
        SalahSheet(s, card, date, vm, onDismiss = { salahFor = null })
    }
    countFor?.let { row ->
        CountSheet(row, date, vm, onDismiss = { countFor = null })
    }
    if (showCalendar) {
        JumpToDateDialog(first, today, date, onPick = { dateText = it.toString() }, onDismiss = { showCalendar = false })
    }
}

/** Shown on Today when GitHub has a newer version, so people don't have to find it on Profile. */
@Composable
private fun UpdatePromptCard(modifier: Modifier, onDownload: () -> Unit, onLater: () -> Unit) {
    Column(modifier.fillMaxWidth().glass().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTile(Glyph.Download, tint = AmalColors.onAccentSoft, background = AmalColors.accentSoft)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tr("A new version is ready"), style = MaterialTheme.typography.titleMedium)
                Text(
                    tr("Download it, then open the file to install over this one. Your amals stay."),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp), color = AmalColors.ink2,
                )
            }
        }
        // Small pills sized to their text, so neither label wraps on a narrow phone.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            CompactPill(tr("Later"), primary = false, onClick = onLater)
            CompactPill(tr("Download"), primary = true, onClick = onDownload)
        }
    }
}

@Composable
private fun CompactPill(text: String, primary: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 44.dp)
            .press(role = Role.Button, onClick = onClick)
            .clip(PillShape)
            .then(
                if (primary) Modifier.background(accentBrush())
                else Modifier.background(AmalColors.surface2).border(1.dp, AmalColors.glassLine, PillShape),
            )
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false,
            color = if (primary) AmalColors.onAccent else AmalColors.ink,
        )
    }
}

private fun onRowTap(row: AmalRow, date: LocalDate, vm: MainViewModel, openCount: (AmalRow) -> Unit) {
    if (row.isQuota || row.amal.trackingType == TrackingType.COUNT || row.amal.trackingType == TrackingType.DURATION) {
        openCount(row)
    } else {
        val id = row.amal.id
        vm.act { if (row.done) clear(id, date) else setValue(id, date, 1) }
    }
}

/** Counts and quotas get a +1 button on their row; minutes open the sheet instead. */
private fun plusOne(row: AmalRow, date: LocalDate, vm: MainViewModel): (() -> Unit)? =
    if (row.isQuota || row.amal.trackingType == TrackingType.COUNT) {
        { val id = row.amal.id; val v = (row.log?.value ?: 0) + 1; vm.act { setValue(id, date, v) } }
    } else null

/**
 * The sky scene at the top of Today: greeting and date, the day's score on
 * the left, and the qalb tree floating over the hills on the right.
 */
@Composable
private fun Hero(s: Snapshot, m: TodayModel, sky: Sky, clock: State<LocalDateTime>, onNewAmal: () -> Unit, onCalendar: () -> Unit, onOpenQalb: () -> Unit, onQibla: () -> Unit) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    // The hero flows top to bottom (a long date or wrapped chips push it taller) and the tree
    // shrinks with the screen, so narrow phones (360dp) don't overlap text and tree.
    BoxWithConstraints(Modifier.fillMaxWidth().heightIn(min = top + 330.dp)) {
        val treeW = (maxWidth * 0.48f).coerceAtMost(196.dp)
        val textW = maxWidth - treeW - 16.dp
        SkyScene(sky, Modifier.matchParentSize(), moon = Offset(214f, 146f), moonR = 16f, mosqueX = 200f, mosqueY = 120f, mosqueScale = 0.72f)

        val mood = NafsMood.fromHealth(m.health.roundToInt())
        val stage = GrowthStage.forLevel(m.level)
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = 4.dp, y = top + 104.dp)
                .width(treeW)
                .press(label = tr("Open your qalb"), role = Role.Button, scale = 0.97f, onClick = onOpenQalb),
        ) {
            NafsIsland(mood = mood, modifier = Modifier.fillMaxWidth(), stage = stage, resting = m.excusedDay, lantern = stage.hasLantern)
        }

        Column(Modifier.padding(top = top + 10.dp, start = 20.dp, bottom = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(end = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Assalamu alaikum, {0}", s.profile.displayName), style = MaterialTheme.typography.bodyMedium, color = sky.ink2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    BasicText(
                        digits(m.date.format(DAY_TITLE)), style = MaterialTheme.typography.headlineSmall.copy(color = sky.ink), maxLines = 1,
                        autoSize = TextAutoSize.StepBased(16.sp, MaterialTheme.typography.headlineSmall.fontSize),
                    )
                    m.hijri?.let { Text(it.toString(), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp), color = sky.ink2, maxLines = 1) }
                }
                RoundIconButton(Glyph.Compass, tr("Qibla"), sky = sky, onClick = onQibla)
                RoundIconButton(Glyph.Calendar, tr("Pick a date"), sky = sky, onClick = onCalendar)
                RoundIconButton(Glyph.Plus, tr("New amal"), sky = sky, onClick = onNewAmal)
            }
            val times = m.times
            if (m.isToday && times != null) {
                WaqtBlock(m, times, clock, sky, Modifier.padding(top = 2.dp).width(textW.coerceAtMost(190.dp)))
            } else {
                ScoreBlock(m, sky, Modifier.padding(top = 2.dp).width(textW.coerceAtMost(170.dp)))
            }
        }
    }
}

@Composable
private fun ScoreBlock(m: TodayModel, sky: Sky, modifier: Modifier) {
    val target = m.score?.let { (it * 100).roundToInt() }
    val shown by animateIntAsState(target ?: 0, tween(650, easing = FastOutSlowInEasing), label = "score")
    Column(
        modifier.drawBehind {
            if (sky.veil.alpha > 0f) drawCircle(
                Brush.radialGradient(listOf(sky.veil, Color.Transparent), center = center, radius = size.maxDimension * 0.75f),
                radius = size.maxDimension * 0.75f,
            )
        },
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                if (target == null) "–" else "$shown",
                style = MaterialTheme.typography.displayMedium.copy(shadow = Shadow(sky.textGlow, Offset.Zero, 40f)),
                color = sky.ink,
            )
            if (target != null) Text("%", fontSize = 26.sp, color = sky.ink, modifier = Modifier.padding(start = 2.dp, top = 8.dp))
        }
        Text(
            if (m.isToday) tr("Today’s score") else tr("{0}’s score", m.date.format(DOW)),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp), color = sky.ink2, modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            when {
                m.score == null -> tr("Nothing due yet")
                m.score >= 0.999 -> tr("A full day. Alhamdulillah.")
                m.excusedDay -> tr("Rest is part of the path.")
                m.score >= 0.75 -> tr("A strong day so far.")
                else -> tr("A steady day.")
            },
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = sky.ink,
            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
        )
        ChipRow(m, sky, withScore = false)
    }
}

/** The veil behind hero text, so it reads on a bright sky. */
private fun Modifier.veil(sky: Sky) = drawBehind {
    if (sky.veil.alpha > 0f) drawCircle(
        Brush.radialGradient(listOf(sky.veil, Color.Transparent), center = center, radius = size.maxDimension * 0.75f),
        radius = size.maxDimension * 0.75f,
    )
}

/** Streak, done and level in one short row; on today the score leads it as a chip. */
@Composable
private fun ChipRow(m: TodayModel, sky: Sky, withScore: Boolean, modifier: Modifier = Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (withScore) {
            val target = m.score?.let { (it * 100).roundToInt() }
            val shown by animateIntAsState(target ?: 0, tween(650, easing = FastOutSlowInEasing), label = "score")
            SkyPill(sky, null, if (target == null) "–" else "$shown%", tr("Today’s score {0}", pct(m.score) + "%"), strong = true)
        }
        SkyPill(sky, Glyph.Flame, "${m.streak}", tr("Streak {0} days", m.streak))
        SkyPill(sky, Glyph.Leaf, "${m.done}/${m.due}", tr("{0} of {1} done", m.done, m.due))
        SkyPill(sky, Glyph.Star, "${m.level}", tr("Level {0}", m.level))
    }
}

/**
 * Today's hero: the waqt running now, counting down to the second, with its start and end
 * and how far through it we are. Between Sunrise and Dhuhr it counts down to Dhuhr.
 */
@Composable
private fun WaqtBlock(m: TodayModel, times: DayPrayerTimes, clock: State<LocalDateTime>, sky: Sky, modifier: Modifier) {
    Column(modifier.veil(sky)) {
        WaqtTimer(times, clock, sky)
        ChipRow(m, sky, withScore = true, Modifier.padding(top = 12.dp))
    }
}

/** The only part of Today that redraws every second. */
@Composable
private fun WaqtTimer(times: DayPrayerTimes, clock: State<LocalDateTime>, sky: Sky) {
    val now = clock.value
    val w = waqtAt(times, now) ?: return
    val target = if (w.current) w.end else w.start
    val left = Duration.between(now, target).seconds.coerceAtLeast(0)
    val late = w.current && w.lateStart != null && now >= w.lateStart
    val h = left / 3600
    val mm = (left % 3600) / 60
    val ss = left % 60
    val big = if (h > 0) "$h:${"%02d".format(mm)}" else "$mm"
    val (from, to) = if (w.current) w.start to w.end else times.sunrise to w.start
    val f = (Duration.between(from, now).seconds.toFloat() / Duration.between(from, to).seconds.coerceAtLeast(1)).coerceIn(0f, 1f)
    val label = if (w.current) tr("{0} ends in", w.prayer.displayName) else tr("{0} starts in", w.prayer.displayName)

    Column(Modifier.clearAndSetSemantics { contentDescription = digits("$label $big:${"%02d".format(ss)}") }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Orb(Category.SALAH, w.prayer, size = 14.dp)
            Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium), color = sky.ink, maxLines = 1)
            if (late) Text(
                tr("Late"), style = MaterialTheme.typography.labelSmall, color = AmalColors.onWarmSoft,
                modifier = Modifier.clip(PillShape).background(AmalColors.warmSoft).padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
        Row(verticalAlignment = Alignment.Bottom) {
            // Shrinks rather than clips when "12:59" meets a narrow phone.
            BasicText(
                digits(big),
                style = MaterialTheme.typography.displayMedium.copy(color = sky.ink, fontFeatureSettings = "tnum", shadow = Shadow(sky.textGlow, Offset.Zero, 40f)),
                maxLines = 1, autoSize = TextAutoSize.StepBased(28.sp, MaterialTheme.typography.displayMedium.fontSize),
                modifier = Modifier.weight(1f, fill = false),
            )
            Text(
                ":" + "%02d".format(ss),
                style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                color = sky.ink.copy(alpha = 0.72f), maxLines = 1, modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        Text(
            if (w.current) "${w.start.format(TIME_AMPM)} – ${w.end.format(TIME_AMPM)}"
            // Upcoming waqt (only between sunrise and Dhuhr): its own times, not Fajr's past end.
            else tr("Starts {0} · ends {1}", w.start.format(TIME_AMPM).nbsp(), w.end.format(TIME_AMPM).nbsp()),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, fontFeatureSettings = "tnum"), color = sky.ink2,
        )
        Box(Modifier.padding(top = 6.dp).fillMaxWidth(0.95f).height(5.dp).clip(PillShape).background(sky.line)) {
            if (f > 0f) Box(Modifier.fillMaxWidth(f).height(5.dp).background(if (late) AmalColors.warm else sky.ink))
        }
    }
}

/** "2:56 PM" never wraps between the time and PM. */
private fun String.nbsp() = replace(' ', '\u00A0')

@Composable
private fun SunTime(glyph: Glyph, label: String, at: LocalDateTime) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        GlyphIcon(glyph, size = 16.dp, color = AmalColors.accent)
        Text(label, style = MaterialTheme.typography.labelMedium, color = AmalColors.ink2)
        Text(at.format(TIME_AMPM), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = AmalColors.ink)
    }
}

/** Now, then on every whole second. */
private fun secondTicks(now: () -> LocalDateTime) = flow {
    while (true) {
        val t = now()
        emit(t)
        delay(1000L - t.nano / 1_000_000)
    }
}

@Composable
private fun SkyPill(sky: Sky, glyph: Glyph?, text: String, desc: String, strong: Boolean = false) {
    Row(
        Modifier
            .clearAndSetSemantics { contentDescription = desc }
            .glass(PillShape, sky.glass, sky.line)
            .padding(start = if (glyph == null) 10.dp else 8.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null) GlyphIcon(glyph, size = 15.dp, color = sky.ink)
        Text(
            text, color = sky.ink,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = if (strong) 15.sp else 13.sp, fontWeight = if (strong) FontWeight.Bold else FontWeight.Medium, fontFeatureSettings = "tnum"),
        )
    }
}

/** The last 30 days, each with a little bar of its score. */
@Composable
private fun DateStrip(start: LocalDate, today: LocalDate, selected: LocalDate, cache: Map<LocalDate, DayScoreEntity>, onPick: (LocalDate) -> Unit) {
    val first = maxOf(start, today.minusDays(29))
    val days = remember(first, today) {
        (0..ChronoUnit.DAYS.between(first, today)).map { first.plusDays(it) }
    }
    val state = rememberLazyListState()
    LaunchedEffect(days.size) { state.scrollToItem((days.size - 1).coerceAtLeast(0)) }
    LazyRow(
        state = state,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        items(days, key = { it.toString() }) { d ->
            val on = d == selected
            val row = cache[d]
            val shape = RoundedCornerShape(18.dp)
            Column(
                Modifier
                    .width(48.dp)
                    .heightIn(min = 68.dp)
                    .press(label = d.format(DAY_TITLE)) { onPick(d) }
                    .then(if (on) Modifier.glass(shape) else Modifier)
                    .then(if (d == today) Modifier.border(1.5.dp, AmalColors.accent, shape) else Modifier)
                    .padding(top = 7.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    if (d == today) tr("Today") else d.format(STRIP_DOW), style = MaterialTheme.typography.labelSmall,
                    color = if (on || d == today) AmalColors.ink else AmalColors.ink2, maxLines = 1,
                )
                Text(d.dayOfMonth.toString(), style = MaterialTheme.typography.titleSmall)
                Box(Modifier.padding(top = 3.dp).size(22.dp, 4.dp).clip(PillShape).background(AmalColors.line)) {
                    val f = (row?.score ?: 0.0).toFloat().coerceIn(0f, 1f)
                    if (f > 0f) Box(
                        Modifier.fillMaxWidth(f).height(4.dp)
                            .background(if (row?.excused == true) AmalColors.rest else AmalColors.accent),
                    )
                }
            }
        }
    }
}

/** One of the five salah: an orb in its well, the time and how it went. The next one glows. */
@Composable
private fun SalahTile(card: SalahCard, glowing: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val logged = card.log?.tier != null
    val shape = RoundedCornerShape(AmalRadii.Row)
    val breathe = if (glowing) {
        rememberInfiniteTransition(label = "next").animateFloat(
            1f, 0.4f, infiniteRepeatable(tween(1600), RepeatMode.Reverse), label = "breathe",
        ).value
    } else 0f
    Column(
        modifier
            .heightIn(min = 118.dp)
            .press(label = tr("Log {0}", card.prayer.displayName), onClick = onClick)
            .then(if (glowing) Modifier.boxShadow(AmalColors.glow.copy(alpha = AmalColors.glow.alpha * breathe), 14.dp, AmalRadii.Row) else Modifier)
            .glass(shape)
            .then(if (glowing) Modifier.border(1.dp, AmalColors.accent, shape) else Modifier)
            .padding(top = 10.dp, bottom = 9.dp, start = 2.dp, end = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        OrbWell(card.amal.category, card.prayer, dim = card.excused)
        Spacer(Modifier.height(5.dp))
        BasicText(
            card.prayer.displayName, maxLines = 1, autoSize = TextAutoSize.StepBased(10.sp, 14.sp),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, color = AmalColors.ink),
        )
        Text(card.adhan?.format(TIME) ?: "–", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium), color = AmalColors.ink)
        card.end?.let {
            BasicText(
                tr("to {0}", it.format(TIME)), maxLines = 1, autoSize = TextAutoSize.StepBased(8.sp, 11.sp),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal, color = AmalColors.ink2, textAlign = TextAlign.Center),
            )
        }
        val (fill, ink) = when {
            card.excused -> AmalColors.restSoft to AmalColors.onRestSoft
            glowing -> null to AmalColors.onAccent
            logged && card.good -> AmalColors.accentSoft to AmalColors.onAccentSoft
            logged -> AmalColors.warmSoft to AmalColors.onWarmSoft
            else -> AmalColors.surface2 to AmalColors.ink2
        }
        Box(
            Modifier
                .padding(top = 5.dp, start = 2.dp, end = 2.dp)
                .clip(PillShape)
                .then(if (fill == null) Modifier.background(accentBrush()) else Modifier.background(fill))
                .padding(horizontal = 7.dp, vertical = 2.dp),
        ) {
            BasicText(
                digits(card.status), maxLines = 1, autoSize = TextAutoSize.StepBased(9.sp, 12.sp),
                style = MaterialTheme.typography.labelSmall.copy(color = ink, textAlign = TextAlign.Center),
            )
        }
    }
}

/** An amal on Today: its icon, name and note, and a tick or its count with a +1. */
@Composable
fun AmalRowView(row: AmalRow, onPlusOne: (() -> Unit)? = null, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .press(scale = 0.985f, onClick = onClick)
            .glass(RoundedCornerShape(AmalRadii.Row))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AmalTile(row.amal, dim = row.excused && !row.done)
        Column(Modifier.weight(1f)) {
            Text(
                row.amal.name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = if (row.done && row.valueText == null) AmalColors.ink2 else AmalColors.ink,
            )
            Text(row.subtitle, style = MaterialTheme.typography.bodySmall, color = if (row.excused) AmalColors.rest else AmalColors.ink2)
            if (row.valueText != null) {
                val target = if (row.isQuota) row.quotaTimes else row.amal.latest.target
                MeterBar((row.log?.value ?: 0).toFloat() / target.coerceAtLeast(1), modifier = Modifier.padding(top = 6.dp), height = 6.dp)
            }
        }
        if (row.valueText != null) {
            BumpText(row.valueText, row.log?.value ?: 0)
            if (onPlusOne != null) {
                Box(
                    Modifier
                        .size(46.dp)
                        .press(label = tr("Add one to {0}", row.amal.name), role = Role.Button, onClick = onPlusOne)
                        .clip(RoundedCornerShape(AmalRadii.Tile))
                        .background(AmalColors.accentSoft)
                        .border(1.dp, AmalColors.glassLine, RoundedCornerShape(AmalRadii.Tile)),
                    contentAlignment = Alignment.Center,
                ) { Text("+1", style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp), color = AmalColors.onAccentSoft) }
            }
        } else {
            TickOrb(row.done)
        }
    }
}

/** A count that bumps up and flashes the accent when it changes. */
@Composable
private fun BumpText(text: String, value: Int) {
    val k = remember { Animatable(0f) }
    val last = remember { intArrayOf(value) }
    LaunchedEffect(value) {
        if (value != last[0]) {
            k.animateTo(1f, tween(160))
            k.animateTo(0f, tween(240))
        }
        last[0] = value
    }
    Text(
        text, style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
        color = androidx.compose.ui.graphics.lerp(AmalColors.ink2, AmalColors.accent, k.value), maxLines = 1,
        modifier = Modifier.graphicsLayer { scaleX = 1f + 0.2f * k.value; scaleY = 1f + 0.2f * k.value },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JumpToDateDialog(start: LocalDate, end: LocalDate, current: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = current.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val d = java.time.Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
                return d in start..end
            }
            override fun isSelectableYear(year: Int) = year in start.year..end.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(java.time.Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                onDismiss()
            }) { Text(tr("Open day")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    ) {
        DatePicker(state, title = { Text(tr("Open a past day"), Modifier.padding(start = 24.dp, top = 16.dp)) })
    }
}
