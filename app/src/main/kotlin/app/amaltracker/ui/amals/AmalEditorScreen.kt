package app.amaltracker.ui.amals

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.amaltracker.data.repo.AmalInfo
import app.amaltracker.data.repo.AmalRepository.AmalDraft
import app.amaltracker.data.repo.Snapshot
import app.amaltracker.domain.CalendarKind
import app.amaltracker.domain.Category
import app.amaltracker.domain.HijriDate
import app.amaltracker.domain.Recurrence
import app.amaltracker.domain.Reminder
import app.amaltracker.domain.Rule
import app.amaltracker.domain.Season
import app.amaltracker.domain.TrackingType
import app.amaltracker.ui.MainViewModel
import app.amaltracker.ui.common.Chip
import app.amaltracker.ui.common.GlassCard
import app.amaltracker.ui.common.Glyph
import app.amaltracker.ui.common.GlyphIcon
import app.amaltracker.ui.common.InfoCard
import app.amaltracker.ui.common.CategoryTile
import app.amaltracker.ui.common.StepCircle
import app.amaltracker.ui.common.PrimaryButton
import app.amaltracker.ui.common.ScreenHeader
import app.amaltracker.ui.common.SecondaryButton
import app.amaltracker.ui.common.ToggleRow
import app.amaltracker.ui.theme.AmalColors
import app.amaltracker.ui.theme.AmalRadii
import app.amaltracker.ui.theme.AmalSpacing
import app.amaltracker.ui.theme.glass
import app.amaltracker.ui.theme.press
import app.amaltracker.ui.theme.glassSelected
import java.time.DayOfWeek
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

private val ICONS = listOf("✨", "📿", "📖", "🤲", "💝", "🕌", "🌙", "☀️", "🌅", "🎧", "💧", "🎓", "🍃", "❤️", "⭐", "🕋", "🍯", "🧕")

enum class Repeat(val label: String) {
    DAILY("Every day"), WEEKDAYS("Some weekdays"), WEEKLY_QUOTA("Times a week"),
    MONTHLY_DAYS("Days of the month"), MONTHLY_QUOTA("Times a month"), YEARLY("Once a year"),
}

enum class SeasonChoice(val label: String, val season: Season?) {
    NONE("All year", null), RAMADAN("Only in Ramadan", Season(9)), DHUL_HIJJAH("First 10 of Dhul Hijjah", Season(12, 1, 10)),
}

/** Editable copy of an amal's fields. */
private class EditorState(a: AmalInfo?) {
    var name by mutableStateOf(a?.name ?: "")
    var icon by mutableStateOf(a?.icon?.takeIf { it.isNotBlank() } ?: "✨")
    var category by mutableStateOf(a?.category ?: Category.OTHER)
    var type by mutableStateOf(a?.trackingType?.takeIf { it != TrackingType.TIERED } ?: TrackingType.CHECK)
    var unit by mutableStateOf(a?.template?.unit ?: "")
    var target by mutableIntStateOf(a?.latest?.target ?: 1)
    var weight by mutableIntStateOf(a?.latest?.weight ?: 3)
    var required by mutableStateOf(a?.required ?: true)
    var replacement by mutableStateOf(a?.replacement ?: false)
    var reminder by mutableStateOf(Reminder.parse(a?.user?.reminder))

