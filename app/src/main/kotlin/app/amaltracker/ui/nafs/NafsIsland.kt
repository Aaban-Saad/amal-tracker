package app.amaltracker.ui.nafs

import app.amaltracker.i18n.tr
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.amaltracker.domain.GrowthStage
import app.amaltracker.domain.NafsMood
import app.amaltracker.ui.theme.NafsAccents
import app.amaltracker.ui.theme.NafsPalette
import app.amaltracker.ui.theme.nafsPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The nafs: a glowing tree on a floating island, ported from the HTML
 * prototype (design/prototype/island.js) and drawn in its 300 x 320 viewBox.
 *
 * [stage] sets the tree's size and shape, [mood] its colours and weather
 * (fireflies, falling leaves, snow). [resting] is the moonlit scene for
 * excused days: a moon and stars, and no sign of decline.
 */
@Composable
fun NafsIsland(
    mood: NafsMood,
    modifier: Modifier = Modifier,
    stage: GrowthStage = GrowthStage.MATURE,
    resting: Boolean = false,
    lantern: Boolean = false,
    fruit: Int? = null,
    animate: Boolean = true,
) {
    // Resting never shows decline: a wilting or dormant tree rests as a steady one.
    val shown = if (resting && mood.minHealth < NafsMood.STEADY.minHealth) NafsMood.STEADY else mood
    val palette = nafsPalette(shown)
    // One clock for every motion: all periods (3, 4, 5, 6 s) divide 60 s.
    val time: State<Float> = if (animate) {
        rememberInfiniteTransition(label = "nafs").animateFloat(
            0f, 60f, infiniteRepeatable(tween(60_000, easing = LinearEasing), RepeatMode.Restart), label = "t",
        )
    } else remember { mutableFloatStateOf(0f) }
    val label = "${stage.label}, ${tr(shown.name.lowercase().replaceFirstChar { it.uppercase() })}" + if (resting) tr(", resting") else ""

    Canvas(modifier.aspectRatio(300f / 320f).semantics { contentDescription = tr("Qalb tree: {0}", label) }) {
        val k = size.width / 300f
        scale(k, k, pivot = Offset.Zero) {
            drawIsland(time.value, shown, palette, stage.ordinal, resting, lantern, fruit, animate)
        }
    }
}

/**
 * One still frame of the tree, drawn straight onto a canvas in the 300 x 320
 * viewBox, for the home-screen widget.
 */
internal fun DrawScope.drawQalbStill(mood: NafsMood, stage: GrowthStage, resting: Boolean, lantern: Boolean) {
    val shown = if (resting && mood.minHealth < NafsMood.STEADY.minHealth) NafsMood.STEADY else mood
    drawIsland(0f, shown, nafsPalette(shown), stage.ordinal, resting, lantern, null, animate = false)
}

/** 0 to 1 and back over [period] seconds, eased like CSS ease-in-out. */
private fun wave(t: Float, period: Float, delay: Float = 0f): Float = ((1 - cos(2 * PI * ((t + delay) / period))) / 2).toFloat()

private fun phase(t: Float, period: Float, delay: Float): Float = (((t + delay) / period) % 1f + 1f) % 1f

