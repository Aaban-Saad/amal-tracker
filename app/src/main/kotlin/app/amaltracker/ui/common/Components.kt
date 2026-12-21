package app.amaltracker.ui.common

import app.amaltracker.i18n.tr
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.derivedStateOf
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.amaltracker.data.repo.AmalInfo
import app.amaltracker.domain.Category
import app.amaltracker.domain.Prayer
import app.amaltracker.ui.theme.AmalColors
import app.amaltracker.ui.theme.AmalRadii
import app.amaltracker.ui.theme.AmalSpacing
import app.amaltracker.ui.theme.PillShape
import app.amaltracker.ui.theme.StatusBarIcons
import app.amaltracker.ui.theme.accentBrush
import app.amaltracker.ui.theme.boxShadow
import app.amaltracker.ui.theme.glass
import app.amaltracker.ui.theme.glassSelected
import app.amaltracker.ui.theme.orbBrush
import app.amaltracker.ui.theme.press

/** Orb colours of the five prayers, light to deep: the sky at that hour. */
fun orbColors(category: Category, prayer: Prayer? = null): Triple<Color, Color, Color> = when (prayer) {
    Prayer.FAJR -> Triple(Color(0xFFFFE2B8), Color(0xFFF59E5B), Color(0xFFB5552B))
    Prayer.DHUHR -> Triple(Color(0xFFFFF4C2), Color(0xFFFFC857), Color(0xFFE08A1E))
    Prayer.ASR -> Triple(Color(0xFFFFE7B0), Color(0xFFF2A93B), Color(0xFFB86A16))
    Prayer.MAGHRIB -> Triple(Color(0xFFFFD1C2), Color(0xFFF27A6B), Color(0xFF8E3B6B))
    Prayer.ISHA -> Triple(Color(0xFFF4F1FF), Color(0xFFB7B0F0), Color(0xFF6A62BE))
    null -> categoryStyle(category).let { (_, bg, fg) -> Triple(lerp(bg, Color.White, 0.5f), bg, fg) }
}

/** Glyph, tile colour and ink of each category, as the template's amal icons. */
fun categoryStyle(c: Category): Triple<Glyph, Color, Color> = when (c) {
    Category.SALAH -> Triple(Glyph.Moon, Color(0xFFC9C2FF), Color(0xFF2E2770))
    Category.AZKAR -> Triple(Glyph.Sparkle, Color(0xFFFFD98F), Color(0xFF5A3A00))
    Category.TILAWAT -> Triple(Glyph.Book, Color(0xFFA9D2FF), Color(0xFF0D3266))
    Category.SADAQAH -> Triple(Glyph.Heart, Color(0xFFFFBBD0), Color(0xFF6B1530))
    Category.SAWM -> Triple(Glyph.Moon, Color(0xFFC9EDB0), Color(0xFF24461A))
    Category.DUA -> Triple(Glyph.Hand, Color(0xFFB8EFE6), Color(0xFF0E4A42))
    Category.ILM -> Triple(Glyph.Star, Color(0xFFFFD0B0), Color(0xFF5C2A0E))
    Category.OTHER -> Triple(Glyph.Leaf, Color(0xFFD9DEEE), Color(0xFF2A2E45))
}

/** A glossy prayer orb. */
@Composable
fun Orb(category: Category, prayer: Prayer? = null, size: Dp = 28.dp, dim: Boolean = false) {
    val (l, m, d) = orbColors(category, prayer)
    val px = with(LocalDensity.current) { size.toPx() }
    Box(
        Modifier
            .size(size)
            .alpha(if (dim) 0.45f else 1f)
            .boxShadow(m.copy(alpha = 0.55f), 7.dp, size / 2)
            .clip(CircleShape)
            .background(orbBrush(l, m, d, px)),
    )
}