    private val rec = a?.latest?.recurrence ?: Recurrence.DAILY
    var repeat by mutableStateOf(
        when (val r = rec.rule) {
            is Rule.Daily -> if (r.weekdays.isEmpty()) Repeat.DAILY else Repeat.WEEKDAYS
            is Rule.WeeklyQuota -> Repeat.WEEKLY_QUOTA
            is Rule.MonthlyDays -> Repeat.MONTHLY_DAYS
            is Rule.MonthlyQuota -> Repeat.MONTHLY_QUOTA
            is Rule.Yearly -> Repeat.YEARLY
        },
    )
    var weekdays by mutableStateOf((rec.rule as? Rule.Daily)?.weekdays ?: setOf(5))
    var times by mutableIntStateOf((rec.rule as? Rule.WeeklyQuota)?.times ?: (rec.rule as? Rule.MonthlyQuota)?.times ?: 3)
    var calendar by mutableStateOf(
        (rec.rule as? Rule.MonthlyDays)?.calendar ?: (rec.rule as? Rule.MonthlyQuota)?.calendar ?: (rec.rule as? Rule.Yearly)?.calendar ?: CalendarKind.HIJRI,
    )
    var monthDays by mutableStateOf((rec.rule as? Rule.MonthlyDays)?.days ?: setOf(1))
    var yearMonth by mutableIntStateOf((rec.rule as? Rule.Yearly)?.month ?: 1)
    var yearDay by mutableIntStateOf((rec.rule as? Rule.Yearly)?.day ?: 1)
    var season by mutableStateOf(SeasonChoice.entries.firstOrNull { it.season == rec.season } ?: SeasonChoice.NONE)

    fun recurrence(): Recurrence {
        val rule = when (repeat) {
            Repeat.DAILY -> Rule.Daily()
            Repeat.WEEKDAYS -> Rule.Daily(weekdays.ifEmpty { setOf(5) })
            Repeat.WEEKLY_QUOTA -> Rule.WeeklyQuota(times.coerceIn(1, 7))
            Repeat.MONTHLY_DAYS -> Rule.MonthlyDays(monthDays.ifEmpty { setOf(1) }, calendar)
            Repeat.MONTHLY_QUOTA -> Rule.MonthlyQuota(times.coerceIn(1, 30), calendar)
            Repeat.YEARLY -> Rule.Yearly(yearMonth, yearDay, calendar)
        }
        return Recurrence(rule, if (repeat == Repeat.YEARLY) null else season.season)
    }

    val isQuota get() = repeat == Repeat.WEEKLY_QUOTA || repeat == Repeat.MONTHLY_QUOTA

    fun draft() = AmalDraft(
        name = name, icon = icon, category = category,
        trackingType = if (isQuota) TrackingType.CHECK else type,
        unit = unit.trim().ifBlank { null }?.takeIf { type == TrackingType.COUNT },
        target = if (type == TrackingType.CHECK || isQuota) 1 else target.coerceAtLeast(1),
        weight = weight, required = required && !replacement, recurrence = recurrence(), replacement = replacement,
        reminder = reminder?.encode(),
    )
}

/**
 * Create or edit a personal amal. [editId] edits; [replaceId] prefills from
 * an amal whose tracking type is being changed, and archives it on save.
 */
