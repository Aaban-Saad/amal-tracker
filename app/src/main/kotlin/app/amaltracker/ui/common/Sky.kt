package app.amaltracker.ui.common

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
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
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import app.amaltracker.data.repo.Snapshot
import app.amaltracker.ui.theme.AmalColors
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import kotlin.math.PI
import kotlin.math.cos

/**
 * The sky over the top of each tab. It follows the prayer times: night until
 * Fajr, dawn until a little after sunrise, day until Maghrib, dusk until Isha.
 * [ink] and the glass colours are for text and controls drawn on it.
 */
enum class Sky(
    val label: String,
    val stops: List<Pair<Float, Color>>,
    val glow: Color,
    val stars: Float,
    val sun: Boolean,
    val sunrise: Boolean,
    val hills: List<Color>,
    val mosque: Color,
    val window: Color?,
    val ink: Color,
    val ink2: Color,
    val glass: Color,
    val line: Color,
    val textGlow: Color,
    val veil: Color,
    val clouds: Boolean,
) {
    DAWN(
        "Dawn", listOf(0f to Color(0xFFB9C2EC), 0.45f to Color(0xFFE8C6D8), 0.8f to Color(0xFFFFD3B5), 1f to Color(0xFFFFE6C2)),
        Color(0xBFFFB478), 0f, false, true, listOf(Color(0xFFC7A6C6), Color(0xFF9C8BBE), Color(0xFF6F6AA3)), Color(0xFF857AB0), Color(0xFFFFE7B0),
        Color(0xFF1A1C3A), Color(0xFF3E4166), Color(0x6BFFFFFF), Color(0xB3FFFFFF), Color(0xCCFFFFFF), Color(0x9EFFF0E6), false,
    ),
    DAY(
        "Day", listOf(0f to Color(0xFF7DB4EA), 0.6f to Color(0xFFB9D8F5), 1f to Color(0xFFE6F1FB)),
        Color(0xB3FFFFFF), 0f, true, false, listOf(Color(0xFFA6C6E6), Color(0xFF76A3CF), Color(0xFF557FB0)), Color(0xFF86ABD3), null,
        Color(0xFF0F1E3D), Color(0xFF24385A), Color(0x6BFFFFFF), Color(0xBFFFFFFF), Color(0xD9FFFFFF), Color(0x9EEBF5FF), true,
    ),
    DUSK(
        "Dusk", listOf(0f to Color(0xFF120F38), 0.45f to Color(0xFF3A2466), 0.8f to Color(0xFF8A3F74), 1f to Color(0xFFE9896A)),
        Color(0x8CFF8C64), 0.75f, false, false, listOf(Color(0xFF4A2F6E), Color(0xFF2E2056), Color(0xFF1C1640)), Color(0xFF2A1E52), Color(0xFFFFD27A),
        Color(0xFFFFF8FF), Color(0xFFE2D6F2), Color(0x1FFFFFFF), Color(0x38FFFFFF), Color(0x99FFBEDC), Color.Transparent, false,
    ),
    NIGHT(
        "Night", listOf(0f to Color(0xFF050824), 0.55f to Color(0xFF141A4A), 1f to Color(0xFF2B2A6E)),
        Color(0x668C78FF), 1f, false, false, listOf(Color(0xFF262B66), Color(0xFF1A1D4D), Color(0xFF11133A)), Color(0xFF171A48), Color(0xFFFFD27A),
        Color(0xFFF5F3FF), Color(0xFFCFCBEA), Color(0x1AFFFFFF), Color(0x33FFFFFF), Color(0xA6AAA0FF), Color.Transparent, false,
    );

    /** Dawn and day are light skies: dark text and status bar icons. */
    val light get() = this == DAWN || this == DAY

    companion object {
        /** A guess from the clock alone, before there is a location. */
        fun byHour(hour: Int): Sky = when (hour) {
            in 0..4 -> NIGHT; in 5..6 -> DAWN; in 7..16 -> DAY; in 17..18 -> DUSK; else -> NIGHT
        }

        fun at(s: Snapshot, now: LocalDateTime = s.now()): Sky {
            val t = runCatching { s.prayers?.times(now.toLocalDate()) }.getOrNull()
            if (t == null) return byHour(now.hour)
            return when {
                now < t.fajr -> NIGHT
                now < t.sunrise.plusMinutes(20) -> DAWN
                now < t.maghrib -> DAY
                now < t.isha -> DUSK
                else -> NIGHT
            }
        }
    }
}

/** The sky now, checked again every minute so it turns at the prayer times. */
@Composable
fun rememberSky(s: Snapshot): Sky {
    var sky by remember(s) { mutableStateOf(Sky.at(s)) }
    LaunchedEffect(s) {
        while (true) {
            delay(60_000)
            sky = Sky.at(s)
        }
    }
    return sky
}

