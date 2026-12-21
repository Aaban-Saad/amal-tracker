package app.amaltracker.ui.today

import app.amaltracker.i18n.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.amaltracker.data.repo.Snapshot
import app.amaltracker.domain.NumberEntry
import app.amaltracker.domain.Prayer
import app.amaltracker.domain.SalahProfile
import app.amaltracker.domain.SalahTier
import app.amaltracker.domain.SalahTiers
import app.amaltracker.domain.SalahTiming
import app.amaltracker.domain.ScaleReason
import app.amaltracker.domain.TrackingType
import app.amaltracker.domain.percent
import app.amaltracker.ui.MainViewModel
import app.amaltracker.ui.common.AmalTile
import app.amaltracker.ui.common.MeterBar
import app.amaltracker.ui.common.NumberEntryDialog
import app.amaltracker.ui.common.repeatPress
import app.amaltracker.ui.common.OrbWell
import app.amaltracker.ui.common.Chip
import app.amaltracker.ui.common.Glyph
import app.amaltracker.ui.common.GlyphIcon
import app.amaltracker.ui.common.PrimaryButton
import app.amaltracker.ui.common.SecondaryButton
import app.amaltracker.ui.common.Segmented
import app.amaltracker.ui.common.ToggleRow
import app.amaltracker.ui.theme.AmalColors
import app.amaltracker.ui.theme.AmalRadii
import app.amaltracker.ui.theme.PillShape
import app.amaltracker.ui.theme.accentBrush
import app.amaltracker.ui.theme.boxShadow
import app.amaltracker.ui.theme.glass
import app.amaltracker.ui.theme.press
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AmalSheet(onDismiss: () -> Unit, footer: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = AmalColors.surface,
        scrimColor = Color(0x8C03040E),
        // The content pads for the navigation bar itself (navigationBarsPadding below), inside its
        // gradient, so the last button always clears the gesture/3-button bar. The sheet keeps the status bar.
        contentWindowInsets = { WindowInsets.statusBars },
        shape = RoundedCornerShape(topStart = AmalRadii.Sheet, topEnd = AmalRadii.Sheet),
        dragHandle = {
            // The handle, and a close button at the top right as in the template.
            Box(Modifier.fillMaxWidth().padding(top = 10.dp, end = 14.dp)) {
                Box(Modifier.align(Alignment.TopCenter).size(40.dp, 5.dp).clip(PillShape).background(AmalColors.ink3.copy(alpha = 0.6f)))
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(44.dp)
                        .press(label = tr("Close"), role = Role.Button) { scope.launch { state.hide() }.invokeOnCompletion { onDismiss() } }
                        .glass(CircleShape),
                    contentAlignment = Alignment.Center,
                ) { GlyphIcon(Glyph.Close, size = 20.dp, color = AmalColors.ink2, stroke = 2.2f) }
            }
        },
    ) {
        if (footer == null) Column(
            Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(AmalColors.surface, AmalColors.bg2)))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) { content() }
        // With a footer, the content scrolls and the footer stays pinned under it.
        else Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(AmalColors.surface, AmalColors.bg2)))) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 12.dp),
            ) { content() }
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding()
                    .padding(top = 4.dp, bottom = 24.dp),
            ) { footer() }
        }
    }
}

private fun scaleLabel(p: SalahProfile) = if (p == SalahProfile.MOSQUE) tr("Mosque") else tr("Home")

private class HomeWindows(val earlyUntil: String, val lateFrom: String, val end: String)

private fun tierDescription(t: SalahTier, scale: SalahProfile, w: HomeWindows?): String = when (scale) {
    SalahProfile.MOSQUE -> when (t) {
        SalahTier.BEST -> tr("With the first takbir in jamaat")
        SalahTier.VERY_GOOD -> tr("Joined the congregation")
        SalahTier.GOOD -> tr("Joined late, made up rakats")
        SalahTier.ALONE_ON_TIME -> tr("Prayed alone within the time")
        SalahTier.QADA -> tr("Made up after the time")
        SalahTier.MISSED -> tr("Not prayed")
    }
    SalahProfile.HOME -> when (t) {
        SalahTier.BEST -> w?.let { tr("Early in its time (until {0}), with the sunnah", it.earlyUntil) }
            ?: tr("Early in its time, with the sunnah")
        SalahTier.VERY_GOOD -> w?.let { tr("Within its time, before {0}", it.lateFrom) } ?: tr("Within its time")
        SalahTier.GOOD -> w?.let { tr("From {0} until it ends at {1}", it.lateFrom, it.end) } ?: tr("Late in its time")
        SalahTier.ALONE_ON_TIME -> ""
        SalahTier.QADA -> tr("Made up after the time")
        SalahTier.MISSED -> tr("Not prayed")
    }
}