@Composable
fun AmalEditorScreen(
    s: Snapshot,
    vm: MainViewModel,
    editId: String?,
    replaceId: String?,
    onDone: () -> Unit,
    onReplaceType: (String) -> Unit,
    /** Make or edit an amal of this group instead of a personal one. */
    groupId: String? = null,
) {
    val editing = editId?.let { s.amal(it) }
    val source = editing ?: replaceId?.let { s.amal(it) }
    val st = remember(editId, replaceId) { EditorState(source) }
    val isEdit = editing != null

    Column(Modifier.fillMaxWidth()) {
        ScreenHeader(if (groupId != null) (if (isEdit) "Edit group amal" else "New group amal") else if (isEdit) "Edit amal" else "New amal", onBack = onDone)
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = AmalSpacing.screen)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                CategoryTile(st.category, 56.dp, st.icon)
                OutlinedTextField(
                    value = st.name, onValueChange = { st.name = it.take(40) },
                    label = { Text("Name") }, singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = fieldColors(),
                    shape = RoundedCornerShape(AmalRadii.Field),
                )
            }
            Label("Icon")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ICONS.forEach { ic ->
                    Box(
                        Modifier.size(46.dp)
                            .then(if (ic == st.icon) Modifier.glassSelected(RoundedCornerShape(AmalRadii.Tile)) else Modifier.glass(RoundedCornerShape(AmalRadii.Tile)))
                            .press(label = "Icon $ic", scale = 0.9f) { st.icon = ic },
                        contentAlignment = Alignment.Center,
                    ) { Text(ic, fontSize = 18.sp) }
                }
            }
            Label("Category")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Category.entries.forEach { c -> Chip(c.displayName, st.category == c) { st.category = c } }
            }

            Label("How it is tracked")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(TrackingType.CHECK to "Done or not", TrackingType.COUNT to "A count", TrackingType.DURATION to "Minutes").forEach { (t, l) ->
                    Chip(l, st.type == t, enabled = !isEdit && !st.isQuota) { st.type = t }
                }
            }
            if (isEdit) {
                if (groupId == null) {
                    InfoCard(Glyph.Lock, "The tracking type can't change", "Old logs would lose their meaning. Make a new amal instead; this one is archived and keeps its history.")
                    SecondaryButton("Make a new amal with another type") { onReplaceType(editing.id) }
                } else {
                    InfoCard(Glyph.Lock, "The tracking type can't change", "Old logs would lose their meaning. Make a new group amal and archive this one instead.")
                }
            }
            if (!st.isQuota && st.type != TrackingType.CHECK) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = st.target.toString(), onValueChange = { v -> st.target = v.filter { it.isDigit() }.take(5).toIntOrNull() ?: 0 },
                        label = { Text(if (st.type == TrackingType.DURATION) "Goal (minutes)" else "Goal") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f), colors = fieldColors(), shape = RoundedCornerShape(AmalRadii.Field),
                    )
                    if (st.type == TrackingType.COUNT) {
                        OutlinedTextField(
                            value = st.unit, onValueChange = { st.unit = it.take(16) },
                            label = { Text("Unit (pages, times)") }, singleLine = true,
                            modifier = Modifier.weight(1f), colors = fieldColors(), shape = RoundedCornerShape(AmalRadii.Field),
                        )
                    }
                }
            }

            Label("Repeats")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Repeat.entries.forEach { r -> Chip(r.label, st.repeat == r) { st.repeat = r } }
            }
            RepeatDetails(st)

            if (st.repeat != Repeat.YEARLY) {
                Label("Season")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SeasonChoice.entries.forEach { c -> Chip(c.label, st.season == c) { st.season = c } }
                }
            }

            Label("How much it counts: ${st.weight}")
            Slider(
                value = st.weight.toFloat(), onValueChange = { st.weight = it.toInt() }, valueRange = 1f..10f, steps = 8,
                colors = SliderDefaults.colors(thumbColor = AmalColors.accent, activeTrackColor = AmalColors.accent, inactiveTrackColor = AmalColors.surface2),
            )
            Text("Salah counts 10, Quran 5, azkar 3.", style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)

            GlassCard(padding = 0.dp) {
                ToggleRow(
                    "Required", if (st.required) "Counts every time it is due" else "Optional: counts only when done, never lowers your score",
                    st.required && !st.replacement, enabled = !st.replacement,
                ) { st.required = it }
                if (groupId == null) ToggleRow("Replacement amal", "Shows only on excused days, as an optional amal", st.replacement) { st.replacement = it }
            }

            if (groupId == null) {
                Label("Reminder")
                ReminderPicker(st.reminder, s.prayers != null, null) { st.reminder = it }
            }

            if (isEdit) {
                Text(
                    "Name, icon and category change across your history. Goal, repeat, weight and required apply from today on, so past days keep their score.",
                    style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2,
                )
            }
            Spacer(Modifier.height(6.dp))
            PrimaryButton(if (isEdit) "Save changes" else "Create amal", enabled = st.name.isNotBlank()) {
                val d = st.draft()
                when {
                    groupId != null && editing != null -> vm.group("Saved for the group") { updateGroupAmal(editing.id, d) }
                    groupId != null -> vm.group("Added to the group. It's on everyone's Today.") { createGroupAmal(groupId, d) }
                    editing != null -> vm.act("Saved") { updateAmal(editing.id, d) }
                    replaceId != null -> vm.act("New amal made; the old one is archived") { createAmal(d); archive(replaceId) }
                    else -> vm.act("Amal created. It shows on Today when due.") { createAmal(d) }
                }
                onDone()
            }
        }
    }
}