private val CANOPY = listOf(
    emptyList(),
    listOf(Triple(150f, 150f, 30f), Triple(126f, 164f, 22f), Triple(174f, 162f, 23f)),
    listOf(Triple(150f, 118f, 46f), Triple(112f, 146f, 34f), Triple(188f, 144f, 36f), Triple(150f, 154f, 36f)),
    listOf(Triple(150f, 104f, 54f), Triple(104f, 136f, 40f), Triple(196f, 134f, 42f), Triple(124f, 82f, 36f), Triple(178f, 84f, 34f), Triple(150f, 150f, 42f)),
    listOf(Triple(150f, 100f, 56f), Triple(100f, 134f, 42f), Triple(200f, 132f, 44f), Triple(122f, 78f, 38f), Triple(180f, 80f, 36f), Triple(150f, 148f, 44f)),
)
private val TRUNK_W = floatArrayOf(0f, 10f, 13f, 18f, 20f)
private val TRUNK_TOP = floatArrayOf(0f, 168f, 150f, 140f, 136f)
private val FRUIT_AT = listOf(118f to 124f, 186f to 118f, 150f to 82f, 104f to 150f, 200f to 150f, 160f to 140f, 132f to 96f, 176f to 98f)
private val FLY_AT = listOf(48f to 120f, 252f to 96f, 230f to 186f, 66f to 176f, 100f to 52f, 214f to 46f, 268f to 150f)
private val STAR_AT = listOf(40f to 40f, 262f to 120f, 70f to 98f, 220f to 22f, 30f to 168f, 276f to 70f, 120f to 18f)

private val Fruit = listOf(Color(0xFFFFF6D6), Color(0xFFFFC857), Color(0xFFE0812F))
private val Bark = listOf(Color(0xFF6B4430), Color(0xFFB3825C), Color(0xFF5A3826))
private val Firefly = Color(0xFFFFF3B0)
private val Moon = Color(0xFFF4F1FF)
private val MoonGlow = Color(0xFFAFC8FF)

private fun DrawScope.drawIsland(
    t: Float, mood: NafsMood, p: NafsPalette, stage: Int, resting: Boolean, lantern: Boolean, fruitOverride: Int?, animate: Boolean,
) {
    val dormant = mood == NafsMood.DORMANT
    val wilting = mood == NafsMood.WILTING

    // Halo, pulsing
    val pulse = if (animate) wave(t, 5f) else 0f
    val glow = if (resting) lerp(p.glow, MoonGlow, 0.6f) else p.glow
    scale(1f - 0.06f * pulse, pivot = Offset(150f, 150f)) {
        drawCircle(
            Brush.radialGradient(
                0f to glow.copy(alpha = 0.55f * (1f - 0.3f * pulse)), 0.55f to glow.copy(alpha = 0.14f * (1f - 0.3f * pulse)), 1f to Color.Transparent,
                center = Offset(150f, 150f), radius = 148f,
            ),
            radius = 148f, center = Offset(150f, 150f),
        )
    }
    if (resting) drawMoonAndStars(t, animate)

    // Shadow below
    softOval(Offset(150f, 306f), 78f, 12f, Color.Black.copy(alpha = 0.35f))

    val lift = if (animate) -8f * wave(t, 6f) else 0f
    translate(top = lift) {
        drawBody(p, dormant, wilting, stage)
        drawCanopy(p, dormant, stage)

        val nFruit = fruitOverride ?: when {
            mood == NafsMood.FLOURISHING -> if (stage >= 3) 7 else 3
            mood == NafsMood.HEALTHY && stage == 4 -> 5
            else -> 0
        }
        if (stage > 0) FRUIT_AT.take(nFruit).forEach { (x, y) ->
            val r = if (stage >= 3) 7f else 5f
            glowDot(Offset(x, y), r, Fruit[1])
            drawCircle(
                Brush.radialGradient(0f to Fruit[0], 0.45f to Fruit[1], 1f to Fruit[2], center = Offset(x - 0.3f * r, y - 0.4f * r), radius = r * 2f),
                radius = r, center = Offset(x, y),
            )
            drawCircle(Color.White.copy(alpha = 0.9f), 1.8f, Offset(x - 2f, y - 2.5f))
        }

        if (lantern || (mood == NafsMood.FLOURISHING && stage >= 3)) {
            val swing = if (animate) 6f * wave(t, 3f) else 0f
            rotate(swing, pivot = Offset(196f, 150f)) {
                drawLine(Color(0xFF3A2A20), Offset(196f, 150f), Offset(196f, 168f), 1.5f)
                glowDot(Offset(196f, 177f), 9f, NafsAccents.Lantern)
                drawRoundRect(NafsAccents.Lantern, Offset(189f, 168f), Size(14f, 18f), CornerRadius(5f))
                drawRoundRect(NafsAccents.LanternCore, Offset(192f, 172f), Size(8f, 10f), CornerRadius(3f))
            }
        }
    }

    // Weather, outside the floating body
    val flies = if (resting) 0 else when (mood) {
        NafsMood.FLOURISHING -> 7; NafsMood.HEALTHY -> 4; NafsMood.STEADY -> 2; else -> 0
    }
    FLY_AT.take(flies).forEachIndexed { i, (x, y) ->
        val w = if (animate) wave(t, 4f, 0.9f * i) else 1f
        glowDot(Offset(x + 6f * w, y - 10f * w), 3f, Firefly, alpha = 0.25f + 0.75f * w)
    }
    if (dormant) repeat(14) { i ->
        val ph = if (animate) phase(t, 5f, 0.7f * i) else 0.3f
        drawCircle(
            Color.White.copy(alpha = 0.8f * (1f - ph)), 1.5f + i % 3,
            Offset(30f + (i * 37) % 240, 20f + (i * 53) % 200 - 20f + 80f * ph),
        )
    }
    if (wilting && !resting) repeat(4) { i ->
        val ph = if (animate) phase(t, 6f, 1.6f * i) else 0.2f
        val c = Offset(110f + i * 28 + 30f * ph, 120f + i * 8 + 120f * ph)
        rotate(200f * ph, pivot = c) {
            drawOval(NafsAccents.FallingLeaf.copy(alpha = 1f - ph), Offset(c.x - 6f, c.y - 3f), Size(12f, 6f))
        }
    }
}

