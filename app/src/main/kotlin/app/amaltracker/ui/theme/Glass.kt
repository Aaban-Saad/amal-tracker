package app.amaltracker.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import kotlin.math.max

/**
 * Frosted glass surface. Compose cannot blur what is behind a view on all
 * API levels, so the frost is faked with a faint white fill, a hairline
 * border and a soft top highlight. It reads the same on dark gradients.
 */
fun Modifier.glass(
    shape: Shape = RoundedCornerShape(AmalRadii.Card),
    fill: Color = AmalColors.GlassFill,
    border: Color = AmalColors.GlassBorder,
): Modifier = this
    .clip(shape)
    .background(
        Brush.verticalGradient(listOf(fill.copy(alpha = fill.alpha * 1.4f), fill)),
        shape,
    )
    .border(1.dp, border, shape)

/** Selected glass: green-tinted, used for "now" cards and chosen options. */
fun Modifier.glassSelected(shape: Shape = RoundedCornerShape(AmalRadii.Card)): Modifier = this
    .clip(shape)
    .background(
        Brush.verticalGradient(listOf(AmalColors.Glow.copy(alpha = 0.22f), AmalColors.Glow.copy(alpha = 0.05f))),
        shape,
    )
    .border(1.dp, AmalColors.Glow.copy(alpha = 0.45f), shape)

/** Soft round glow, as behind the nav focus and the island. */
fun Modifier.glow(color: Color, alpha: Float = 0.35f): Modifier = drawBehind {
    drawCircle(
        Brush.radialGradient(
            listOf(color.copy(alpha = alpha), color.copy(alpha = 0f)),
            center = center,
            radius = max(size.width, size.height) / 2f,
        ),
    )
}

/** Glossy orb brush: lit top-left, deep bottom-right. Used for ticks and buttons. */
fun orbBrush(light: Color, mid: Color, deep: Color, sizePx: Float): Brush = Brush.radialGradient(
    0f to light,
    0.6f to mid,
    1f to deep,
    center = Offset(sizePx * 0.35f, sizePx * 0.30f),
    radius = sizePx * 0.75f,
)

enum class Backdrop { Today, Night, Purple, Blue, Dawn }

/** Full-screen gradient background with the faint green and violet haze. */
@Composable
fun BackdropBox(
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .fillMaxSize()
            .background(AmalColors.Night)
            .drawBehind {
                val w = size.width
                val h = size.height
                val brush = when (backdrop) {
                    Backdrop.Today -> Brush.radialGradient(
                        AmalBackdrops.Today, center = Offset(w / 2, h * 0.2f), radius = h * 0.6f,
                    )
                    Backdrop.Night -> Brush.radialGradient(
                        AmalBackdrops.Night, center = Offset(w / 2, h * 0.28f), radius = h * 0.55f,
                    )
                    Backdrop.Dawn -> Brush.radialGradient(
                        AmalBackdrops.Dawn, center = Offset(w / 2, h * 0.3f), radius = h * 0.6f,
                    )
                    Backdrop.Purple -> Brush.verticalGradient(AmalBackdrops.Purple)
                    Backdrop.Blue -> Brush.verticalGradient(AmalBackdrops.Blue)
                }
                drawRect(brush)
                // Haze, as in .bgx
                drawCircle(
                    Brush.radialGradient(
                        listOf(AmalColors.Glow.copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(w * 0.15f, h * 0.08f), radius = w * 0.6f,
                    ),
                    radius = w * 0.6f, center = Offset(w * 0.15f, h * 0.08f),
                )
                drawCircle(
                    Brush.radialGradient(
                        listOf(AmalColors.Haze.copy(alpha = 0.11f), Color.Transparent),
                        center = Offset(w * 0.85f, h * 0.3f), radius = w * 0.5f,
                    ),
                    radius = w * 0.5f, center = Offset(w * 0.85f, h * 0.3f),
                )
            },
        content = content,
    )
}
