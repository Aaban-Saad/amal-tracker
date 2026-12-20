package app.amaltracker.ui.excuses

import app.amaltracker.i18n.tr
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.amaltracker.data.repo.AmalRepository.AmalDraft
import app.amaltracker.data.repo.AmalState
import app.amaltracker.data.repo.Snapshot
import app.amaltracker.domain.Category
import app.amaltracker.domain.Excuse
import app.amaltracker.domain.ExcuseReason
import app.amaltracker.domain.ExcuseScope
import app.amaltracker.domain.Recurrence
import app.amaltracker.domain.BuiltIns
import app.amaltracker.domain.TrackingType
import app.amaltracker.ui.MainViewModel
import app.amaltracker.ui.common.AmalTile
import app.amaltracker.ui.common.IconTile
import app.amaltracker.ui.theme.AmalRadii
import app.amaltracker.ui.theme.AmalSpacing
import app.amaltracker.ui.theme.press
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.shape.RoundedCornerShape
import app.amaltracker.ui.common.Chip
import app.amaltracker.ui.common.Divider
import app.amaltracker.ui.common.GlassCard
import app.amaltracker.ui.common.Glyph
import app.amaltracker.ui.common.GlyphIcon
import app.amaltracker.ui.common.InfoCard
import app.amaltracker.ui.common.PrimaryButton
import app.amaltracker.ui.common.ScreenHeader
import app.amaltracker.ui.common.SecondaryButton
import app.amaltracker.ui.common.SectionTitle
import app.amaltracker.ui.common.SettingRow
import app.amaltracker.ui.common.TickOrb
import app.amaltracker.ui.theme.AmalColors
import app.amaltracker.ui.theme.glass
import app.amaltracker.ui.today.AmalSheet
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val D: DateTimeFormatter get() = DateTimeFormatter.ofPattern("d MMM yyyy", app.amaltracker.i18n.I18n.locale)
private val DS: DateTimeFormatter get() = DateTimeFormatter.ofPattern("d MMM", app.amaltracker.i18n.I18n.locale)

fun rangeText(start: LocalDate, end: LocalDate) =
    if (start == end) start.format(D) else "${start.format(DS)} – ${end.format(D)}"

@Composable
fun ExcusesScreen(s: Snapshot, vm: MainViewModel, onBack: () -> Unit) {
    var editing by remember { mutableStateOf<Excuse?>(null) }
    var creating by remember { mutableStateOf(false) }
    val replacements = s.amals.filter { it.replacement && it.state == AmalState.ACTIVE }

    Column {
        ScreenHeader(tr("Excused days"), onBack = onBack)
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = AmalSpacing.screen).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            InfoCard(
                Glyph.Lock, tr("Only you can see why"),
                tr("Groups just see \"Excused\". Excused amals count at your own usual level, so nobody falls behind, and your streaks keep going."),
            )
            PrimaryButton(tr("Mark days as excused"), glyph = Glyph.Calendar) { creating = true }

            SectionTitle(tr("Your excused days"), trailing = "${s.excuses.size}")
            if (s.excuses.isEmpty()) {
                Text(tr("None yet. You can also mark past days."), style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)
            } else {
                GlassCard(padding = 0.dp) {
                    s.excuses.sortedByDescending { it.start }.forEachIndexed { i, e ->
                        if (i > 0) Divider()
                        SettingRow(
                            rangeText(e.start, e.end),
                            "${e.reason.label} · ${scopeText(s, e.scope)}",
                            leading = { IconTile(Glyph.Moon, AmalColors.onRestSoft, AmalColors.restSoft, 40.dp) },
                            onClick = { editing = e },
                        )
                    }
                }
            }

            SectionTitle(tr("Replacement amals"), trailing = tr("Excused days only"))
            Text(
                tr("These appear on Today only on excused days. They count as optional, so they lift your day and never pull it down."),
                style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2,
            )
            if (replacements.isNotEmpty()) {
                GlassCard(padding = 0.dp) {
                    replacements.forEachIndexed { i, a ->
                        if (i > 0) Divider()
                        SettingRow(a.name, a.category.displayName, leading = { AmalTile(a, size = 40.dp) }, trailing = {
                            Text(tr("Archive"), style = MaterialTheme.typography.labelMedium, color = AmalColors.ink2,
                                modifier = Modifier.clickable { vm.act { archive(a.id) } }.padding(6.dp))
                        })
                    }
                }
            }
            val missing = BuiltIns.REPLACEMENTS.filter { (name, _, _) -> replacements.none { it.name == name } }
            if (missing.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    missing.forEach { (name, icon, cat) ->
                        Chip("+ $icon $name", false) {
                            vm.act(tr("{0} added for excused days", name)) {
                                createAmal(AmalDraft(name, icon, cat, TrackingType.CHECK, null, 1, 3, false, Recurrence.DAILY, replacement = true))
                            }
                        }
                    }
                }
            }
        }
    }

    if (creating || editing != null) {
        ExcuseEditor(s, vm, editing, onDismiss = { creating = false; editing = null })
    }
}