/** An orb sunk in a round well, as on the salah cards. */
@Composable
fun OrbWell(category: Category, prayer: Prayer?, size: Dp = 42.dp, dim: Boolean = false) {
    Box(
        Modifier.size(size).clip(CircleShape).background(AmalColors.surface2).border(1.dp, AmalColors.line.copy(alpha = 0.6f), CircleShape),
        contentAlignment = Alignment.Center,
    ) { Orb(category, prayer, size * 0.66f, dim) }
}

/**
 * An amal's icon: a prayer's orb in its well, or a rounded tile in the
 * category's colour holding the amal's own emoji or the category glyph.
 */
@Composable
fun AmalTile(amal: AmalInfo, size: Dp = 42.dp, dim: Boolean = false) {
    if (amal.prayer != null) return OrbWell(amal.category, amal.prayer, size, dim)
    CategoryTile(amal.category, size, amal.icon, dim)
}

@Composable
fun CategoryTile(category: Category, size: Dp = 42.dp, emoji: String? = null, dim: Boolean = false) {
    val (glyph, bg, fg) = categoryStyle(category)
    val shape = RoundedCornerShape(size * 0.36f)
    Box(
        Modifier
            .size(size)
            .alpha(if (dim) 0.5f else 1f)
            .boxShadow(Color.Black.copy(alpha = 0.18f), 8.dp, size * 0.36f, offsetY = 3.dp)
            .clip(shape)
            .background(Brush.linearGradient(0f to lerp(bg, Color.White, 0.5f), 0.45f to bg, 1f to bg)),
        contentAlignment = Alignment.Center,
    ) {
        if (!emoji.isNullOrBlank()) Text(emoji, fontSize = (size.value * 0.44f).sp)
        else GlyphIcon(glyph, size = size * 0.48f, color = fg, stroke = 2f)
    }
}

/** Round tick: an empty ring, or the accent gradient with a check that pops in. */
@Composable
fun TickOrb(on: Boolean, size: Dp = 30.dp) {
    val pop = remember { Animatable(1f) }
    val was = remember { booleanArrayOf(on) }
    LaunchedEffect(on) {
        if (on && !was[0]) {
            pop.animateTo(1.2f, tween(180))
            pop.animateTo(1f, tween(320))
        }
        was[0] = on
    }
    Box(
        Modifier
            .size(size)
            .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
            .then(if (on) Modifier.boxShadow(AmalColors.glow, (6 + 12 * (pop.value - 1f) * 5).dp, size / 2) else Modifier)
            .clip(CircleShape)
            .then(if (on) Modifier.background(accentBrush()) else Modifier.border(2.dp, AmalColors.ink3, CircleShape)),
        contentAlignment = Alignment.Center,
    ) {
        if (on) GlyphIcon(Glyph.Check, size = size * 0.55f, color = AmalColors.onAccent, stroke = 3f)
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
            .then(if (onClick != null) Modifier.press(scale = 0.985f, onClick = onClick) else Modifier)
            .then(if (selected) Modifier.glassSelected() else Modifier.glass())
            .padding(padding),
        content = content,
    )
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, glyph: Glyph? = null, onClick: () -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .press(enabled, role = Role.Button, onClick = onClick)
            .boxShadow(if (enabled) AmalColors.glow else Color.Transparent, 16.dp, 27.dp)
            .clip(PillShape)
            .background(accentBrush())
            .padding(horizontal = 22.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        glyph?.let { GlyphIcon(it, size = 18.dp, color = AmalColors.onAccent) }
        Text(text, style = MaterialTheme.typography.labelLarge, color = AmalColors.onAccent)
    }
}