private fun DrawScope.drawBody(p: NafsPalette, dormant: Boolean, wilting: Boolean, stage: Int) {
    val rock = Path().apply {
        moveTo(42f, 226f)
        cubicTo(44f, 268f, 92f, 300f, 150f, 300f)
        cubicTo(208f, 300f, 256f, 268f, 258f, 226f)
        close()
    }
    drawPath(rock, Brush.verticalGradient(0f to p.earth[0], 0.6f to p.earth[1], 1f to p.earth[2], startY = 226f, endY = 300f))
    drawPath(
        Path().apply { moveTo(70f, 250f); cubicTo(90f, 262f, 118f, 268f, 150f, 268f) },
        Color.White.copy(alpha = 0.08f), style = Stroke(3f, cap = StrokeCap.Round),
    )
    drawPath(
        Path().apply { moveTo(150f, 300f); cubicTo(140f, 306f, 136f, 312f, 140f, 316f) },
        p.earth[1], style = Stroke(5f, cap = StrokeCap.Round),
    )
    // Grass top
    drawOval(
        Brush.radialGradient(listOf(p.grass[0], p.grass[1]), center = Offset(139f, 216f), radius = 150f),
        Offset(41f, 192f), Size(218f, 68f),
    )
    drawOval(Color.White.copy(alpha = 0.35f), Offset(46f, 194f), Size(208f, 60f), style = Stroke(1.5f))
    // Stones
    drawOval(if (dormant) Color(0xFFDDE6F8) else Color(0xFFB8C2BC), Offset(85f, 224f), Size(22f, 12f))
    drawOval(Color.White.copy(alpha = 0.6f), Offset(88f, 225f), Size(12f, 6f))
    drawOval(if (dormant) Color(0xFFDDE6F8) else Color(0xFFA9B4AE), Offset(207f, 232f), Size(14f, 8f))

    if (!dormant && !wilting) {
        listOf(Triple(80f, 218f, 0), Triple(206f, 220f, 1), Triple(226f, 228f, 2), Triple(118f, 236f, 3)).forEach { (x, y, c) ->
            drawCircle(NafsAccents.Flowers[c], 4f, Offset(x, y))
            drawCircle(NafsAccents.FlowerCentre, 1.6f, Offset(x, y))
        }
    }
    if (wilting) {
        listOf(Triple(92f, 222f, 20f), Triple(198f, 230f, -30f), Triple(170f, 238f, 60f), Triple(122f, 232f, -10f)).forEach { (x, y, a) ->
            rotate(a, pivot = Offset(x, y)) { drawOval(Color(0xFFE0A04A), Offset(x - 6f, y - 3f), Size(12f, 6f)) }
        }
    }

    if (stage > 0) {
        val w = TRUNK_W[stage]
        val b = 226f
        val top = TRUNK_TOP[stage]
        drawOval(Color.Black.copy(alpha = 0.2f), Offset(150f - w * 2.2f, b + 2f - w * 0.5f), Size(w * 4.4f, w))
        val trunk = Path().apply {
            moveTo(150f - w, b)
            cubicTo(150f - w * 0.8f, b - 30f, 150f - w * 0.55f, top + 20f, 150f - w * 0.4f, top)
            lineTo(150f + w * 0.4f, top)
            cubicTo(150f + w * 0.55f, top + 20f, 150f + w * 0.8f, b - 30f, 150f + w, b)
            close()
        }
        val bark = Brush.horizontalGradient(0f to Bark[0], 0.45f to Bark[1], 1f to Bark[2], startX = 150f - w, endX = 150f + w)
        drawPath(trunk, bark)
        if (stage >= 2) {
            drawPath(
                Path().apply { moveTo(150f + w * 0.3f, b - 40f); quadraticTo(172f, b - 58f, 184f, b - 84f) },
                bark, style = Stroke(w * 0.6f, cap = StrokeCap.Round),
            )
            drawPath(
                Path().apply { moveTo(150f - w * 0.3f, b - 50f); quadraticTo(130f, b - 64f, 118f, b - 88f) },
                bark, style = Stroke(w * 0.55f, cap = StrokeCap.Round),
            )
        }
    } else {
        // Seedling: a stem and two leaves
        drawPath(
            Path().apply { moveTo(150f, 226f); cubicTo(150f, 210f, 148f, 196f, 150f, 182f) },
            Color(0xFF3E8E63), style = Stroke(5f, cap = StrokeCap.Round),
        )
        val left = Path().apply { moveTo(150f, 186f); cubicTo(138f, 160f, 112f, 158f, 100f, 170f); cubicTo(112f, 192f, 136f, 194f, 150f, 186f); close() }
        val right = Path().apply { moveTo(150f, 180f); cubicTo(160f, 152f, 188f, 146f, 202f, 158f); cubicTo(192f, 182f, 166f, 188f, 150f, 180f); close() }
        drawPath(left, sphereBrush(p, Rect(100f, 158f, 150f, 192f)))
        drawPath(right, sphereBrush(p, Rect(150f, 146f, 202f, 186f)))
        gloss(Offset(118f, 172f), 8f, 4f, -20f)
        gloss(Offset(180f, 162f), 8f, 4f, -25f)
    }
}

