package app.amaltracker.ui.qibla

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.amaltracker.data.repo.Snapshot
import app.amaltracker.domain.PrayerCalculator
import app.amaltracker.domain.Qibla
import app.amaltracker.i18n.tr
import app.amaltracker.ui.MainViewModel
import app.amaltracker.ui.common.Glyph
import app.amaltracker.ui.common.InfoCard
import app.amaltracker.ui.common.ScreenHeader
import app.amaltracker.ui.common.StatTile
import app.amaltracker.ui.profile.LocationPicker
import app.amaltracker.ui.theme.AmalColors
import app.amaltracker.ui.theme.AmalSpacing
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Live compass reading: true-north heading in degrees, or null before the first reading. */
private data class Reading(val heading: Float?, val needsCalibration: Boolean, val hasSensor: Boolean)

/**
 * The Qibla compass: the dial turns with the phone and the Kaaba sits on it at
 * the Qibla bearing, so turning until the Kaaba reaches the top mark faces the
 * Qibla. Bearing comes from the profile's location, worked out offline.
 */
@Composable
fun QiblaScreen(s: Snapshot, vm: MainViewModel, onBack: () -> Unit) {
    val p = s.profile
    val lat = p.latitude
    val lon = p.longitude
    Column {
        ScreenHeader(tr("Qibla"), onBack = onBack)
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(horizontal = AmalSpacing.screen).padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (lat == null || lon == null) {
                InfoCard(Glyph.Pin, tr("Where are you?"), tr("The Qibla direction is worked out from your location, on the phone and offline."))
                Spacer(Modifier.height(12.dp))
                LocationPicker { place ->
                    val (m, a) = PrayerCalculator.suggest(place.latitude, place.longitude)
                    vm.act(tr("Location set")) {
                        updateProfile { it.copy(latitude = place.latitude, longitude = place.longitude, locationName = place.name, prayerMethod = m.name, asrMethod = a.name) }
                    }
                }
            } else {
                Compass(lat, lon, p.locationName)
            }
        }
    }
}

@Composable
private fun Compass(lat: Double, lon: Double, place: String?) {
    val bearing = remember(lat, lon) { Qibla.bearing(lat, lon) }
    val km = remember(lat, lon) { Qibla.distanceKm(lat, lon) }
    val reading = rememberHeading(lat, lon)
    val heading = reading.heading?.toDouble()
    val aligned = heading != null && Qibla.aligned(heading, bearing)

    val haptics = LocalHapticFeedback.current
    LaunchedEffect(aligned) { if (aligned) haptics.performHapticFeedback(HapticFeedbackType.LongPress) }

    // Turn the dial the short way round: keep an unwrapped angle so 359° to 1° is a 2° step.
    val last = remember { DoubleArray(1) }
    last[0] += Qibla.turn(last[0], -(heading ?: 0.0))
    val dial by animateFloatAsState(last[0].toFloat(), spring(stiffness = Spring.StiffnessMediumLow), label = "dial")
    val glow by animateFloatAsState(if (aligned) 1f else 0f, tween(300), label = "glow")

    val turn = heading?.let { Qibla.turn(it, bearing) }
    val headline = when {
        !reading.hasSensor -> tr("Qibla is {0}° from north", bearing.roundToInt())
        heading == null -> tr("Finding north…")
        aligned -> tr("You're facing the Qibla")
        turn!! > 0 -> tr("Turn right {0}°", abs(turn).roundToInt())
        else -> tr("Turn left {0}°", abs(turn).roundToInt())
    }
    Spacer(Modifier.height(8.dp))
    Text(
        headline, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center,
        color = if (aligned) AmalColors.accent else AmalColors.ink,
    )
    Text(
        if (aligned) tr("Hold this direction.") else if (reading.hasSensor) tr("Turn until the Kaaba reaches the mark at the top.") else tr("This phone has no compass sensor. Face {0}° clockwise from north ({1}).", bearing.roundToInt(), Qibla.point(bearing)),
        style = MaterialTheme.typography.bodyMedium, color = AmalColors.ink2, textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 4.dp),
    )
    Spacer(Modifier.height(20.dp))
    Dial(
        dialDeg = dial, bearing = bearing.toFloat(), glow = glow,
        modifier = Modifier.widthIn(max = 340.dp).fillMaxWidth().aspectRatio(1f)
            .semantics { contentDescription = headline },
    )
    Spacer(Modifier.height(20.dp))
    if (reading.needsCalibration) {
        InfoCard(Glyph.Info, tr("Compass needs calibrating"), tr("Move the phone in a figure 8 a few times, away from metal and magnets."))
        Spacer(Modifier.height(10.dp))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatTile(Glyph.Compass, "${bearing.roundToInt()}° ${Qibla.point(bearing)}", tr("Qibla from north"), Modifier.weight(1f))
        StatTile(Glyph.Pin, String.format(Locale.US, "%,d km", km.roundToInt()), tr("to Makkah"), Modifier.weight(1f))
    }
    Spacer(Modifier.height(10.dp))
    InfoCard(
        Glyph.Info, tr("For a true reading"),
        tr("Hold the phone flat, away from metal, magnets and speakers.") + (place?.let { " " + tr("Worked out for {0}.", it) } ?: ""),
    )
}