@Composable
private fun RepeatDetails(st: EditorState) {
    when (st.repeat) {
        Repeat.DAILY -> {}
        Repeat.WEEKDAYS -> FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Saturday first, matching the week.
            listOf(6, 7, 1, 2, 3, 4, 5).forEach { d ->
                val name = DayOfWeek.of(d).getDisplayName(TextStyle.SHORT, Locale.getDefault())
                Chip(name, d in st.weekdays) { st.weekdays = if (d in st.weekdays) st.weekdays - d else st.weekdays + d }
            }
        }
        Repeat.WEEKLY_QUOTA, Repeat.MONTHLY_QUOTA -> {
            Stepper("Times", st.times, 1, if (st.repeat == Repeat.WEEKLY_QUOTA) 7 else 30) { st.times = it }
            if (st.repeat == Repeat.MONTHLY_QUOTA) CalendarToggle(st)
            Text(
                if (st.repeat == Repeat.WEEKLY_QUOTA) "Counts in your week's score once met, or when the week ends."
                else "Counts in your month's score once met, or when the month ends.",
                style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2,
            )
        }
        Repeat.MONTHLY_DAYS -> {
            CalendarToggle(st)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..30).forEach { d -> Chip("$d", d in st.monthDays) { st.monthDays = if (d in st.monthDays) st.monthDays - d else st.monthDays + d } }
            }
        }
        Repeat.YEARLY -> {
            CalendarToggle(st)
            val months = if (st.calendar == CalendarKind.HIJRI) HijriDate.HIJRI_MONTHS
            else Month.entries.map { it.getDisplayName(TextStyle.FULL, Locale.getDefault()) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                months.forEachIndexed { i, m -> Chip(m, st.yearMonth == i + 1) { st.yearMonth = i + 1 } }
            }
            Stepper("Day", st.yearDay, 1, if (st.calendar == CalendarKind.HIJRI) 30 else 31) { st.yearDay = it }
        }
    }
}

@Composable
private fun CalendarToggle(st: EditorState) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip("Hijri", st.calendar == CalendarKind.HIJRI) { st.calendar = CalendarKind.HIJRI }
        Chip("Gregorian", st.calendar == CalendarKind.GREGORIAN) { st.calendar = CalendarKind.GREGORIAN }
    }
}

@Composable
internal fun Stepper(label: String, value: Int, min: Int, max: Int, step: Int = 1, onChange: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().glass(RoundedCornerShape(AmalRadii.Option)).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        StepCircle(Glyph.Minus, "Less $label", enabled = value > min) { onChange((value - step).coerceAtLeast(min)) }
        Text("$value", style = MaterialTheme.typography.titleMedium, modifier = Modifier.width(56.dp), textAlign = TextAlign.Center)
        StepCircle(Glyph.Plus, "More $label", enabled = value < max) { onChange((value + step).coerceAtMost(max)) }
    }
}

@Composable
internal fun Label(text: String) =
    Text(text, style = MaterialTheme.typography.labelMedium, color = AmalColors.ink2, modifier = Modifier.padding(top = 8.dp))

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = AmalColors.accent.copy(alpha = 0.6f),
    unfocusedBorderColor = AmalColors.line,
    focusedLabelColor = AmalColors.accent,
    unfocusedLabelColor = AmalColors.ink2,
    cursorColor = AmalColors.accent,
    focusedContainerColor = AmalColors.surface2.copy(alpha = 0.6f),
    unfocusedContainerColor = AmalColors.surface2.copy(alpha = 0.6f),
    focusedTextColor = AmalColors.ink,
    unfocusedTextColor = AmalColors.ink,
)