private fun DrawScope.drawCanopy(p: NafsPalette, dormant: Boolean, stage: Int) {
    val spheres = CANOPY[stage]
    val bumps = if (stage >= 2) spheres.flatMapIndexed { i, (x, y, r) ->
        (0..2).map { k ->
            val a = -PI * (0.15 + 0.35 * k) + if (i % 2 == 1) 0.3 else -0.2
            Triple(x + cos(a).toFloat() * r * 0.82f, y + sin(a).toFloat() * r * 0.82f, r * 0.36f)
        }
    } else emptyList()
    val shade = { c: Offset, r: Float ->
        Brush.radialGradient(0f to p.canopy[1], 0.7f to p.canopy[2], 1f to p.canopy[3], center = Offset(c.x - 0.2f * r, c.y - 0.4f * r), radius = 1.6f * r)
    }
    spheres.forEach { (x, y, r) -> val c = Offset(x + 3f, y + 6f); drawCircle(shade(c, r), r, c) }
    bumps.forEach { (x, y, r) -> val c = Offset(x + 1f, y + 2f); drawCircle(shade(c, r), r, c) }
    bumps.forEach { (x, y, r) -> drawCircle(sphereBrush(p, Rect(Offset(x, y), r)), r, Offset(x, y)) }
    spheres.forEach { (x, y, r) ->
        drawCircle(sphereBrush(p, Rect(Offset(x, y), r)), r, Offset(x, y))
        gloss(Offset(x - r * 0.32f, y - r * 0.42f), r * 0.36f, r * 0.22f, -25f)
    }
    if (dormant) spheres.forEach { (x, y, r) ->
        val cap = Path().apply {
            moveTo(x - r * 0.8f, y - r * 0.35f)
            quadraticTo(x, y - r * 1.15f, x + r * 0.8f, y - r * 0.35f)
            quadraticTo(x, y - r * 0.6f, x - r * 0.8f, y - r * 0.35f)
            close()
        }
        drawPath(cap, Color.White.copy(alpha = 0.9f))
    }
}