/** The compass rose with the Kaaba on its rim; a fixed mark at the top shows where the phone points. */
@Composable
private fun Dial(dialDeg: Float, bearing: Float, glow: Float, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    val ink = AmalColors.ink
    val ink2 = AmalColors.ink2
    val ink3 = AmalColors.ink3
    val accent = AmalColors.accent
    val accent2 = AmalColors.accent2
    val warm = AmalColors.warm
    val glass = AmalColors.glass
    val line = AmalColors.glassLine
    val glowColor = AmalColors.glow
    Canvas(modifier) {
        val c = center
        val r = size.minDimension / 2f
        val rim = r * 0.86f

        // The face: a glass disc, glowing when facing the Qibla.
        drawCircle(Brush.radialGradient(listOf(glowColor.copy(alpha = 0.10f + 0.45f * glow), Color.Transparent), c, r), r, c)
        drawCircle(glass, rim, c)
        drawCircle(lerpColor(line, accent, glow), rim, c, style = Stroke(width = (1.5f + 2.5f * glow).dp.toPx()))

        rotate(dialDeg, c) {
            // Ticks every 5°, longer every 30°.
            for (d in 0 until 360 step 5) {
                val major = d % 30 == 0
                val len = (if (major) 12f else 6f).dp.toPx()
                val a = Math.toRadians(d.toDouble() - 90).toFloat()
                val o = rim - 6.dp.toPx()
                drawLine(
                    if (major) ink2 else ink3,
                    Offset(c.x + cos(a) * o, c.y + sin(a) * o),
                    Offset(c.x + cos(a) * (o - len), c.y + sin(a) * (o - len)),
                    strokeWidth = (if (major) 2f else 1f).dp.toPx(), cap = StrokeCap.Round,
                )
            }
            // N E S W, north in the accent colour.
            listOf("N" to 0f, "E" to 90f, "S" to 180f, "W" to 270f).forEach { (t, d) ->
                val a = Math.toRadians(d.toDouble() - 90).toFloat()
                val o = rim - 32.dp.toPx()
                val layout = measurer.measure(t, TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = if (t == "N") accent else ink))
                val at = Offset(c.x + cos(a) * o, c.y + sin(a) * o)
                rotate(d, at) {
                    drawText(layout, topLeft = Offset(at.x - layout.size.width / 2f, at.y - layout.size.height / 2f))
                }
            }
            // The needle from the centre to the Kaaba.
            val qa = Math.toRadians(bearing.toDouble() - 90).toFloat()
            val tip = rim - 82.dp.toPx()
            drawLine(
                Brush.linearGradient(listOf(accent2.copy(alpha = 0.2f), accent), c, Offset(c.x + cos(qa) * tip, c.y + sin(qa) * tip)),
                c, Offset(c.x + cos(qa) * tip, c.y + sin(qa) * tip), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round,
            )
            drawCircle(accent, 6.dp.toPx(), c)
            // The Kaaba on the rim, kept upright.
            val kr = rim - 64.dp.toPx()
            val k = Offset(c.x + cos(qa) * kr, c.y + sin(qa) * kr)
            rotate(-dialDeg, k) { kaaba(k, (26f + 6f * glow).dp.toPx(), warm, glowColor, glow) }
        }

        // The fixed mark: where the top of the phone points.
        val mark = Path().apply {
            val w = 9.dp.toPx()
            val top = c.y - r + 2.dp.toPx()
            moveTo(c.x, top + 14.dp.toPx()); lineTo(c.x - w, top); lineTo(c.x + w, top); close()
        }
        drawPath(mark, lerpColor(ink, accent, glow))
    }
}

