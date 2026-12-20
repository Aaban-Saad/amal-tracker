package app.amaltracker.ui.amals

import app.amaltracker.i18n.tr
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.amaltracker.data.repo.AmalInfo
import app.amaltracker.data.repo.AmalState
import app.amaltracker.data.repo.Snapshot
import app.amaltracker.domain.CalendarKind
import app.amaltracker.domain.HijriDate
import app.amaltracker.domain.Recurrence
import app.amaltracker.domain.Reminder
import app.amaltracker.domain.Rule
import app.amaltracker.domain.TrackingType
import app.amaltracker.ui.MainViewModel
import app.amaltracker.ui.common.AmalTile
import app.amaltracker.ui.common.GlyphIcon
import app.amaltracker.ui.common.Tone
import app.amaltracker.ui.theme.AmalSpacing
import app.amaltracker.ui.theme.press
import androidx.compose.ui.text.font.FontWeight
import app.amaltracker.ui.common.Divider
import app.amaltracker.ui.common.GlassCard
import app.amaltracker.ui.common.Glyph
import app.amaltracker.ui.common.RoundIconButton
import app.amaltracker.ui.common.ScreenHeader
import app.amaltracker.ui.common.SecondaryButton
import app.amaltracker.ui.common.SectionTitle
import app.amaltracker.ui.common.Tag
import app.amaltracker.ui.common.ToggleRow
import app.amaltracker.ui.theme.AmalColors
import app.amaltracker.ui.today.AmalSheet
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

fun describe(r: Recurrence): String {
    val base = when (val rule = r.rule) {
        is Rule.Daily -> if (rule.weekdays.isEmpty()) tr("Daily") else rule.weekdays.sortedBy { (it + 1) % 7 }
            .joinToString(", ") { DayOfWeek.of(it).getDisplayName(TextStyle.SHORT, app.amaltracker.i18n.I18n.locale) }
        is Rule.WeeklyQuota -> tr("{0} times a week", rule.times)
        is Rule.MonthlyQuota -> if (rule.calendar == CalendarKind.HIJRI) tr("{0} times a Hijri month", rule.times) else tr("{0} times a month", rule.times)
        is Rule.MonthlyDays -> tr(if (rule.calendar == CalendarKind.HIJRI) "Hijri days {0}" else "Days {0}", rule.days.sorted().joinToString(", "))
        is Rule.Yearly -> if (rule.calendar == CalendarKind.HIJRI) tr("Yearly, {0} {1}", rule.day, tr(HijriDate.HIJRI_MONTHS[rule.month - 1]))
        else tr("Yearly, {0} {1}", rule.day, java.time.Month.of(rule.month).getDisplayName(TextStyle.SHORT, app.amaltracker.i18n.I18n.locale))
    }
    val season = when (val m = r.season?.hijriMonth) {
        9 -> tr(" in Ramadan")
        12 -> tr(" in Dhul Hijjah")
        null -> ""
        else -> tr(" in {0}", tr(HijriDate.HIJRI_MONTHS[m - 1]))
    }
    return base + season
}

@Composable
fun MyAmalsScreen(s: Snapshot, vm: MainViewModel, onBack: () -> Unit, onNew: () -> Unit, onEdit: (String) -> Unit) {
    var selected by remember { mutableStateOf<String?>(null) }
    val active = s.amals.filter { it.state == AmalState.ACTIVE && !it.replacement }
    val replacements = s.amals.filter { it.state == AmalState.ACTIVE && it.replacement }
    val hidden = s.amals.filter { it.state == AmalState.HIDDEN }
    // Only the person's own: a group's amal that left the list is the group's to manage, and its logs stay in history.
    val archived = s.amals.filter { it.state == AmalState.ARCHIVED && it.mine }

    Column {
        ScreenHeader(tr("My amals"), onBack = onBack) { RoundIconButton(Glyph.Plus, tr("New amal"), size = 44.dp, onClick = onNew) }
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = AmalSpacing.screen).padding(bottom = 32.dp),
        ) {
            Section(tr("Built in"), active.filter { it.isBuiltIn }) { selected = it.id }
            Section(tr("Your own"), active.filter { it.mine }, empty = tr("Tap + to make your own amal.")) { selected = it.id }
            val fromGroups = active.filter { !it.isBuiltIn && !it.mine }
            if (fromGroups.isNotEmpty()) Section(tr("From your groups"), fromGroups) { selected = it.id }
            if (replacements.isNotEmpty()) Section(tr("Replacement amals"), replacements) { selected = it.id }
            if (hidden.isNotEmpty()) Section(tr("Hidden built-ins"), hidden) { selected = it.id }
            if (archived.isNotEmpty()) Section(tr("Archived"), archived) { selected = it.id }
        }
    }

    selected?.let { id -> s.amal(id)?.let { AmalActions(it, s, vm, onEdit = { onEdit(id) }, onDismiss = { selected = null }) } }
}