/** The template's ghost button: a quiet pill on the raised surface. */
@Composable
fun SecondaryButton(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = AmalColors.ink,
    enabled: Boolean = true,
    glyph: Glyph? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .press(enabled, role = Role.Button, onClick = onClick)
            .clip(PillShape)
            .background(AmalColors.surface2)
            .border(1.dp, AmalColors.glassLine, PillShape)
            .padding(horizontal = 22.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        glyph?.let { GlyphIcon(it, size = 18.dp, color = color) }
        Text(text, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

/** A round glass button. On the sky it takes the sky's glass and ink. */
@Composable
fun RoundIconButton(glyph: Glyph, contentDescription: String, size: Dp = 46.dp, sky: Sky? = null, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size)
            .press(label = contentDescription, role = Role.Button, onClick = onClick)
            .then(if (sky != null) Modifier.glass(CircleShape, sky.glass, sky.line) else Modifier.glass(CircleShape)),
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(glyph, size = size * 0.43f, color = sky?.ink ?: AmalColors.ink)
    }
}

@Composable
fun Chip(label: String, selected: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, glyph: Glyph? = null, onClick: () -> Unit) {
    Row(
        modifier
            .heightIn(min = 44.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .press(enabled, role = Role.Button, onClick = onClick)
            .clip(PillShape)
            .then(
                if (selected) Modifier.background(AmalColors.accentSoft).border(1.dp, AmalColors.accent, PillShape)
                else Modifier.background(AmalColors.surface2).border(1.dp, AmalColors.glassLine, PillShape),
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        glyph?.let { GlyphIcon(it, size = 16.dp, color = if (selected) AmalColors.onAccentSoft else AmalColors.ink, stroke = 2.4f) }
        Text(
            label, style = MaterialTheme.typography.labelMedium, maxLines = 1,
            color = if (selected) AmalColors.onAccentSoft else AmalColors.ink,
        )
    }
}

/** Two to four options in a pill; the chosen one is lifted onto the surface colour. */
@Composable
fun <T> Segmented(options: List<T>, selected: T, label: (T) -> String, modifier: Modifier = Modifier, sky: Sky? = null, onSelect: (T) -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .then(if (sky != null) Modifier.glass(PillShape, sky.glass, sky.line) else Modifier.clip(PillShape).background(AmalColors.surface2))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { o ->
            val on = o == selected
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .then(if (on) Modifier.boxShadow(AmalColors.shadow, 8.dp, 20.dp, offsetY = 2.dp) else Modifier)
                    .clip(PillShape)
                    .then(if (on) Modifier.background(AmalColors.surface) else Modifier)
                    .press(role = Role.Tab, scale = 0.96f) { onSelect(o) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    // Two lines, centred: "Around a prayer" (and longer Bangla) no longer ellipsizes on 360dp phones.
                    label(o), style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                    color = when {
                        on -> AmalColors.ink
                        sky != null -> sky.ink
                        else -> AmalColors.ink2
                    },
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(modifier.fillMaxWidth().padding(top = 22.dp, bottom = 10.dp), verticalAlignment = Alignment.Bottom) {
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, style = MaterialTheme.typography.labelMedium, color = AmalColors.ink2)
    }
}

/** Title bar of a pushed screen: a round back button and the title. */
@Composable
fun ScreenHeader(title: String, onBack: (() -> Unit)? = null, trailing: @Composable RowScope.() -> Unit = {}) {
    StatusBarIcons(dark = !AmalColors.isDark)
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (onBack != null) RoundIconButton(Glyph.Back, tr("Back"), onClick = onBack)
        Text(
            title, style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        trailing()
    }
}

/**
 * The slim strip of sky at the top of Groups, Stats and Profile, with the
 * screen title on it.
 */
@Composable
fun SkyHeader(sky: Sky, title: String, subtitle: String? = null, trailing: @Composable RowScope.() -> Unit = {}) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(Modifier.fillMaxWidth().height(top + 138.dp)) {
        SkyScene(sky, Modifier.fillMaxWidth().height(top + 138.dp), moon = Offset(262f, 58f), moonR = 13f, mosqueX = 338f, mosqueY = 92f, mosqueScale = 0.58f)
        Row(
            Modifier.fillMaxWidth().padding(top = top + 14.dp, start = 20.dp, end = 20.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.headlineSmall, color = sky.ink)
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = sky.ink2)
            }
            trailing()
        }
    }
}

/**
 * A tab's scrolling page under a sky. Once the sky has scrolled away, the
 * status bar gets a backdrop and icons for the theme instead of the sky.
 */
@Composable
fun SkyColumn(sky: Sky, heroHeight: Dp, scroll: ScrollState = rememberScrollState(), content: @Composable ColumnScope.() -> Unit) {
    val limit = with(LocalDensity.current) { (heroHeight - 48.dp).toPx() }
    val past by remember(limit) { derivedStateOf { scroll.value > limit } }
    StatusBarIcons(dark = if (past) !AmalColors.isDark else sky.light)
    Box(Modifier.fillMaxSize()) {
        // Room for the tab bar plus the system navigation bar, which is much
        // taller in 3-button mode than with gestures.
        Column(Modifier.verticalScroll(scroll).navigationBarsPadding().padding(bottom = AmalSpacing.navClearance), content = content)
        val a by animateFloatAsState(if (past) 1f else 0f, tween(200), label = "statusScrim")
        Box(
            Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars)
                .graphicsLayer { alpha = a }.background(AmalColors.bg.copy(alpha = 0.94f)),
        )
    }
}

