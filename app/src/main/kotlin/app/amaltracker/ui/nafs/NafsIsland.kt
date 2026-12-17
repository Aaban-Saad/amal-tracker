package app.amaltracker.ui.nafs

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import app.amaltracker.domain.NafsMood
import app.amaltracker.ui.theme.nafsPalette

/**
 * First pass of the nafs: a soft 3D tree glowing on a floating island,
 * coloured by [mood]. This is a placeholder to prove the palette and the
 * float animation on a phone; the detailed tree (stages, fruit, lantern,
 * fireflies, weather) is built in M4.
 *
 * Drawn in the prototype's 300 x 320 viewBox and scaled to fit.
 */
@Composable
fun NafsIsland(mood: NafsMood, modifier: Modifier = Modifier) {
    val palette = nafsPalette(mood)
    val transition = rememberInfiniteTransition(label = "float")
    val lift by transition.animateFloat(
        initialValue = 0f,
        targetValue = -8f,
        animationSpec = infiniteRepeatable(tween(3000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "lift",
    )
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.7f,
        animationSpec = infiniteRepeatable(tween(2500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse",
    )

    Canvas(modifier.aspectRatio(300f / 320f)) {
        val k = size.width / 300f
        fun p(x: Float, y: Float) = Offset(x * k, y * k)

        // Halo
        drawCircle(
            Brush.radialGradient(
                0f to palette.glow.copy(alpha = 0.55f * pulse),
                0.55f to palette.glow.copy(alpha = 0.14f * pulse),
                1f to Color.Transparent,
                center = p(150f, 150f), radius = 150f * k,
            ),
            radius = 150f * k, center = p(150f, 150f),
        )

        withTransform({ translate(top = lift * k) }) {
            // Rock under the island
            val rock = Path().apply {
                moveTo(60f * k, 214f * k)
                cubicTo(80f * k, 290f * k, 130f * k, 300f * k, 150f * k, 306f * k)
                cubicTo(170f * k, 300f * k, 220f * k, 290f * k, 240f * k, 214f * k)
                close()
            }
            drawPath(rock, Brush.verticalGradient(palette.earth, startY = 210f * k, endY = 306f * k))

            // Grass top
            drawOval(
                Brush.radialGradient(
                    palette.grass, center = p(135f, 205f), radius = 110f * k,
                ),
                topLeft = p(56f, 196f), size = Size(188f * k, 40f * k),
            )

            // Trunk
            val trunk = Path().apply {
                moveTo(141f * k, 214f * k)
                cubicTo(144f * k, 180f * k, 146f * k, 150f * k, 144f * k, 120f * k)
                lineTo(156f * k, 120f * k)
                cubicTo(154f * k, 150f * k, 156f * k, 180f * k, 159f * k, 214f * k)
                close()
            }
            drawPath(trunk, Brush.horizontalGradient(listOf(Color(0xFF9A6B4E), Color(0xFF5A3A2C)), 140f * k, 160f * k))

            // Canopy: soft spheres, back to front
            listOf(
                Triple(104f, 136f, 40f), Triple(196f, 134f, 42f), Triple(124f, 82f, 36f),
                Triple(178f, 84f, 34f), Triple(150f, 104f, 54f), Triple(150f, 150f, 42f),
            ).forEach { (x, y, r) -> sphere(p(x, y), r * k, palette.canopy) }
        }
    }
}

private fun DrawScope.sphere(c: Offset, r: Float, canopy: List<Color>) {
    drawCircle(
        Brush.radialGradient(
            0f to canopy[0], 0.38f to canopy[1], 0.85f to canopy[2], 1f to canopy[3],
            center = Offset(c.x - r * 0.28f, c.y - r * 0.40f), radius = r * 1.5f,
        ),
        radius = r, center = c,
    )
    // Gloss highlight
    drawOval(
        Color.White.copy(alpha = 0.35f),
        topLeft = Offset(c.x - r * 0.68f, c.y - r * 0.64f),
        size = Size(r * 0.72f, r * 0.44f),
    )
}
