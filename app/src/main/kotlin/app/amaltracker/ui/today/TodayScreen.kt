package app.amaltracker.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.amaltracker.data.local.DayScoreEntity
import app.amaltracker.data.repo.Snapshot
import app.amaltracker.domain.GrowthStage
import app.amaltracker.domain.NafsMood
import app.amaltracker.domain.TrackingType
import app.amaltracker.ui.MainViewModel
import app.amaltracker.ui.common.AmalOrb
import app.amaltracker.ui.common.Glyph
import app.amaltracker.ui.common.GlyphIcon
import app.amaltracker.ui.common.RoundIconButton
import app.amaltracker.ui.common.SectionTitle
import app.amaltracker.ui.common.Tag
import app.amaltracker.ui.common.TickOrb
import app.amaltracker.ui.nafs.NafsIsland
import app.amaltracker.ui.theme.AmalColors
import app.amaltracker.ui.theme.glass
import app.amaltracker.ui.theme.glassSelected
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

private val DAY_TITLE = DateTimeFormatter.ofPattern("EEEE, d MMM")
private val STRIP_DOW = DateTimeFormatter.ofPattern("EEE")

@Composable
fun TodayScreen(s: Snapshot, cache: Map<LocalDate, DayScoreEntity>, vm: MainViewModel, onNewAmal: () -> Unit) {
    val today = s.today()
    var dateText by rememberSaveable { mutableStateOf(today.toString()) }
    val date = LocalDate.parse(dateText).coerceIn(s.startDate, today)
    val model = remember(s, date, cache) { buildToday(s, date, cache) }
    var salahFor by remember { mutableStateOf<SalahCard?>(null) }
    var countFor by remember { mutableStateOf<AmalRow?>(null) }
    var showCalendar by remember { mutableStateOf(false) }

    Column(
        Modifier
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 120.dp),
    ) {
        Header(s, model, onNewAmal = onNewAmal, onCalendar = { showCalendar = true })
        DateStrip(s.startDate, today, date, cache) { dateText = it.toString() }

        if (!model.isToday) {
            Row(
                Modifier
                    .padding(horizontal = 20.dp, vertical = 6.dp)
                    .fillMaxWidth()
                    .glass(RoundedCornerShape(18.dp), fill = AmalColors.Gold.copy(alpha = 0.10f), border = AmalColors.Gold.copy(alpha = 0.35f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Editing ${date.format(DAY_TITLE)}", style = MaterialTheme.typography.labelMedium, color = AmalColors.GoldText)
                    Text("Changes are marked logged later", style = MaterialTheme.typography.bodySmall, color = AmalColors.TextSubtle)
                }
                Text(
                    "Back to today",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmalColors.GlowText,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { dateText = today.toString() }.padding(8.dp),
                )
            }
        }

        ScoreBlock(model)

        if (model.excusedDay) {
            Row(
                Modifier
                    .padding(horizontal = 20.dp, vertical = 6.dp)
                    .fillMaxWidth()
                    .glass(RoundedCornerShape(18.dp), fill = AmalColors.Sky.copy(alpha = 0.10f), border = AmalColors.Sky.copy(alpha = 0.35f))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlyphIcon(Glyph.Moon, size = 22.dp, color = AmalColors.SkyLight)
                Column {
                    Text("Excused day", style = MaterialTheme.typography.labelMedium, color = AmalColors.SkyLight)
                    Text(
                        "Excused amals count at your usual level. Replacement amals can lift the day further.",
                        style = MaterialTheme.typography.bodySmall, color = AmalColors.TextSubtle,
                    )
                }
            }
        }

        if (model.salah.isNotEmpty()) {
            SectionTitle(
                if (model.isToday) "Salah today" else "Salah", Modifier.padding(horizontal = 20.dp),
                trailing = "${model.salah.count { it.log?.tier != null && it.log.tier != "MISSED" }} of ${model.salah.size}",
            )
            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(model.salah, key = { it.amal.id }) { card -> SalahTile(card) { salahFor = card } }
            }
        }

        if (model.replacements.isNotEmpty()) {
            SectionTitle("For your excused day", Modifier.padding(horizontal = 20.dp), trailing = "Optional")
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                model.replacements.forEach { row -> AmalRowView(row) { onRowTap(row, date, vm) { countFor = it } } }
            }
        }

        model.groups.forEach { (category, rows) ->
            val title = if (category == app.amaltracker.domain.Category.SALAH && model.salah.isNotEmpty()) "More salah" else category.displayName
            SectionTitle(title, Modifier.padding(horizontal = 20.dp), trailing = "${rows.count { it.done }} of ${rows.size}")
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { row -> AmalRowView(row) { onRowTap(row, date, vm) { countFor = it } } }
            }
        }

        if (model.salah.isEmpty() && model.groups.isEmpty()) {
            Text(
                "Nothing is due on this day.",
                style = MaterialTheme.typography.bodyMedium,
                color = AmalColors.TextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(32.dp),
            )
        }
    }

    salahFor?.let { card ->
        SalahSheet(s, card, date, vm, onDismiss = { salahFor = null })
    }
    countFor?.let { row ->
        CountSheet(row, date, vm, onDismiss = { countFor = null })
    }
    if (showCalendar) {
        JumpToDateDialog(s.startDate, today, date, onPick = { dateText = it.toString() }, onDismiss = { showCalendar = false })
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

@Composable
private fun Header(s: Snapshot, m: TodayModel, onNewAmal: () -> Unit, onCalendar: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text("Assalamu alaikum, ${s.profile.displayName}", style = MaterialTheme.typography.bodyMedium, color = AmalColors.TextSubtle)
            Text(m.date.format(DAY_TITLE), style = MaterialTheme.typography.headlineSmall)
            m.hijri?.let { Text(it.toString(), style = MaterialTheme.typography.bodySmall, color = AmalColors.TextFaint) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RoundIconButton(Glyph.Calendar, "Pick a date", onClick = onCalendar)
            RoundIconButton(Glyph.Plus, "New amal", onClick = onNewAmal)
        }
    }
}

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
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(days, key = { it.toString() }) { d ->
            val on = d == selected
            val row = cache[d]
            Column(
                Modifier
                    .width(48.dp)
                    .then(if (on) Modifier.glassSelected(RoundedCornerShape(16.dp)) else Modifier.glass(RoundedCornerShape(16.dp)))
                    .clickable { onPick(d) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(if (d == today) "Today" else d.format(STRIP_DOW), style = MaterialTheme.typography.labelSmall, color = AmalColors.TextSubtle, maxLines = 1)
                Text(d.dayOfMonth.toString(), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                val dot = when {
                    row?.excused == true -> AmalColors.SkyLight
                    row?.score == null -> AmalColors.TextFaint.copy(alpha = 0.3f)
                    row.score >= 0.8 -> AmalColors.Glow
                    row.score >= 0.5 -> AmalColors.Gold
                    else -> AmalColors.Error
                }
                Box(Modifier.size(6.dp).clip(CircleShape).background(dot))
            }
        }
    }
}