private fun scopeText(s: Snapshot, scope: ExcuseScope): String {
    val parts = scope.categories.map { it.displayName } + scope.amalIds.mapNotNull { s.amal(it)?.name }
    return if (parts.isEmpty()) tr("Nothing") else parts.joinToString(", ")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExcuseEditor(s: Snapshot, vm: MainViewModel, existing: Excuse?, onDismiss: () -> Unit) {
    val today = s.today()
    var start by remember { mutableStateOf(existing?.start ?: today) }
    var end by remember { mutableStateOf(existing?.end ?: today) }
    var reason by remember { mutableStateOf(existing?.reason ?: ExcuseReason.MENSTRUATION) }
    var scope by remember { mutableStateOf(existing?.scope ?: ExcuseReason.MENSTRUATION.defaultScope()) }
    var picking by remember { mutableStateOf<String?>(null) }
    val amals = s.amals.filter { it.state == AmalState.ACTIVE && !it.replacement && it.required }

    AmalSheet(onDismiss) {
        Text(if (existing == null) tr("Mark excused days") else tr("Excused days"), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DateBox(tr("From"), start, Modifier.weight(1f)) { picking = "start" }
            DateBox(tr("To"), end, Modifier.weight(1f)) { picking = "end" }
        }
        Spacer(Modifier.height(14.dp))
        Text(tr("Reason (private)"), style = MaterialTheme.typography.labelMedium, color = AmalColors.ink2)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ExcuseReason.entries.forEach { r ->
                Chip(if (r == ExcuseReason.MENSTRUATION) tr("Menstruation") else r.label, reason == r) {
                    reason = r
                    scope = r.defaultScope()
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(tr("What it removes"), style = MaterialTheme.typography.labelMedium, color = AmalColors.ink2)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Category.entries.filter { c -> amals.any { it.category == c } }.forEach { c ->
                Chip(c.displayName, c in scope.categories) {
                    scope = scope.copy(categories = if (c in scope.categories) scope.categories - c else scope.categories + c)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        GlassCard(padding = 0.dp) {
            amals.filter { it.category !in scope.categories }.forEachIndexed { i, a ->
                if (i > 0) Divider()
                val on = a.id in scope.amalIds
                Row(
                    Modifier.fillMaxWidth().press(label = a.name, role = Role.Checkbox, scale = 0.985f) {
                        scope = scope.copy(amalIds = if (on) scope.amalIds - a.id else scope.amalIds + a.id)
                    }.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AmalTile(a, size = 34.dp)
                    Text(a.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    TickOrb(on, size = 24.dp)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        PrimaryButton(tr("Save"), enabled = !scope.isEmpty) {
            val id = existing?.id
            val a = start; val b = end; val r = reason; val sc = scope
            vm.act(tr("Saved. Scores from {0} are updated.", minOf(a, b).format(DS))) { saveExcuse(id, a, b, r, sc) }
            onDismiss()
        }
        if (existing != null) {
            Spacer(Modifier.height(8.dp))
            SecondaryButton(tr("Remove these excused days"), color = AmalColors.error) {
                vm.act(tr("Removed")) { deleteExcuse(existing.id) }
                onDismiss()
            }
        }
    }

    picking?.let { which ->
        val current = if (which == "start") start else end
        val state = rememberDatePickerState(
            initialSelectedDateMillis = current.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) =
                    java.time.Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate() >= s.startDate
            },
        )
        DatePickerDialog(
            onDismissRequest = { picking = null },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        val d = java.time.Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        if (which == "start") { start = d; if (end < d) end = d } else { end = d; if (start > d) start = d }
                    }
                    picking = null
                }) { Text(tr("Set")) }
            },
            dismissButton = { TextButton(onClick = { picking = null }) { Text(tr("Cancel")) } },
        ) { DatePicker(state) }
    }
}

@Composable
private fun DateBox(label: String, date: LocalDate, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.glass(RoundedCornerShape(AmalRadii.Option)).press(label = label, scale = 0.97f, onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)
        Text(date.format(D), style = MaterialTheme.typography.titleSmall)
    }
}
