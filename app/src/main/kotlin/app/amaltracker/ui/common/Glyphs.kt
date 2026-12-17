package app.amaltracker.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.amaltracker.ui.theme.AmalColors
import kotlin.math.cos
import kotlin.math.sin

/** Line icons drawn in a 24 x 24 box, like the prototype's, so no icon library is needed. */
enum class Glyph { Sun, People, Tree, Bars, Person, Plus, Back, Chevron, Check, Calendar, Close, Moon, Lock, Pin, Minus, Edit }

@Composable
fun GlyphIcon(glyph: Glyph, modifier: Modifier = Modifier, size: Dp = 22.dp, color: Color = AmalColors.TextPrimary, stroke: Float = 1.8f) {
    Canvas(modifier.size(size)) {
        val k = this.size.width / 24f
        val st = Stroke(width = stroke * k * 1.1f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(x * k, y * k)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(color, p(x1, y1), p(x2, y2), st.width, StrokeCap.Round)
        fun path(block: Path.() -> Unit) = drawPath(Path().apply(block), color, style = st)
        when (glyph) {
            Glyph.Sun -> {
                drawCircle(color, 4.2f * k, p(12f, 12f), style = st)
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0)
                    line(12 + 7f * cos(a).toFloat(), 12 + 7f * sin(a).toFloat(), 12 + 9.5f * cos(a).toFloat(), 12 + 9.5f * sin(a).toFloat())
                }
            }
            Glyph.People -> {
                drawCircle(color, 3.3f * k, p(9f, 8.5f), style = st)
                drawCircle(color, 2.6f * k, p(16.5f, 9.5f), style = st)
                path { moveTo(3f * k, 19.5f * k); cubicTo(3.5f * k, 15f * k, 6f * k, 13.5f * k, 9f * k, 13.5f * k); cubicTo(12f * k, 13.5f * k, 14.5f * k, 15f * k, 15f * k, 19.5f * k) }
                path { moveTo(15.5f * k, 14f * k); cubicTo(18f * k, 14f * k, 20.5f * k, 15.5f * k, 21f * k, 19f * k) }
            }
            Glyph.Tree -> {
                path {
                    moveTo(12f * k, 3f * k)
                    cubicTo(16.5f * k, 3f * k, 19f * k, 6.5f * k, 18f * k, 10f * k)
                    cubicTo(19.5f * k, 13.5f * k, 16f * k, 16f * k, 12f * k, 15f * k)
                    cubicTo(8f * k, 16f * k, 4.5f * k, 13.5f * k, 6f * k, 10f * k)
                    cubicTo(5f * k, 6.5f * k, 7.5f * k, 3f * k, 12f * k, 3f * k)
                    close()
                }
                line(12f, 11f, 12f, 21f)
                line(8f, 21f, 16f, 21f)
            }
            Glyph.Bars -> {
                line(5f, 20f, 5f, 13f); line(10f, 20f, 10f, 6f); line(15f, 20f, 15f, 10f); line(20f, 20f, 20f, 4f)
            }
            Glyph.Person -> {
                drawCircle(color, 4f * k, p(12f, 8f), style = st)
                path { moveTo(4.5f * k, 20.5f * k); cubicTo(5f * k, 16f * k, 8f * k, 14f * k, 12f * k, 14f * k); cubicTo(16f * k, 14f * k, 19f * k, 16f * k, 19.5f * k, 20.5f * k) }
            }
            Glyph.Plus -> { line(12f, 5f, 12f, 19f); line(5f, 12f, 19f, 12f) }
            Glyph.Minus -> line(5f, 12f, 19f, 12f)
            Glyph.Back -> path { moveTo(15f * k, 5f * k); lineTo(8f * k, 12f * k); lineTo(15f * k, 19f * k) }
            Glyph.Chevron -> path { moveTo(9f * k, 5f * k); lineTo(16f * k, 12f * k); lineTo(9f * k, 19f * k) }
            Glyph.Check -> path { moveTo(5f * k, 12.5f * k); lineTo(10f * k, 17.5f * k); lineTo(19f * k, 7f * k) }
            Glyph.Close -> { line(6f, 6f, 18f, 18f); line(18f, 6f, 6f, 18f) }
            Glyph.Calendar -> {
                drawRoundRect(color, p(3.5f, 5f), Size(17f * k, 15.5f * k), androidx.compose.ui.geometry.CornerRadius(3f * k), style = st)
                line(3.5f, 10f, 20.5f, 10f); line(8f, 3f, 8f, 7f); line(16f, 3f, 16f, 7f)
            }
            Glyph.Moon -> path {
                moveTo(19f * k, 14.5f * k)
                cubicTo(15f * k, 16f * k, 9f * k, 13f * k, 9.5f * k, 6.5f * k)
                cubicTo(9.6f * k, 5.5f * k, 9.8f * k, 4.7f * k, 10.2f * k, 4f * k)
                cubicTo(5.5f * k, 5f * k, 3f * k, 9.5f * k, 4.2f * k, 14f * k)
                cubicTo(5.5f * k, 19f * k, 11f * k, 21.5f * k, 15.5f * k, 19f * k)
                cubicTo(17f * k, 18f * k, 18.3f * k, 16.5f * k, 19f * k, 14.5f * k)
                close()
            }
            Glyph.Lock -> {
                drawRoundRect(color, p(5f, 10.5f), Size(14f * k, 10f * k), androidx.compose.ui.geometry.CornerRadius(2.5f * k), style = st)
                path { moveTo(8f * k, 10.5f * k); lineTo(8f * k, 7.5f * k); cubicTo(8f * k, 2.5f * k, 16f * k, 2.5f * k, 16f * k, 7.5f * k); lineTo(16f * k, 10.5f * k) }
            }
            Glyph.Pin -> {
                path {
                    moveTo(12f * k, 21f * k)
                    cubicTo(7f * k, 15.5f * k, 5f * k, 12.5f * k, 5f * k, 9.5f * k)
                    cubicTo(5f * k, 5.5f * k, 8f * k, 3f * k, 12f * k, 3f * k)
                    cubicTo(16f * k, 3f * k, 19f * k, 5.5f * k, 19f * k, 9.5f * k)
                    cubicTo(19f * k, 12.5f * k, 17f * k, 15.5f * k, 12f * k, 21f * k)
                    close()
                }
                drawCircle(color, 2.4f * k, p(12f, 9.5f), style = st)
            }
            Glyph.Edit -> path {
                moveTo(4f * k, 20f * k); lineTo(4.5f * k, 16f * k); lineTo(15.5f * k, 5f * k); lineTo(19f * k, 8.5f * k)
                lineTo(8f * k, 19.5f * k); close()
            }
        }
    }
}