/**
 * The scene: sky, stars, crescent or sun, three hills and a mosque, fading
 * into the page at the bottom. Drawn in the template's 390-wide space, so
 * positions are in its pixels: [moon] and [mosque] centres, and [mosqueY]
 * measured up from the bottom edge.
 */
@Composable
fun SkyScene(
    sky: Sky,
    modifier: Modifier = Modifier,
    moon: Offset = Offset(340f, 112f),
    moonR: Float = 22f,
    mosqueX: Float = 64f,
    mosqueY: Float = 100f,
    mosqueScale: Float = 1f,
) {
    val pattern = AmalColors.pattern
    Box(modifier) {
        Box(
            // Offscreen so the bottom edge can be erased to the page behind, with no seam.
            Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithCache {
                val k = size.width / 390f
                val h = size.height / k
                val hills = hillPaths(h)
                val tiles = if (pattern > 0f) tilePath(h) else null
                onDrawBehind {
                    scale(k, k, pivot = Offset.Zero) {
                        drawScene(sky, h, moon, moonR, mosqueX, h - mosqueY, mosqueScale, hills, tiles, pattern)
                    }
                }
            },
        )
        if (sky.stars > 0f) Twinkle(sky, Modifier.fillMaxSize())
    }
}

/** Every fifth star twinkles, on its own layer so the rest of the sky is not redrawn. */
@Composable
private fun Twinkle(sky: Sky, modifier: Modifier) {
    val t by rememberInfiniteTransition(label = "stars").animateFloat(
        0f, 34f, infiniteRepeatable(tween(34_000, easing = LinearEasing), RepeatMode.Restart), label = "t",
    )
    Canvas(modifier.graphicsLayer()) {
        val k = size.width / 390f
        val h = size.height / k
        scale(k, k, pivot = Offset.Zero) {
            for (i in 0 until 46 step 5) {
                val (c, r, a) = star(i, h, sky.stars)
                // 3.4 s cycle, dimming to a quarter at its middle, each star offset by 0.37 s
                val w = ((1 - cos(2 * PI * ((t + 0.37f * i) / 3.4f))) / 2).toFloat()
                drawCircle(Color.White.copy(alpha = a * (1f - 0.75f * w)), r, c)
            }
        }
    }
}

private fun star(i: Int, h: Float, strength: Float): Triple<Offset, Float, Float> = Triple(
    Offset(((i * 83 + 17) % 390).toFloat(), (i * 47 + 11) % (h * 0.62f)),
    (i % 4) * 0.35f + 0.5f,
    ((0.35f + (i % 5) / 8f) * strength).coerceAtMost(1f),
)

private class Hills(val back: Path, val mid: Path, val front: Path)

/** The three hill lines of the template, with its smooth-curve joins written out. */
private fun hillPaths(h: Float) = Hills(
    Path().apply {
        moveTo(0f, h - 118); cubicTo(60f, h - 150, 120f, h - 142, 180f, h - 124)
        cubicTo(240f, h - 106, 300f, h - 156, 390f, h - 130); lineTo(390f, h); lineTo(0f, h); close()
    },
    Path().apply {
        moveTo(0f, h - 92); cubicTo(70f, h - 122, 150f, h - 104, 220f, h - 90)
        cubicTo(290f, h - 76, 330f, h - 114, 390f, h - 98); lineTo(390f, h); lineTo(0f, h); close()
    },
    Path().apply {
        moveTo(0f, h - 58); cubicTo(90f, h - 82, 200f, h - 64, 270f, h - 56)
        cubicTo(340f, h - 48, 360f, h - 74, 390f, h - 66); lineTo(390f, h); lineTo(0f, h); close()
    },
)

/** The Iznik tile: an eight-point star over a turned square, every 44 px. */
private fun tilePath(h: Float) = Path().apply {
    var y = 0f
    while (y < h) {
        var x = 0f
        while (x < 390f) {
            moveTo(x + 22f, y + 6f); lineTo(x + 26.6f, y + 17.4f); lineTo(x + 38f, y + 22f); lineTo(x + 26.6f, y + 26.6f)
            lineTo(x + 22f, y + 38f); lineTo(x + 17.4f, y + 26.6f); lineTo(x + 6f, y + 22f); lineTo(x + 17.4f, y + 17.4f); close()
            moveTo(x + 22f, y + 9.27f); lineTo(x + 34.73f, y + 22f); lineTo(x + 22f, y + 34.73f); lineTo(x + 9.27f, y + 22f); close()
            x += 44f
        }
        y += 44f
    }
}