/** A square icon on the raised surface, as in the template's settings list. */
@Composable
fun IconTile(glyph: Glyph, tint: Color = AmalColors.ink, background: Color = AmalColors.surface2, size: Dp = 42.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(AmalRadii.Tile)).background(background),
        contentAlignment = Alignment.Center,
    ) { GlyphIcon(glyph, size = size * 0.48f, color = tint) }
}

@Composable
fun SettingRow(
    title: String,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = { GlyphIcon(Glyph.Chevron, size = 20.dp, color = AmalColors.ink3) },
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .then(if (onClick != null) Modifier.press(scale = 0.985f, onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)
        }
        trailing?.invoke()
    }
}

@Composable
fun ToggleRow(title: String, subtitle: String?, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)
        }
        SwitchTrack(checked)
    }
}

/** The template's switch: an outlined track, or the accent gradient when on. */
@Composable
fun SwitchTrack(on: Boolean) {
    val x by animateDpAsState(if (on) 21.dp else 0.dp, tween(250), label = "switch")
    Box(
        Modifier
            .size(52.dp, 32.dp)
            .clip(PillShape)
            .then(if (on) Modifier.background(accentBrush()) else Modifier.background(AmalColors.surface2).border(1.5.dp, AmalColors.ink3, PillShape))
            .padding(4.5.dp),
    ) {
        Box(Modifier.offset(x = x).size(23.dp).clip(CircleShape).background(if (on) AmalColors.onAccent else AmalColors.ink3))
    }
}

@Composable
fun Divider() = Box(Modifier.fillMaxWidth().height(1.dp).background(AmalColors.line))

/** Colour families for tags and banners. */
enum class Tone { Accent, Warm, Rest, Neutral, Danger }

val Tone.fill: Color get() = when (this) {
    Tone.Accent -> AmalColors.accentSoft
    Tone.Warm -> AmalColors.warmSoft
    Tone.Rest -> AmalColors.restSoft
    Tone.Neutral -> AmalColors.surface2
    Tone.Danger -> AmalColors.error.copy(alpha = 0.16f)
}

val Tone.ink: Color get() = when (this) {
    Tone.Accent -> AmalColors.onAccentSoft
    Tone.Warm -> AmalColors.onWarmSoft
    Tone.Rest -> AmalColors.onRestSoft
    Tone.Neutral -> AmalColors.ink2
    Tone.Danger -> AmalColors.error
}