/** A small Kaaba: a dark cube with its gold band, and a halo when facing it. */
private fun DrawScope.kaaba(at: Offset, side: Float, gold: Color, halo: Color, glow: Float) {
    if (glow > 0f) drawCircle(halo.copy(alpha = 0.55f * glow), side * 0.95f, at)
    val tl = Offset(at.x - side / 2, at.y - side / 2)
    drawRoundRect(Color(0xFF17171A), tl, Size(side, side), androidx.compose.ui.geometry.CornerRadius(side * 0.12f))
    drawRect(gold, Offset(tl.x, tl.y + side * 0.24f), Size(side, side * 0.12f))
    drawRect(gold.copy(alpha = 0.8f), Offset(at.x + side * 0.08f, tl.y + side * 0.55f), Size(side * 0.16f, side * 0.45f))
    drawRoundRect(
        Color.White.copy(alpha = 0.25f), tl, Size(side, side), androidx.compose.ui.geometry.CornerRadius(side * 0.12f),
        style = Stroke(width = 1.dp.toPx()),
    )
}

private fun lerpColor(a: Color, b: Color, t: Float) = androidx.compose.ui.graphics.lerp(a, b, t.coerceIn(0f, 1f))

/**
 * The phone's heading from true north, smoothed. Uses the fused rotation vector
 * when the phone has one, else accelerometer + magnetometer. Magnetic north is
 * turned into true north with the declination at [lat], [lon].
 */
@Composable
private fun rememberHeading(lat: Double, lon: Double): Reading {
    val context = LocalContext.current
    var reading by remember { mutableStateOf(Reading(null, needsCalibration = false, hasSensor = true)) }
    DisposableEffect(lat, lon) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotation = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sm?.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)
        val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magnet = sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        if (sm == null || (rotation == null && (accel == null || magnet == null))) {
            reading = Reading(null, needsCalibration = false, hasSensor = false)
            return@DisposableEffect onDispose { }
        }
        val declination = GeomagneticField(lat.toFloat(), lon.toFloat(), 0f, System.currentTimeMillis()).declination
        val r = FloatArray(9)
        val out = FloatArray(9)
        val angles = FloatArray(3)
        val gravity = FloatArray(3)
        val field = FloatArray(3)
        var haveGravity = false
        var haveField = false
        var sx = 0.0
        var sy = 0.0
        var started = false
        var lowAccuracy = false

        fun publish(rotationMatrix: FloatArray) {
            val (ax, ay) = when (displayRotation(context)) {
                Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
            }
            SensorManager.remapCoordinateSystem(rotationMatrix, ax, ay, out)
            SensorManager.getOrientation(out, angles)
            val deg = Math.toDegrees(angles[0].toDouble()) + declination
            val rad = Math.toRadians(deg)
            // Low-pass on the unit vector, so 359° and 1° average to 0°, not 180°.
            val k = if (started) 0.3 else 1.0
            sx += k * (cos(rad) - sx)
            sy += k * (sin(rad) - sy)
            started = true
            val smoothed = Qibla.normalize(Math.toDegrees(atan2(sy, sx))).toFloat()
            reading = Reading(smoothed, lowAccuracy, hasSensor = true)
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                when (e.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR, Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(r, e.values)
                        publish(r)
                    }
                    Sensor.TYPE_ACCELEROMETER -> { e.values.copyInto(gravity, 0, 0, 3); haveGravity = true }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        e.values.copyInto(field, 0, 0, 3); haveField = true
                        if (rotation == null && haveGravity && SensorManager.getRotationMatrix(r, null, gravity, field)) publish(r)
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
                if (sensor.type != Sensor.TYPE_MAGNETIC_FIELD) return
                lowAccuracy = accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE || accuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW
                reading = reading.copy(needsCalibration = lowAccuracy)
            }
        }
        if (rotation != null) sm.registerListener(listener, rotation, SensorManager.SENSOR_DELAY_GAME)
        else sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
        // The magnetometer also tells us when the compass needs calibrating.
        if (magnet != null) sm.registerListener(listener, magnet, if (rotation != null) SensorManager.SENSOR_DELAY_UI else SensorManager.SENSOR_DELAY_GAME)
        onDispose { sm.unregisterListener(listener) }
    }
    return reading
}

@Suppress("DEPRECATION")
private fun displayRotation(context: Context): Int =
    runCatching { ContextCompat.getDisplayOrDefault(context).rotation }.getOrDefault(Surface.ROTATION_0)
