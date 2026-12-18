package app.amaltracker.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.amaltracker.domain.Category
import app.amaltracker.domain.Prayer
import app.amaltracker.ui.theme.AmalColors
import app.amaltracker.ui.theme.AmalRadii
import app.amaltracker.ui.theme.PillShape
import app.amaltracker.ui.theme.glass
import app.amaltracker.ui.theme.glassSelected
import app.amaltracker.ui.theme.glow
import app.amaltracker.ui.theme.orbBrush

/** Orb colours: light, mid, deep. Prayers follow the sky; other amals their category. */
fun orbColors(category: Category, prayer: Prayer? = null): Triple<Color, Color, Color> = when (prayer) {
    Prayer.FAJR -> Triple(Color(0xFFFFD2A8), Color(0xFFF29A5B), Color(0xFFB5582A))
    Prayer.DHUHR -> Triple(Color(0xFFFFF2B8), Color(0xFFF5C84B), Color(0xFFC08A1E))
    Prayer.ASR -> Triple(Color(0xFFFFE9A8), Color(0xFFF2B84B), Color(0xFFB57A1E))
    Prayer.MAGHRIB -> Triple(Color(0xFFFFC2C2), Color(0xFFE8737A), Color(0xFFA03A4A))
    Prayer.ISHA -> Triple(Color(0xFFD2D8FF), Color(0xFF8C95F0), Color(0xFF4A4FB0))
    null -> when (category) {
        Category.SALAH -> Triple(Color(0xFFFFEBB0), Color(0xFFF5C26B), Color(0xFFB88430))
        Category.TILAWAT -> Triple(Color(0xFFD2E0FF), Color(0xFF6F9BFF), Color(0xFF3A5FC0))
        Category.AZKAR -> Triple(Color(0xFFFFE3B8), Color(0xFFF2B05B), Color(0xFFB0702A))
        Category.SAWM -> Triple(Color(0xFFE6DCFF), Color(0xFFB59BFF), Color(0xFF6A50C0))
        Category.SADAQAH -> Triple(Color(0xFFFFD6E3), Color(0xFFFF8FB1), Color(0xFFC04A72))
        Category.DUA -> Triple(Color(0xFFC8FFF6), Color(0xFF5ED6C8), Color(0xFF248A80))
        Category.ILM -> Triple(Color(0xFFD8F1FF), Color(0xFF8FD3FF), Color(0xFF3A8AC0))
        Category.OTHER -> Triple(Color(0xFFEAF0F7), Color(0xFFB9C6D6), Color(0xFF6F7D93))
    }
}

@Composable
fun Orb(category: Category, prayer: Prayer? = null, size: Dp = 38.dp, icon: String? = null, dim: Boolean = false) {
    val (l, m, d) = orbColors(category, prayer)
    val px = with(LocalDensity.current) { size.toPx() }
    Box(
        Modifier
            .size(size)
            .alpha(if (dim) 0.45f else 1f)
            .glow(m, 0.35f)
            .clip(CircleShape)
            .background(orbBrush(l, m, d, px)),
        contentAlignment = Alignment.Center,
    ) {
        if (!icon.isNullOrBlank()) Text(icon, fontSize = (size.value * 0.42f).sp)
    }
}

@Composable
fun AmalOrb(amal: app.amaltracker.data.repo.AmalInfo, size: Dp = 38.dp, showIcon: Boolean = true, dim: Boolean = false) =
    Orb(amal.category, amal.prayer, size, if (showIcon) amal.icon else null, dim)

@Composable
fun TickOrb(on: Boolean, size: Dp = 30.dp) {
    val px = with(LocalDensity.current) { size.toPx() }
    Box(
        Modifier
            .size(size)
            .then(if (on) Modifier.glow(AmalColors.Glow, 0.55f) else Modifier)
            .clip(CircleShape)
            .then(
                if (on) Modifier.background(orbBrush(AmalColors.GlowLight, AmalColors.GlowDeep, AmalColors.GlowDeeper, px))
                else Modifier.border(2.dp, AmalColors.TextPrimary.copy(alpha = 0.22f), CircleShape),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (on) GlyphIcon(Glyph.Check, size = size * 0.6f, color = AmalColors.OnGlow, stroke = 2.6f)
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .then(if (selected) Modifier.glassSelected() else Modifier.glass())
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
        content = content,
    )
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(PillShape)
            .background(Brush.verticalGradient(listOf(AmalColors.GlowLight, AmalColors.Glow)))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 15.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = AmalColors.OnGlow)
    }
}