private fun tierTitle(t: SalahTier, scale: SalahProfile): String = when (scale) {
    SalahProfile.MOSQUE -> t.mosqueLabel ?: t.name
    SalahProfile.HOME -> when (t) {
        SalahTier.BEST -> tr("Early, with sunnah")
        SalahTier.VERY_GOOD -> tr("On time")
        SalahTier.GOOD -> tr("Late in its time")
        else -> t.homeLabel ?: t.name
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalahSheet(s: Snapshot, card: SalahCard, date: LocalDate, vm: MainViewModel, onDismiss: () -> Unit) {
    val log = card.log
    val times = runCatching { s.prayers?.times(date) }.getOrNull()
    val prayer = card.prayer
    val now = s.now()
    val initialAt: LocalDateTime = log?.prayedAt?.let { LocalDateTime.parse(it) } ?: run {
        // A new log defaults to the last minute of the home top tier (a third
        // of the way into the time, at most an hour). If it is still earlier
        // than that today, use now.
        val start = times?.start(prayer)
        val default = times?.let { SalahTiers.earlyEnd(prayer, it) }
        when {
            start == null || default == null -> if (date == s.today()) now else date.atTime(12, 0)
            date == s.today() && now >= start && now < default -> now
            else -> default
        }
    }
    var prayedAt by remember { mutableStateOf(initialAt) }
    var sunnah by remember { mutableStateOf(log?.withSunnah ?: true) }
    var scale by remember { mutableStateOf(log?.scale?.let { SalahProfile.valueOf(it) } ?: s.scale) }
    var reason by remember { mutableStateOf(log?.scaleReason?.let { ScaleReason.valueOf(it) }) }
    var tier by remember { mutableStateOf(log?.tier?.let { SalahTier.valueOf(it) }) }
    var pickTime by remember { mutableStateOf(false) }

    val timing = times?.let { SalahTiers.timing(prayer, prayedAt, it) }
    val best = if (timing == null) SalahTier.BEST else SalahTiers.bestAllowed(scale, timing, sunnah)
    val allowed = SalahTiers.allowed(scale, best)
    if (tier != null && tier !in allowed) tier = null
    val overrides = card.amal.latest.tiers
    val windows = times?.let {
        HomeWindows(
            SalahTiers.earlyEnd(prayer, it).format(TIME_AMPM),
            SalahTiers.lateStart(prayer, it).format(TIME_AMPM),
            it.end(prayer).format(TIME_AMPM),
        )
    }
    // Only an easier scale than your own needs a reason: home when yours is mosque.
    val needsReason = scale == SalahProfile.HOME && s.scale == SalahProfile.MOSQUE

    // No Save button: the log is saved when the sheet closes, whether by the
    // close button, back, a swipe down or a tap outside. Clearing skips it.
    val canSave = tier != null && (!needsReason || reason != null)
    var closed by remember { mutableStateOf(false) }
    val initialSunnah = log?.withSunnah ?: true
    val initialScale = log?.scale?.let { SalahProfile.valueOf(it) } ?: s.scale
    val initialReason = log?.scaleReason?.let { ScaleReason.valueOf(it) }
    val initialTier = log?.tier?.let { SalahTier.valueOf(it) }
    val saveAndClose: () -> Unit = {
        if (!closed) {
            closed = true
            // Read the state afresh here, in case this runs from an older composition.
            val t = tier
            val sc = scale
            val reasonNeeded = sc == SalahProfile.HOME && s.scale == SalahProfile.MOSQUE
            val rs = if (reasonNeeded) reason else null
            val changed = log == null || t != initialTier || prayedAt != initialAt || sunnah != initialSunnah ||
                scale != initialScale || rs != initialReason
            if (t != null && (!reasonNeeded || rs != null) && changed) {
                val id = card.amal.id
                val at = prayedAt
                val sn = sunnah
                vm.act { setSalah(id, date, t, at, sn, sc, rs) }
            }
            onDismiss()
        }
    }

    AmalSheet(saveAndClose) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OrbWell(card.amal.category, card.prayer, size = 56.dp)
            Column {
                Text(prayer.displayName, style = MaterialTheme.typography.titleLarge)
                Text(
                    times?.let { tr("Starts {0} · ends {1}", it.start(prayer).format(TIME_AMPM), it.end(prayer).format(TIME_AMPM)) }
                        ?: tr("Set your location in Profile for prayer times"),
                    style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2,
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        // When it was prayed
        Row(
            Modifier.fillMaxWidth().press(scale = 0.985f) { pickTime = true }.clip(RoundedCornerShape(AmalRadii.Option))
                .background(AmalColors.surface2).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(tr("Prayed at"), style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)
                Text(
                    prayedAt.format(TIME_AMPM), style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(12.dp)).background(AmalColors.surface)
                        .border(1.dp, AmalColors.line, RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            Text(
                when (timing) {
                    SalahTiming.BEFORE_TIME -> tr("Before its time")
                    SalahTiming.EARLY -> tr("Early")
                    SalahTiming.IN_TIME -> tr("In its time")
                    SalahTiming.LATE -> tr("Late in its time")
                    SalahTiming.QADA -> tr("After its time")
                    null -> ""
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (timing == SalahTiming.QADA || timing == SalahTiming.BEFORE_TIME) AmalColors.warm else AmalColors.onAccentSoft,
            )
            Spacer(Modifier.size(10.dp))
            GlyphIcon(Glyph.Edit, size = 18.dp, color = AmalColors.ink2)
        }
        Spacer(Modifier.height(8.dp))
        Column(Modifier.clip(RoundedCornerShape(AmalRadii.Banner)).background(AmalColors.surface2)) {
            ToggleRow(tr("With the sunnah prayers"), null, sunnah) { sunnah = it }
        }

        Spacer(Modifier.height(16.dp))
        Text(tr("Scale"), style = MaterialTheme.typography.labelMedium, color = AmalColors.ink2)
        Spacer(Modifier.height(6.dp))
        Segmented(SalahProfile.entries, scale, { scaleLabel(it) + if (it == s.scale) tr(" (yours)") else "" }) { scale = it }
        if (needsReason) {
            Text(
                tr("Using the {0} scale for this prayer needs a reason. Your groups will see a small marker.", scaleLabel(scale).lowercase()),
                style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2, modifier = Modifier.padding(top = 8.dp),
            )
            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ScaleReason.entries.forEach { r -> Chip(r.label, reason == r) { reason = r } }
            }
        }

        Spacer(Modifier.height(16.dp))
        if (timing == SalahTiming.BEFORE_TIME) {
            Text(
                tr("That time is before {0} begins. Change the time.", prayer.displayName),
                style = MaterialTheme.typography.bodySmall, color = AmalColors.warm, modifier = Modifier.padding(bottom = 8.dp),
            )
        } else if (timing != null && scale == SalahProfile.HOME) {
            Text(
                tr("Suggested from the time: {0}. You can pick a lower tier, not a higher one.", tierTitle(best ?: SalahTier.QADA, scale)),
                style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2, modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SalahTier.pickable(scale).forEach { t ->
                val enabled = t in allowed
                val on = t == tier
                val shape = RoundedCornerShape(AmalRadii.Option)
                val ring by animateDpAsState(if (on) 7.dp else 2.dp, tween(200), label = "radio")
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .alpha(if (enabled) 1f else 0.55f)
                        .press(enabled, role = Role.RadioButton, scale = 0.985f) { tier = t }
                        .clip(shape)
                        .background(if (on) AmalColors.accentSoft else AmalColors.surface2)
                        .border(1.5.dp, if (on) AmalColors.accent else Color.Transparent, shape)
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.size(22.dp).border(ring, if (on) AmalColors.accent else AmalColors.ink3, CircleShape))
                    Column(Modifier.weight(1f)) {
                        Text(tierTitle(t, scale), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                        Text(
                            if (enabled) tierDescription(t, scale, windows) else tr("Not available for the time you prayed"),
                            style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2,
                        )
                    }
                    Text("${t.percent(scale, overrides) ?: 0}%", style = MaterialTheme.typography.labelLarge, color = AmalColors.ink2)
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Text(
            when {
                tier == null -> tr("Pick how you prayed. It saves when you close this.")
                needsReason && reason == null -> tr("Pick a reason for the scale, or this won't be saved.")
                else -> tr("Saved when you close this.")
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (tier != null && !canSave) AmalColors.warm else AmalColors.ink2,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        if (log != null) {
            Spacer(Modifier.height(8.dp))
            SecondaryButton(tr("Clear this log"), color = AmalColors.ink2) {
                if (!closed) {
                    closed = true
                    val id = card.amal.id
                    vm.act { clear(id, date) }
                    onDismiss()
                }
            }
        }
    }

    if (pickTime) {
        val state = rememberTimePickerState(prayedAt.hour, prayedAt.minute, is24Hour = false)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            containerColor = AmalColors.surface,
            confirmButton = {
                TextButton(onClick = {
                    val t = LocalTime.of(state.hour, state.minute)
                    // Days run Fajr to Fajr: a time before Fajr belongs to the night after this date.
                    val fajr = times?.fajr?.toLocalTime() ?: LocalTime.MIDNIGHT
                    val afterMidnight = prayer != Prayer.FAJR && t < fajr
                    prayedAt = (if (afterMidnight) date.plusDays(1) else date).atTime(t)
                    pickTime = false
                }) { Text(tr("Set")) }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text(tr("Cancel")) } },
            text = { TimePicker(state) },
        )
    }
}

@Composable
fun CountSheet(row: AmalRow, date: LocalDate, vm: MainViewModel, onDismiss: () -> Unit) {
    val a = row.amal
    var value by remember { mutableIntStateOf(row.log?.value ?: 0) }
    var typing by remember { mutableStateOf(false) }
    val max = NumberEntry.MAX_COUNT
    val target = if (row.isQuota) row.quotaTimes else a.latest.target
    val unit = tr(when {
        row.isQuota -> "times"
        a.trackingType == TrackingType.DURATION -> "minutes"
        else -> a.template.unit ?: "times"
    })
    val steps = when {
        row.isQuota -> listOf(1)
        a.trackingType == TrackingType.DURATION -> listOf(5, 15, 30)
        target >= 300 -> listOf(1, 33, 100)
        target >= 50 -> listOf(1, 10, 33)
        else -> listOf(1, 5, 10)
    }
    AmalSheet(onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AmalTile(a, size = 44.dp)
            Column {
                Text(a.name, style = MaterialTheme.typography.titleLarge)
                Text(
                    if (row.isQuota) tr(if (row.amal.latest.recurrence.rule is app.amaltracker.domain.Rule.WeeklyQuota) "Goal: {0} {1} this week" else "Goal: {0} {1} this month", target, unit) else tr("Goal: {0} {1}", target, unit),
                    style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            StepButton(Glyph.Minus, tr("Less"), primary = false, enabled = value > 0) { n -> value = (value - steps.first() * n).coerceAtLeast(0) }
            Column(
                Modifier.weight(1f).press(label = tr("Type the count"), role = Role.Button) { typing = true },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("$value", style = MaterialTheme.typography.displayLarge, maxLines = 1)
                Text(
                    if (value >= target) tr("Goal of {0} reached", target) else tr("of {0} {1}, {2} to go", target, unit, target - value),
                    style = MaterialTheme.typography.bodyMedium, color = AmalColors.ink2,
                )
            }
            StepButton(Glyph.Plus, tr("More"), primary = true, enabled = value < max) { n -> value = (value + steps.first() * n).coerceAtMost(max) }
        }
        Spacer(Modifier.height(16.dp))
        MeterBar(value.toFloat() / target.coerceAtLeast(1))
        Spacer(Modifier.height(16.dp))
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            steps.drop(if (steps.size > 1) 1 else 0).forEach { st -> Chip("+$st", false) { value = (value + st).coerceAtMost(max) } }
            Chip(tr("Goal"), value == target) { value = target }
            Chip(tr("Type"), false) { typing = true }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            tr("Tap the number to type it, or hold + or - to go faster."),
            style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(24.dp))
        PrimaryButton(tr("Save")) {
            val id = a.id
            val v = value
            vm.act { setValue(id, date, v) }
            onDismiss()
        }
        if (row.log != null) {
            Spacer(Modifier.height(8.dp))
            SecondaryButton(tr("Clear this log"), color = AmalColors.ink2) {
                val id = a.id
                vm.act { clear(id, date) }
                onDismiss()
            }
        }
    }
    if (typing) NumberEntryDialog(a.name, value, 0, max, unit, onDismiss = { typing = false }) { value = it }
}

@Composable
private fun StepButton(glyph: Glyph, label: String, primary: Boolean, enabled: Boolean = true, onStep: (steps: Int) -> Unit) {
    Box(
        Modifier
            .size(58.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .repeatPress(enabled, label = label, bigRange = true, onStep = onStep)
            .then(if (primary) Modifier.boxShadow(AmalColors.glow, 14.dp, 29.dp) else Modifier)
            .clip(CircleShape)
            .then(if (primary) Modifier.background(accentBrush()) else Modifier.background(AmalColors.surface2)),
        contentAlignment = Alignment.Center,
    ) { GlyphIcon(glyph, size = 24.dp, color = if (primary) AmalColors.onAccent else AmalColors.ink, stroke = if (primary) 2.4f else 1.9f) }
}
