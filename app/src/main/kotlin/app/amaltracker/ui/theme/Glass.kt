package app.amaltracker.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max

/**
 * Frosted glass, as the template's `.gl`: a tinted see-through fill and a
 * hairline border. Compose cannot blur what is behind a view on every API
 * level, so the tint does the frosting.
 */
fun Modifier.glass(
    shape: Shape = RoundedCornerShape(AmalRadii.Card),
    fill: Color = AmalColors.glass,
    border: Color = AmalColors.glassLine,
): Modifier = this
    .clip(shape)
    .background(fill, shape)
    .border(1.dp, border, shape)

/** Chosen glass: accent border on the soft accent fill, as a picked option. */
fun Modifier.glassSelected(shape: Shape = RoundedCornerShape(AmalRadii.Card)): Modifier = this
    .clip(shape)
    .background(AmalColors.accentSoft, shape)
    .border(1.5.dp, AmalColors.accent, shape)

/** The accent gradient of buttons, ticks and the active tab, lit from the top left. */
fun accentBrush(): Brush = Brush.linearGradient(listOf(AmalColors.accent, AmalColors.accent2))

/**
 * CSS box-shadow: a blurred rounded rect drawn only outside the box, so it
 * never tints see-through glass. Used for soft shadows and for glow.
 * Needs API 28 for hardware shadow layers; older phones just skip it.
 */
fun Modifier.boxShadow(color: Color, blur: Dp, corner: Dp, offsetY: Dp = 0.dp, spread: Dp = 0.dp): Modifier = drawWithCache {
    val r = corner.toPx()
    val s = spread.toPx()
    val box = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r))) }
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color.copy(alpha = 1f).toArgb()
        setShadowLayer(blur.toPx().coerceAtLeast(1f), 0f, offsetY.toPx(), color.toArgb())
    }
    onDrawBehind {
        if (color.alpha == 0f) return@onDrawBehind
        clipPath(box, ClipOp.Difference) {
            drawIntoCanvas { it.nativeCanvas.drawRoundRect(-s, -s, size.width + s, size.height + s, r + s, r + s, paint) }
        }
    }
}

/** Soft round glow, as behind the active tab and the island. */
fun Modifier.glow(color: Color, alpha: Float = 0.35f): Modifier = drawBehind {
    drawCircle(
        Brush.radialGradient(
            listOf(color.copy(alpha = alpha), color.copy(alpha = 0f)),
            center = center,
            radius = max(size.width, size.height) / 2f,
        ),
    )
}

/** Glossy orb brush: lit top-left, deep bottom-right. */
fun orbBrush(light: Color, mid: Color, deep: Color, sizePx: Float): Brush = Brush.radialGradient(
    0f to light,
    0.55f to mid,
    1f to deep,
    center = Offset(sizePx * 0.35f, sizePx * 0.30f),
    radius = sizePx * 0.75f,
)

/** Clickable that presses in softly, as the template's buttons do. */
fun Modifier.press(
    enabled: Boolean = true,
    label: String? = null,
    role: Role? = null,
    scale: Float = 0.94f,
    onClick: () -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val k by animateFloatAsState(if (pressed) scale else 1f, tween(150), label = "press")
    this
        .graphicsLayer { scaleX = k; scaleY = k }
        .clickable(source, indication = null, enabled = enabled, onClickLabel = label, role = role, onClick = onClick)
}

/** The page behind every screen: the theme's two-tone gradient with a soft glow at the top right. */
@Composable
fun BackdropBox(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier
            .fillMaxSize()
            .drawBehind {
                val p = AmalColors
                drawRect(Brush.linearGradient(listOf(p.bg, p.bg2), start = Offset.Zero, end = Offset(size.width * 0.6f, size.height)))
                val c = Offset(size.width * 0.75f, -size.height * 0.05f)
                drawCircle(Brush.radialGradient(listOf(p.bgGlow, Color.Transparent), center = c, radius = size.width * 1.1f), size.width * 1.1f, c)
            },
        content = content,
    )
}