@Composable
private fun Section(title: String, amals: List<AmalInfo>, empty: String? = null, onClick: (AmalInfo) -> Unit) {
    SectionTitle(title, trailing = "${amals.size}")
    if (amals.isEmpty() && empty != null) {
        Text(empty, style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)
        return
    }
    GlassCard(padding = 0.dp) {
        amals.sortedBy { it.user?.sortOrder ?: 0 }.forEachIndexed { i, a ->
            if (i > 0) Divider()
            Row(
                Modifier.fillMaxWidth().press(scale = 0.985f) { onClick(a) }.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AmalTile(a, size = 42.dp, dim = a.state != AmalState.ACTIVE)
                Column(Modifier.weight(1f)) {
                    Text(a.name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                    Text(summary(a), style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)
                }
                if (!a.required) Tag(tr("Optional"), Tone.Rest)
                GlyphIcon(Glyph.Chevron, size = 16.dp, color = AmalColors.ink3)
            }
        }
    }
}

private fun summary(a: AmalInfo): String {
    val v = a.latest
    val goal = when {
        v.recurrence.isQuota -> null
        a.trackingType == TrackingType.COUNT -> tr("goal {0}", listOfNotNull(v.target, a.template.unit?.let { tr(it) }).joinToString(" "))
        a.trackingType == TrackingType.DURATION -> tr("goal {0} min", v.target)
        else -> null
    }
    return listOfNotNull(a.category.displayName, describe(v.recurrence), goal).joinToString(" · ")
}

@Composable
private fun AmalActions(a: AmalInfo, s: Snapshot, vm: MainViewModel, onEdit: () -> Unit, onDismiss: () -> Unit) {
    var confirmDelete by remember { mutableStateOf(false) }
    var logCount by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(confirmDelete) { if (confirmDelete) logCount = vm.repo.logCount(a.id) }
    // The group that requires this amal, if any: members can't make it optional.
    val groups by vm.groups.groups.collectAsState()
    var requiredBy by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(a.id, groups) { requiredBy = vm.repo.requiredByGroups()[a.id] }

    AmalSheet(onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            AmalTile(a, size = 52.dp)
            Column {
                Text(a.name, style = MaterialTheme.typography.titleLarge)
                Text(summary(a), style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)
            }
        }
        Spacer(Modifier.height(16.dp))
        if (a.state == AmalState.ACTIVE && !a.replacement) {
            GlassCard(padding = 0.dp) {
                val by = requiredBy
                if (by != null) {
                    ToggleRow(tr("Required"), tr("{0} requires it, so it can't be made optional.", by), checked = true, enabled = false) {}
                } else {
                    ToggleRow(tr("Required"), tr("Optional amals count only when done. Applies from today."), a.required) { req ->
                        vm.act { setRequired(a.id, req) }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        if (a.state == AmalState.ACTIVE) {
            Label(tr("Reminder"))
            ReminderPicker(Reminder.parse(a.user?.reminder), s.prayers != null, a.prayer) { r ->
                vm.act { setReminder(a.id, r?.encode()) }
            }
            Spacer(Modifier.height(10.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (a.viaGroup != null || (!a.isBuiltIn && !a.mine)) {
                Text(
                    tr("A group you're in has this amal, so it stays on your list. It leaves when a group admin archives it, or when you leave the group."),
                    style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2,
                )
            } else if (a.isBuiltIn) {
                if (a.state == AmalState.ACTIVE) {
                    SecondaryButton(tr("Hide from my list")) { vm.act(tr("Hidden. Past days keep their score.")) { hide(a.id) }; onDismiss() }
                } else {
                    SecondaryButton(tr("Show on my list")) { vm.act(tr("Back on your list from today")) { restore(a.id) }; onDismiss() }
                }
                if (a.trackingType != TrackingType.TIERED) {
                    SecondaryButton(tr("Duplicate and customise")) { vm.act(tr("Copied as your own amal; the built-in is hidden")) { duplicate(a.id) }; onDismiss() }
                }
                Text(tr("Built-in amals can't be edited. Duplicate one to make a copy you can change."), style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)
            } else {
                if (a.state == AmalState.ACTIVE) {
                    SecondaryButton(tr("Edit")) { onDismiss(); onEdit() }
                    SecondaryButton(tr("Archive")) { vm.act(tr("Archived. Its history stays.")) { archive(a.id) }; onDismiss() }
                } else {
                    SecondaryButton(tr("Restore")) { vm.act(tr("Restored from today")) { restore(a.id) }; onDismiss() }
                }
                SecondaryButton(tr("Delete permanently"), color = AmalColors.error) { confirmDelete = true }
            }
        }
    }

    if (confirmDelete) {
        val n = logCount
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = AmalColors.surface,
            title = { Text(tr("Delete {0}?", a.name)) },
            text = {
                Text(
                    if (n == null) tr("Counting logs…")
                    else if (n == 0) tr("Nothing has been logged for it yet, so no score changes.")
                    else tr(if (n == 1) "This removes the amal and its 1 log. Past daily scores are recalculated without it. Archive instead to keep its history." else "This removes the amal and its {0} logs. Past daily scores are recalculated without it. Archive instead to keep its history.", n),
                )
            },
            confirmButton = {
                TextButton(enabled = n != null, onClick = {
                    vm.act(tr("Deleted")) { deletePermanently(a.id) }
                    confirmDelete = false
                    onDismiss()
                }) { Text(tr("Delete"), color = AmalColors.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(tr("Keep it")) } },
        )
    }
}
