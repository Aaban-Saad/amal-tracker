package app.amaltracker.ui.common

import app.amaltracker.i18n.tr
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.amaltracker.domain.NumberEntry
import app.amaltracker.ui.amals.fieldColors
import app.amaltracker.ui.theme.AmalColors
import app.amaltracker.ui.theme.AmalRadii
import app.amaltracker.ui.theme.PillShape
import app.amaltracker.ui.theme.glass
import app.amaltracker.ui.theme.press
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Like [press], but holding the button keeps stepping, faster the longer it is held.
 * A tap calls [onStep] once with 1; each repeat calls it with how many steps to move.
 */
fun Modifier.repeatPress(
    enabled: Boolean = true,
    label: String? = null,
    bigRange: Boolean = false,
    scale: Float = 0.94f,
    onStep: (steps: Int) -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val k by animateFloatAsState(if (pressed) scale else 1f, tween(150), label = "press")
    val step by rememberUpdatedState(onStep)
    val on by rememberUpdatedState(enabled)
    val big by rememberUpdatedState(bigRange)
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    this
        .graphicsLayer { scaleX = k; scaleY = k }
        .semantics {
            role = Role.Button
            onClick(label) { if (on) step(1); on }
            if (!enabled) disabled()
        }
        .pointerInput(Unit) {
            detectTapGestures(onPress = { offset ->
                if (!on) return@detectTapGestures
                val press = PressInteraction.Press(offset)
                source.emit(press)
                var repeated = false
                val job = scope.launch {
                    delay(NumberEntry.HOLD_DELAY_MS)
                    var i = 0
                    while (isActive && on) {
                        repeated = true
                        step(NumberEntry.repeatMultiplier(i, big))
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        delay(NumberEntry.repeatDelayMs(i))
                        i++
                    }
                }
                val released = tryAwaitRelease()
                job.cancel()
                // A short tap steps once, on release, so a finger that starts a scroll doesn't change the number.
                if (released && !repeated && on) step(1)
                source.emit(if (released) PressInteraction.Release(press) else PressInteraction.Cancel(press))
            })
        }
}

/** A dialog with the number keyboard to type a value straight in. */
@Composable
fun NumberEntryDialog(
    title: String,
    value: Int,
    min: Int,
    max: Int,
    unit: String? = null,
    onDismiss: () -> Unit,
    onSet: (Int) -> Unit,
) {
    val start = value.toString()
    var text by remember { mutableStateOf(TextFieldValue(start, TextRange(0, start.length))) }
    val parsed = NumberEntry.parse(text.text, min, max)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val set = { parsed?.let { onSet(it); onDismiss() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AmalColors.surface,
        shape = RoundedCornerShape(AmalRadii.Sheet),
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { v -> text = v.copy(text = v.text.filter { it.isDigit() }.take(9)) },
                label = { Text(unit?.let { tr(it) }?.replaceFirstChar { it.uppercase() } ?: tr("Number")) },
                supportingText = {
                    val raw = text.text.toLongOrNull()
                    Text(
                        if (raw != null && (raw > max || raw < min)) if (raw > max) tr("Kept to {0}, the most allowed", max) else tr("Kept to {0}, the least allowed", min)
                        else tr("From {0} to {1}", min, max),
                        color = AmalColors.ink2,
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { set() }),
                textStyle = MaterialTheme.typography.titleLarge,
                colors = fieldColors(),
                shape = RoundedCornerShape(AmalRadii.Field),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        },
        confirmButton = { TextButton(onClick = { set() }, enabled = parsed != null) { Text(tr("Set"), color = if (parsed != null) AmalColors.accent else AmalColors.ink3) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel"), color = AmalColors.ink2) } },
    )
}

/**
 * A labelled number with - and + on either side. Tap the number to type it;
 * hold - or + to keep going. [flat] is the plainer look used inside sheets.
 */
@Composable
fun Stepper(label: String, value: Int, min: Int, max: Int, step: Int = 1, flat: Boolean = false, onChange: (Int) -> Unit) {
    var typing by remember { mutableStateOf(false) }
    val big = NumberEntry.isBigRange(min, max, step)
    Row(
        Modifier.fillMaxWidth()
            .then(
                if (flat) Modifier.clip(RoundedCornerShape(AmalRadii.Option)).background(AmalColors.surface2.copy(alpha = 0.5f))
                else Modifier.glass(RoundedCornerShape(AmalRadii.Option)),
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = if (flat) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        StepCircle(Glyph.Minus, tr("Less {0}", label), enabled = value > min, bigRange = big) { n -> onChange((value - step * n).coerceAtLeast(min)) }
        Spacer(Modifier.width(6.dp))
        TypeableNumber(value, tr("Type {0}", label)) { typing = true }
        Spacer(Modifier.width(6.dp))
        StepCircle(Glyph.Plus, tr("More {0}", label), enabled = value < max, bigRange = big) { n -> onChange((value + step * n).coerceAtMost(max)) }
    }
    if (typing) NumberEntryDialog(label, value, min, max, onDismiss = { typing = false }, onSet = onChange)
}

/** The number between - and +, drawn as a pill so it reads as something to tap. */
@Composable
private fun TypeableNumber(value: Int, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .widthIn(min = 56.dp)
            .heightIn(min = 38.dp)
            .clip(PillShape)
            .border(1.dp, AmalColors.line, PillShape)
            .press(label = label, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text("$value", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}
