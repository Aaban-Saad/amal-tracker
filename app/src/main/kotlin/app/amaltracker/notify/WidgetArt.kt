package app.amaltracker.notify

import app.amaltracker.i18n.tr
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Typeface
import android.os.Build
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import app.amaltracker.R
import app.amaltracker.domain.GrowthStage
import app.amaltracker.domain.NafsMood
import app.amaltracker.ui.common.Glyph
import app.amaltracker.ui.common.Sky
import app.amaltracker.ui.common.drawSkyScene
import app.amaltracker.ui.nafs.drawQalbStill
import app.amaltracker.ui.theme.AmalPalette
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The home-screen widget drawn as one picture, like the top of the Today tab:
 * the prayer-time sky with its hills and mosque, the Qalb tree on its island,
 * the score in the app's font on the sky, and a frosted bar in the user's
 * theme with what is left. RemoteViews cannot show Compose or custom fonts,
 * so the app's own drawing code paints a bitmap instead.
 */
object WidgetArt {
    class Content(
        val sky: Sky,
        val palette: AmalPalette,
        val title: String,
        val score: Double?,
        val message: String?,
        val streak: Int,
        val done: Int,
        val due: Int,
        val mood: NafsMood,
        val stage: GrowthStage,
        val resting: Boolean,
        val footer: String,
    )

    /** Draws [c] at [wDp] x [hDp]. [quality] below 1 lowers the resolution, for a retry when the picture is too big to send. */
    fun render(context: Context, c: Content, wDp: Float, hDp: Float, quality: Float = 1f): Bitmap {
        val maxPx = 900_000f * quality * quality
        var d = min(context.resources.displayMetrics.density, 2.5f) * quality
        if (wDp * hDp * d * d > maxPx) d = sqrt(maxPx / (wDp * hDp))
        val w = (wDp * d).roundToInt().coerceAtLeast(1)
        val h = (hDp * d).roundToInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val fonts = Fonts(context)
        val corner = if (Build.VERSION.SDK_INT >= 31) {
            context.resources.getDimension(android.R.dimen.system_app_widget_background_radius) / context.resources.displayMetrics.density
        } else 24f
        CanvasDrawScope().draw(Density(d), LayoutDirection.Ltr, Canvas(bmp.asImageBitmap()), Size(w.toFloat(), h.toFloat())) {
            paintWidget(c, d, wDp, hDp, corner, fonts)
        }
        return bmp
    }

    private class Fonts(context: Context) {
        private fun load(context: Context, id: Int) = runCatching { context.resources.getFont(id) }.getOrDefault(Typeface.DEFAULT)
        val regular = load(context, R.font.outfit_regular)
        val medium = load(context, R.font.outfit_medium)
        val semibold = load(context, R.font.outfit_semibold)
    }