@Composable
private fun ScoreBlock(m: TodayModel) {
    val mood = NafsMood.fromHealth(m.health.roundToInt())
    Column(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        NafsIsland(
            mood = mood, modifier = Modifier.width(190.dp),
            stage = GrowthStage.forLevel(m.level), resting = m.excusedDay, lantern = GrowthStage.forLevel(m.level).hasLantern,
        )
        Row(verticalAlignment = Alignment.Top) {
            Text(pct(m.score), style = MaterialTheme.typography.displayMedium)
            if (m.score != null) Text("%", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 6.dp))
        }
        Text(
            when {
                m.score == null -> "Nothing due yet"
                m.score >= 0.999 -> "A full day. Alhamdulillah."
                m.excusedDay -> "Rest is part of the path."
                else -> "Every amal grows a leaf."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = AmalColors.TextMuted,
        )
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            Stat("🔥", "${m.streak} days")
            Stat("🍃", "${m.done} of ${m.due}")
            Stat("⭐", "Level ${m.level}")
        }
    }
}

@Composable
private fun Stat(icon: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(icon, style = MaterialTheme.typography.bodyMedium)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = AmalColors.TextSecondary)
    }
}

@Composable
private fun SalahTile(card: SalahCard, onClick: () -> Unit) {
    val logged = card.log?.tier != null
    Column(
        Modifier
            .width(82.dp)
            .then(if (card.now) Modifier.glassSelected(RoundedCornerShape(22.dp)) else Modifier.glass(RoundedCornerShape(22.dp)))
            .clickable(onClickLabel = "Log ${card.prayer.displayName}", onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AmalOrb(card.amal, size = 40.dp, showIcon = false, dim = card.excused)
        Spacer(Modifier.height(8.dp))
        Text(card.prayer.displayName, style = MaterialTheme.typography.labelMedium)
        Text(card.adhan?.format(TIME) ?: "–", style = MaterialTheme.typography.labelSmall, color = AmalColors.TextSubtle)
        Spacer(Modifier.height(6.dp))
        Tag(
            card.status,
            color = when {
                card.excused -> AmalColors.SkyLight
                logged && card.good -> AmalColors.GlowText
                logged -> AmalColors.GoldText
                else -> AmalColors.TextMuted
            },
        )
    }
}

@Composable
fun AmalRowView(row: AmalRow, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (row.done) Modifier.glassSelected() else Modifier.glass())
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AmalOrb(row.amal, size = 36.dp, dim = row.excused && !row.done)
        Column(Modifier.weight(1f)) {
            Text(row.amal.name, style = MaterialTheme.typography.bodyLarge)
            Text(row.subtitle, style = MaterialTheme.typography.bodySmall, color = if (row.excused) AmalColors.SkyLight else AmalColors.TextSubtle)
        }
        if (row.valueText != null) {
            Text(
                row.valueText,
                style = MaterialTheme.typography.labelMedium,
                color = if (row.done) AmalColors.GlowText else AmalColors.SkyLight,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background((if (row.done) AmalColors.Glow else AmalColors.Sky).copy(alpha = 0.16f))
                    .border(1.dp, (if (row.done) AmalColors.Glow else AmalColors.Sky).copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        } else {
            TickOrb(row.done)
        }
    }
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
            }) { Text("Open day") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        DatePicker(state, title = { Text("Open a past day", Modifier.padding(start = 24.dp, top = 16.dp)) })
    }
}