@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier, color: Color = AmalColors.TextPrimary, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .glass(PillShape, fill = AmalColors.GlassFillStrong)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

@Composable
fun RoundIconButton(glyph: Glyph, contentDescription: String, size: Dp = 44.dp, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size)
            .glass(CircleShape)
            .clickable(onClickLabel = contentDescription, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(glyph, size = size * 0.45f)
    }
}

@Composable
fun Chip(label: String, selected: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier
            .heightIn(min = 38.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(PillShape)
            .then(
                if (selected) Modifier.background(AmalColors.Glow.copy(alpha = 0.2f)).border(1.dp, AmalColors.Glow.copy(alpha = 0.6f), PillShape)
                else Modifier.glass(PillShape),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) AmalColors.TextPrimary else AmalColors.TextSecondary, maxLines = 1)
    }
}

/** Two or three options in a glass pill, as the salah profile switch in the prototype. */
@Composable
fun <T> Segmented(options: List<T>, selected: T, label: (T) -> String, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .glass(PillShape)
            .padding(4.dp),
    ) {
        options.forEach { o ->
            val on = o == selected
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp)
                    .clip(PillShape)
                    .then(if (on) Modifier.background(AmalColors.GlassFillStrong).border(1.dp, AmalColors.GlassBorderStrong, PillShape) else Modifier)
                    .clickable { onSelect(o) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label(o), style = MaterialTheme.typography.labelMedium, color = if (on) AmalColors.TextPrimary else AmalColors.TextMuted)
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(modifier.fillMaxWidth().padding(top = 20.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, style = MaterialTheme.typography.bodySmall, color = AmalColors.TextSubtle)
    }
}

@Composable
fun ScreenHeader(title: String, onBack: (() -> Unit)? = null, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            RoundIconButton(Glyph.Back, "Back", size = 40.dp, onClick = onBack)
            Spacer(Modifier.width(12.dp))
        }
        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing()
    }
}

@Composable
fun SettingRow(
    title: String,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = { GlyphIcon(Glyph.Chevron, size = 18.dp, color = AmalColors.TextFaint) },
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AmalColors.TextSubtle)
        }
        trailing?.invoke()
    }
}

@Composable
fun ToggleRow(title: String, subtitle: String?, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    SettingRow(
        title, subtitle,
        trailing = {
            Switch(
                checked = checked, onCheckedChange = onChange, enabled = enabled,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = AmalColors.Glow, checkedThumbColor = AmalColors.OnGlow,
                    uncheckedTrackColor = AmalColors.GlassFillStrong, uncheckedThumbColor = AmalColors.TextMuted,
                    uncheckedBorderColor = AmalColors.GlassBorderStrong,
                ),
            )
        },
        onClick = if (enabled) ({ onChange(!checked) }) else null,
    )
}

@Composable
fun Divider() = Box(Modifier.fillMaxWidth().height(1.dp).background(AmalColors.Divider))

@Composable
fun Tag(text: String, color: Color = AmalColors.GlowText, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(AmalRadii.Field))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@Composable
fun InfoCard(glyph: Glyph, title: String, body: String) {
    Row(
        Modifier.fillMaxWidth().glass().padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlyphIcon(glyph, size = 20.dp, color = AmalColors.TextMuted)
        Column {
            Text(title, style = MaterialTheme.typography.labelMedium)
            Text(body, style = MaterialTheme.typography.bodySmall, color = AmalColors.TextSubtle)
        }
    }
}

/** A thin rounded progress bar on glass, as the prototype's meters. */
@Composable
fun MeterBar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    Box(modifier.fillMaxWidth().height(height).clip(PillShape).background(AmalColors.GlassFillStrong)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(height).clip(PillShape).background(color))
    }
}