@Composable
fun Tag(text: String, tone: Tone = Tone.Warm, modifier: Modifier = Modifier, glyph: Glyph? = null) {
    Row(
        modifier.clip(PillShape).background(tone.fill).padding(horizontal = 9.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        glyph?.let { GlyphIcon(it, size = 13.dp, color = tone.ink) }
        Text(text, style = MaterialTheme.typography.labelSmall, color = tone.ink, textAlign = TextAlign.Center, maxLines = 1)
    }
}

/** A tinted note across the screen, as the template's rest and edit banners. */
@Composable
fun Banner(
    glyph: Glyph,
    body: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    tone: Tone = Tone.Rest,
    action: String? = null,
    onAction: () -> Unit = {},
    extra: @Composable ColumnScope.() -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AmalRadii.Banner))
            .background(tone.fill)
            .border(1.dp, AmalColors.glassLine, RoundedCornerShape(AmalRadii.Banner))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = if (action != null) Alignment.CenterVertically else Alignment.Top,
    ) {
        GlyphIcon(glyph, size = 20.dp, color = tone.ink)
        Column(Modifier.weight(1f)) {
            if (title != null) Text(title, style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp), color = tone.ink)
            Text(body, style = MaterialTheme.typography.bodySmall.copy(fontSize = 14.sp), color = tone.ink)
            extra()
        }
        if (action != null) {
            Text(
                action, style = MaterialTheme.typography.labelMedium, color = tone.ink,
                textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                modifier = Modifier.heightIn(min = 44.dp).press(role = Role.Button, onClick = onAction).padding(horizontal = 4.dp, vertical = 12.dp),
            )
        }
    }
}

/** An empty state or note: a glass card with an icon, a title and a line of help. */
@Composable
fun InfoCard(glyph: Glyph, title: String, body: String) {
    Row(
        Modifier.fillMaxWidth().glass().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IconTile(glyph, tint = AmalColors.onAccentSoft, background = AmalColors.accentSoft)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp), color = AmalColors.ink2)
        }
    }
}

/** A rounded progress bar; the accent gradient unless [color] is given. */
@Composable
fun MeterBar(fraction: Float, color: Color? = null, modifier: Modifier = Modifier, height: Dp = 10.dp) {
    Box(modifier.fillMaxWidth().height(height).clip(PillShape).background(AmalColors.surface2)) {
        val f = fraction.coerceIn(0f, 1f)
        if (f > 0f) Box(
            Modifier.fillMaxWidth(f).height(height).clip(PillShape)
                .then(if (color == null) Modifier.background(accentBrush()) else Modifier.background(color)),
        )
    }
}

/** A small rounded stat: icon, value and label, as the Qalb tiles. */
@Composable
fun StatTile(glyph: Glyph, value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier.glass(RoundedCornerShape(AmalRadii.Row)).padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        GlyphIcon(glyph, size = 20.dp, color = AmalColors.ink2)
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2, maxLines = 1)
    }
}

/** A person's initial on the accent gradient, as the template's member avatars. */
@Composable
fun Avatar(name: String, size: Dp = 40.dp, highlight: Boolean = false) {
    Box(
        Modifier.size(size).clip(CircleShape)
            .then(if (highlight) Modifier.background(accentBrush()) else Modifier.background(AmalColors.surface2)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.trim().take(1).uppercase().ifEmpty { "?" },
            style = MaterialTheme.typography.titleSmall.copy(fontSize = (size.value * 0.4f).sp),
            color = if (highlight) AmalColors.onAccent else AmalColors.ink,
        )
    }
}

/** A small round − or + button on the raised surface. */
@Composable
fun StepCircle(
    glyph: Glyph,
    contentDescription: String,
    size: Dp = 38.dp,
    enabled: Boolean = true,
    bigRange: Boolean = false,
    onStep: (steps: Int) -> Unit,
) {
    // Hold to keep stepping; see repeatPress.
    Box(
        Modifier.size(size).clip(CircleShape).background(AmalColors.surface2).alpha(if (enabled) 1f else 0.4f)
            .repeatPress(enabled, label = contentDescription, bigRange = bigRange, onStep = onStep),
        contentAlignment = Alignment.Center,
    ) { GlyphIcon(glyph, size = size * 0.45f, stroke = 2.2f) }
}