/** The prototype's sphere gradient: lit from the upper left (cx .36, cy .3, r .75 of the box). */
private fun sphereBrush(p: NafsPalette, box: Rect) = Brush.radialGradient(
    0f to p.canopy[0], 0.38f to p.canopy[1], 0.85f to p.canopy[2], 1f to p.canopy[3],
    center = Offset(box.left + box.width * 0.36f, box.top + box.height * 0.3f), radius = 0.75f * maxOf(box.width, box.height),
)

/** A soft white highlight, standing in for the prototype's blurred ellipse. */
private fun DrawScope.gloss(c: Offset, rx: Float, ry: Float, angle: Float) {
    rotate(angle, pivot = c) {
        scale(1f, ry / rx, pivot = c) {
            drawCircle(Brush.radialGradient(0f to Color.White.copy(alpha = 0.6f), 1f to Color.Transparent, center = c, radius = rx * 1.3f), rx * 1.3f, c)
        }
    }
}

private fun DrawScope.softOval(c: Offset, rx: Float, ry: Float, color: Color) {
    scale(1f, ry / rx, pivot = c) {
        drawCircle(Brush.radialGradient(0f to color, 1f to Color.Transparent, center = c, radius = rx), rx, c)
    }
}

/** A dot with a soft glow around it. */
private fun DrawScope.glowDot(c: Offset, r: Float, color: Color, alpha: Float = 1f) {
    drawCircle(Brush.radialGradient(0f to color.copy(alpha = 0.6f * alpha), 1f to Color.Transparent, center = c, radius = r * 2.6f), r * 2.6f, c)
    drawCircle(color.copy(alpha = alpha), r, c)
}

private fun DrawScope.drawMoonAndStars(t: Float, animate: Boolean) {
    val moon = Path().apply { addOval(Rect(Offset(250f, 44f), 16f)) }
    val bite = Path().apply { addOval(Rect(Offset(258f, 38f), 14f)) }
    drawCircle(Brush.radialGradient(0f to MoonGlow.copy(alpha = 0.35f), 1f to Color.Transparent, center = Offset(250f, 44f), radius = 44f), 44f, Offset(250f, 44f))
    drawPath(Path.combine(PathOperation.Difference, moon, bite), Moon.copy(alpha = 0.95f))
    STAR_AT.forEachIndexed { i, (x, y) ->
        val a = if (animate) 1f - 0.8f * wave(t, 3f, 0.5f * i) else 0.8f
        drawCircle(Color.White.copy(alpha = a), if (i % 2 == 0) 1.6f else 1.1f, Offset(x, y))
    }
}

private fun lerp(a: Color, b: Color, f: Float) = Color(
    a.red + (b.red - a.red) * f, a.green + (b.green - a.green) * f, a.blue + (b.blue - a.blue) * f, a.alpha + (b.alpha - a.alpha) * f,
)