    private fun DrawScope.paintWidget(c: Content, d: Float, W: Float, H: Float, cornerDp: Float, f: Fonts) {
        val p = c.palette
        val sky = c.sky
        val card = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(cornerDp * d))) }
        clipPath(card) {
            // The page under the sky, in the theme, with its glow low on the right.
            drawRect(Brush.verticalGradient(listOf(p.bg2, p.bg)))
            drawCircle(
                Brush.radialGradient(listOf(p.bgGlow, Color.Transparent), center = Offset(size.width * 0.8f, size.height), radius = size.width * 0.7f),
                radius = size.width * 0.7f, center = Offset(size.width * 0.8f, size.height),
            )

            // Sky, on its own layer: its bottom edge fades into the page.
            val k = size.width / 390f
            val hs = size.height / k
            drawIntoCanvas { it.saveLayer(Rect(Offset.Zero, size), Paint()) }
            scale(k, k, pivot = Offset.Zero) {
                drawSkyScene(sky, hs, moon = Offset(214f, hs * 0.2f + 6f), moonR = 12f, mosqueX = 206f, mosqueY = 112f, mosqueScale = if (H < 140f) 0f else 0.6f)
            }
            drawIntoCanvas { it.restore() }

            // The theme washes over the lower sky and glows in the corner, so each theme reads at a glance.
            drawRect(Brush.verticalGradient(0.55f to Color.Transparent, 1f to p.bg.copy(alpha = 0.7f)))
            drawCircle(
                Brush.radialGradient(listOf(p.glow.copy(alpha = p.glow.alpha * 0.8f), Color.Transparent), center = Offset(size.width, 0f), radius = size.width * 0.45f),
                radius = size.width * 0.45f, center = Offset(size.width, 0f),
            )

            if (H < 100f) {
                paintRow(c, d, W, H, f)
                return@clipPath
            }

            val compact = H < 140f
            val pad = if (compact) 12f else 14f
            val barH = if (compact) 28f else 34f
            val barTop = H - pad - barH

            // The tree on its island, on the right, standing on the bar.
            val treeH = min(barTop, (W * 0.5f) * 320f / 300f)
            val treeW = treeH * 300f / 320f
            val treeX = W - treeW + 6f
            val treeY = barTop + 1f - treeH
            translate(treeX * d, treeY * d) {
                scale(treeW * d / 300f, treeW * d / 300f, pivot = Offset.Zero) {
                    drawQalbStill(c.mood, c.stage, c.resting, c.stage.hasLantern)
                }
            }

            // Score block on the sky, in the sky's ink, as on the Today tab.
            val x = pad + 2f
            val colW = W - treeW - x
            if (sky.veil.alpha > 0f) drawCircle(
                Brush.radialGradient(listOf(sky.veil, Color.Transparent), center = Offset((x + colW * 0.4f) * d, barTop * 0.5f * d), radius = colW * 0.9f * d),
                radius = colW * 0.9f * d, center = Offset((x + colW * 0.4f) * d, barTop * 0.5f * d),
            )
            var y = pad
            val titleSize = if (compact) 12f else 13f
            y += titleSize
            text(c.title, x, y, titleSize, sky.ink2, f.medium, d, maxW = colW)
            val scoreSize = when { H < 120f -> 32f; compact -> 36f; else -> 42f }
            y += scoreSize * 1.02f
            val number = c.score?.let { "${(it * 100).roundToInt()}" } ?: "–"
            val numW = text(number, x - 1f, y, scoreSize, sky.ink, f.semibold, d, glow = sky.textGlow)
            if (c.score != null) text("%", x + numW + 2f, y - scoreSize * 0.38f, scoreSize * 0.5f, sky.ink, f.medium, d)

            val pillH = 22f
            val showPills = !compact && y + 8f + pillH <= barTop - 4f
            val showMessage = c.message != null && y + 20f + (if (showPills) pillH + 8f else 0f) <= barTop - 4f
            if (showMessage) {
                y += 19f
                text(c.message!!, x, y, 13f, sky.ink, f.medium, d, maxW = colW)
            }
            if (showPills) {
                y += 8f
                var px = x
                px += pill(Glyph.Flame, if (c.streak == 1) tr("1 day") else tr("{0} days", c.streak), px, y, pillH, sky, f, d, p.warm) + 6f
                if (px < x + colW - 40f) pill(Glyph.Leaf, if (app.amaltracker.i18n.I18n.lang == app.amaltracker.i18n.Lang.BN) "${c.done}/${c.due}" else tr("{0} of {1}", c.done, c.due), px, y, pillH, sky, f, d, p.accent)
            }

            // Frosted bar in the theme: what is left, and a little progress capsule.
            val bar = RoundRect(pad * d, barTop * d, (W - pad) * d, (barTop + barH) * d, CornerRadius(barH * 0.5f * d))
            val barPath = Path().apply { addRoundRect(bar) }
            drawPath(barPath, p.glass)
            drawPath(barPath, p.glassLine, style = Stroke(width = d))
            val capW = min(76f, W * 0.24f)
            val capX = W - pad - 12f - capW
            val capY = barTop + barH / 2f - 3f
            drawRoundRect(p.ink3.copy(alpha = if (p.isDark) 0.4f else 0.55f), Offset(capX * d, capY * d), Size(capW * d, 6f * d), CornerRadius(3f * d))
            val frac = (c.score ?: 0.0).toFloat().coerceIn(0f, 1f)
            if (frac > 0f) drawRoundRect(
                Brush.horizontalGradient(listOf(p.accent, p.accent2), startX = capX * d, endX = (capX + capW) * d),
                Offset(capX * d, capY * d), Size(maxOf(6f, capW * frac) * d, 6f * d), CornerRadius(3f * d),
            )
            val footSize = if (compact) 11.5f else 12.5f
            text(c.footer, pad + 13f, barTop + barH / 2f + footSize * 0.36f, footSize, p.ink, f.regular, d, maxW = capX - pad - 22f)
        }
    }

    /** One row high: tree, score, and a line of what is left with the progress capsule, all on the sky. */
    private fun DrawScope.paintRow(c: Content, d: Float, W: Float, H: Float, f: Fonts) {
        val p = c.palette
        val sky = c.sky
        val pad = 10f
        val treeH = H + 4f
        val treeW = treeH * 300f / 320f
        translate((W - treeW + 2f) * d, (H - treeH + 4f) * d) {
            scale(treeW * d / 300f, treeW * d / 300f, pivot = Offset.Zero) {
                drawQalbStill(c.mood, c.stage, c.resting, c.stage.hasLantern)
            }
        }
        val scoreSize = min(30f, H * 0.55f)
        val base = H / 2f + scoreSize * 0.36f
        val number = c.score?.let { "${(it * 100).roundToInt()}" } ?: "–"
        var x = pad + 4f
        x += text(number, x, base, scoreSize, sky.ink, f.semibold, d, glow = sky.textGlow)
        if (c.score != null) x += text("%", x + 1f, base - scoreSize * 0.38f, scoreSize * 0.5f, sky.ink, f.medium, d) + 1f
        x += 10f
        val colW = W - treeW - x
        if (colW < 40f) return
        text(c.title, x, H / 2f - 6f, 11.5f, sky.ink2, f.medium, d, maxW = colW)
        text(c.footer, x, H / 2f + 9f, 12f, sky.ink, f.medium, d, maxW = colW)
        val capY = H / 2f + 15f
        if (capY + 4f > H - 4f) return
        val capW = min(colW, 90f)
        drawRoundRect(sky.line, Offset(x * d, capY * d), Size(capW * d, 4f * d), CornerRadius(2f * d))
        val frac = (c.score ?: 0.0).toFloat().coerceIn(0f, 1f)
        if (frac > 0f) drawRoundRect(
            Brush.horizontalGradient(listOf(p.accent, p.accent2), startX = x * d, endX = (x + capW) * d),
            Offset(x * d, capY * d), Size(maxOf(4f, capW * frac) * d, 4f * d), CornerRadius(2f * d),
        )
    }

    /** Draws one line of text with its baseline at [y] and returns its width in dp. */
    private fun DrawScope.text(
        s: String, x: Float, y: Float, sizeDp: Float, color: Color, face: Typeface, d: Float,
        maxW: Float? = null, glow: Color? = null,
    ): Float {
        val paint = TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            typeface = face
            textSize = sizeDp * d
            this.color = color.toArgb()
            if (glow != null && glow.alpha > 0f) setShadowLayer(14f * d, 0f, 0f, glow.toArgb())
        }
        val local = app.amaltracker.i18n.digits(s)
        val shown = if (maxW != null) TextUtils.ellipsize(local, paint, maxOf(0f, maxW) * d, TextUtils.TruncateAt.END).toString() else local
        drawIntoCanvas { it.nativeCanvas.drawText(shown, x * d, y * d, paint) }
        return paint.measureText(shown) / d
    }

    /** A glass pill on the sky with a line icon, as on the Today tab. Returns its width in dp. */
    private fun DrawScope.pill(glyph: Glyph, text: String, x: Float, top: Float, h: Float, sky: Sky, f: Fonts, d: Float, tint: Color): Float {
        val label = app.amaltracker.i18n.digits(text)
        val paint = TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { typeface = f.medium; textSize = 12f * d }
        val icon = 13f
        val w = 7f + icon + 4f + paint.measureText(label) / d + 9f
        val shape = Path().apply { addRoundRect(RoundRect(x * d, top * d, (x + w) * d, (top + h) * d, CornerRadius(h * 0.5f * d))) }
        drawPath(shape, sky.glass)
        drawPath(shape, sky.line, style = Stroke(width = d))
        val iy = top + (h - icon) / 2f
        translate((x + 7f) * d, iy * d) {
            scale(icon * d / 24f, icon * d / 24f, pivot = Offset.Zero) {
                drawPath(glyph.path, if (sky.light) sky.ink else tint, style = Stroke(width = 2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        text(label, x + 7f + icon + 4f, top + h / 2f + 4.2f, 12f, sky.ink, f.medium, d)
        return w
    }
}