private fun DrawScope.drawScene(
    sky: Sky, h: Float, moon: Offset, moonR: Float, mx: Float, my: Float, ms: Float,
    hills: Hills, tiles: Path?, pattern: Float,
) {
    drawRect(Brush.verticalGradient(*sky.stops.toTypedArray(), startY = 0f, endY = h), size = Size(390f, h))
    tiles?.let { drawPath(it, Color.White.copy(alpha = 0.22f * pattern), style = Stroke(1f)) }
    softOval(Offset(195f, h - 110), 280f, 110f, sky.glow)

    if (sky.stars > 0f) {
        for (i in 0 until 46) {
            if (i % 5 == 0) continue
            val (c, r, a) = star(i, h, sky.stars)
            drawCircle(Color.White.copy(alpha = a), r, c)
        }
        drawLine(Color.White.copy(alpha = 0.35f), Offset(60f, h * 0.18f), Offset(98f, h * 0.18f + 14f), 1.2f, StrokeCap.Round)
        // Crescent: the moon less a slightly larger circle set to its right.
        drawCircle(Brush.radialGradient(0f to Color(0x8CFFE9A8), 1f to Color(0x00FFE9A8), center = moon, radius = moonR * 3), moonR * 3, moon)
        val disc = Path().apply { addOval(Rect(moon, moonR)) }
        val bite = Path().apply { addOval(Rect(Offset(moon.x + 0.738f * moonR, moon.y), 1.02f * moonR)) }
        drawPath(
            Path.combine(PathOperation.Difference, disc, bite),
            Brush.radialGradient(
                0f to Color(0xFFFFFBEA), 0.6f to Color(0xFFFFE7A6), 1f to Color(0xFFF5C96A),
                center = Offset(moon.x - 0.2f * moonR, moon.y - 0.3f * moonR), radius = moonR,
            ),
        )
    }
    if (sky.sun) {
        softOval(moon, 76f, 76f, Color(0x73FFF6D6))
        drawCircle(Color(0xFFFFF3C4), 22f, moon)
    }
    if (sky.sunrise) {
        val c = Offset(230f, h - 120)
        softOval(c, 100f, 100f, Color(0x99FFD9A0))
        drawCircle(Color(0xFFFFE4B0), 28f, Offset(230f, h - 118))
    }
    if (sky.clouds) {
        softOval(Offset(80f, h * 0.3f), 52f, 16f, Color(0xBFFFFFFF))
        softOval(Offset(260f, h * 0.2f), 44f, 13f, Color(0xBFFFFFFF))
    }

    drawPath(hills.back, sky.hills[0])
    translate(mx, my) { scale(ms, ms, pivot = Offset.Zero) { drawMosque(sky) } }
    drawPath(hills.mid, sky.hills[1])
    drawPath(hills.front, sky.hills[2])
    val f = minOf(90f, h * 0.3f)
    drawRect(
        Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black, startY = h - f, endY = h),
        Offset(0f, h - f), Size(390f, f), blendMode = BlendMode.DstOut,
    )
}

/** Dome, two minarets and, after dark, lit windows. Origin at the base of the dome. */
private fun DrawScope.drawMosque(sky: Sky) {
    val c = sky.mosque
    sky.window?.let { softOval(Offset(0f, -6f), 30f, 30f, it.copy(alpha = 0.3f)) }
    drawRect(c, Offset(-26f, -22f), Size(52f, 24f))
    drawPath(Path().apply { moveTo(-17f, -22f); cubicTo(-17f, -44f, 17f, -44f, 17f, -22f); close() }, c)
    drawLine(c, Offset(0f, -42f), Offset(0f, -50f), 2f)
    drawCircle(c, 3f, Offset(0f, -53f))
    for (x in listOf(31f, -37f)) {
        drawRect(c, Offset(x, -58f), Size(6f, 60f))
        drawPath(Path().apply { moveTo(x - 1f, -58f); lineTo(x + 3f, -68f); lineTo(x + 7f, -58f); close() }, c)
    }
    val w = sky.window ?: return
    drawPath(Path().apply { moveTo(-4f, 2f); lineTo(-4f, -8f); cubicTo(-4f, -13.3f, 4f, -13.3f, 4f, -8f); lineTo(4f, 2f); close() }, w)
    drawRoundRect(w, Offset(-17f, -14f), Size(4f, 7f), androidx.compose.ui.geometry.CornerRadius(2f))
    drawRoundRect(w, Offset(13f, -14f), Size(4f, 7f), androidx.compose.ui.geometry.CornerRadius(2f))
    drawRoundRect(w, Offset(32.5f, -48f), Size(3f, 5f), androidx.compose.ui.geometry.CornerRadius(1.5f))
    drawRoundRect(w, Offset(-35.5f, -48f), Size(3f, 5f), androidx.compose.ui.geometry.CornerRadius(1.5f))
}

/** A soft-edged ellipse: a radial fade squashed to [rx] by [ry]. */
private fun DrawScope.softOval(c: Offset, rx: Float, ry: Float, color: Color) {
    scale(1f, ry / rx, pivot = c) {
        drawCircle(Brush.radialGradient(0f to color, 1f to color.copy(alpha = 0f), center = c, radius = rx), rx, c)
    }
}
