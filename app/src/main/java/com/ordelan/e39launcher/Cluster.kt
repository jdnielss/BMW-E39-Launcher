package com.ordelan.e39launcher

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

val MLightBlue = Color(0xFF81C4FF)
val MBlue = Color(0xFF0066B1)
val MRed = Color(0xFFE7222E)

/** 1 normally; pulses between 1 and 0.25 while [on]. */
@Composable
fun blinkAlpha(on: Boolean): Float {
    if (!on) return 1f // no transition at all: an idle infinite animation still wakes the renderer every frame
    val t = rememberInfiniteTransition(label = "blink")
    val a by t.animateFloat(1f, 0.25f, infiniteRepeatable(tween(350), RepeatMode.Reverse), label = "a")
    return a
}

fun gaugeFraction(value: Float?, max: Float): Float = ((value ?: 0f) / max).coerceIn(0f, 1f)

/**
 * Slanted M tricolor stripes plus a white M, drawn from the reference artwork (coordinates in its 978x380 space).
 * [stripes] and [letter] are 0..1 reveal progress, used by the boot animation.
 */
@Composable
fun MLogo(modifier: Modifier = Modifier.height(20.dp).width(57.dp), stripes: List<Float> = listOf(1f, 1f, 1f), letter: Float = 1f) =
    Canvas(modifier) {
        val k = size.height / 300f
        fun poly(color: Color, alpha: Float, slide: Float, vararg pts: Pair<Int, Int>) {
            val path = Path()
            pts.forEachIndexed { i, (x, y) ->
                val px = (x - 28) * k - slide
                val py = (y - 30) * k
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            drawPath(path, color, alpha = alpha)
        }
        fun slide(p: Float) = (1f - p) * 60f * k
        poly(Color(0xFF2A65AD), stripes[0], slide(stripes[0]), 202 to 30, 328 to 30, 153 to 330, 28 to 330)
        poly(Color(0xFF163B74), stripes[1], slide(stripes[1]), 328 to 30, 452 to 30, 278 to 330, 153 to 330)
        poly(Color(0xFFD03D2A), stripes[2], slide(stripes[2]), 452 to 30, 577 to 30, 403 to 330, 278 to 330)
        poly(
            Color.White, letter, (1f - letter) * 30f * k,
            577 to 30, 692 to 30, 692 to 152, 765 to 30, 877 to 30, 877 to 330, 771 to 330,
            771 to 207, 700 to 330, 600 to 330, 600 to 207, 528 to 330, 403 to 330,
        )
    }

/**
 * Page background. Motorsport theme adds the three slanted M stripes, faint, at the right edge so icons and text stay readable.
 */
@Composable
fun Modifier.mBackground(settings: LauncherSettings): Modifier {
    val base = Pal.background.copy(alpha = if (settings.wallpaper) 0.6f else 1f)
    val glow = Pal.accent.copy(alpha = 0.18f)
    return background(base).drawBehind {
        if (settings.theme != LauncherTheme.MOTORSPORT) return@drawBehind
        val band = size.width * 0.07f
        val lean = size.height * 0.55f
        val x0 = size.width * 0.74f
        listOf(Color(0xFF2A65AD), Color(0xFF163B74), Color(0xFFD03D2A)).forEachIndexed { i, c ->
            val x = x0 + i * band
            val p = Path().apply {
                moveTo(x, size.height); lineTo(x + band, size.height); lineTo(x + band + lean, 0f); lineTo(x + lean, 0f); close()
            }
            drawPath(p, c.copy(alpha = 0.28f))
        }
        drawRect(
            Brush.radialGradient(listOf(glow, Color.Transparent), Offset(size.width * 0.15f, size.height * 1.1f), size.width * 0.6f),
        )
    }
}

/** Self-test sweep like a real cluster: both gauges run to full scale and back, once per process, after the splash. */
object GaugeSweep {
    var go by mutableStateOf(false)
    val played = mutableSetOf<Boolean>() // keyed by `mirrored`; survives leaving and returning to the dashboard
}

/** A ~100° arc facing the middle of the screen: left (speed) or [mirrored] right (tach). Values at/after [redFrom] are red. */
@Composable
fun ArcGauge(
    value: Float?, max: Float, labelStep: Float, minorStep: Float, mirrored: Boolean, redFrom: Float?,
    modifier: Modifier, readout: @Composable () -> Unit,
) {
    val accent = Pal.accent
    val track = Pal.text.copy(alpha = 0.2f)
    val tick = Pal.text.copy(alpha = 0.7f)
    val measurer = rememberTextMeasurer()
    val selfTest = remember { Animatable(0f) }
    var sweeping by remember { mutableStateOf(false) }
    LaunchedEffect(GaugeSweep.go) {
        if (GaugeSweep.go && GaugeSweep.played.add(mirrored)) {
            sweeping = true
            selfTest.animateTo(1f, tween(800))
            selfTest.animateTo(0f, tween(700))
            sweeping = false
        }
    }
    val inRed = !sweeping && redFrom != null && (value ?: 0f) >= redFrom
    val flash = blinkAlpha(inRed) // shift light: the tach arc pulses in the red zone
    val label = TextStyle(color = Pal.text, fontSize = 13.sp)
    Box(modifier, contentAlignment = BiasAlignment(if (mirrored) -0.15f else 0.15f, 0f)) {
        Canvas(Modifier.fillMaxSize()) {
            val pad = 12.dp.toPx()
            val r = minOf(size.height * 0.58f, size.width * 0.72f)
            val cx = if (mirrored) size.width - pad - r else pad + r
            val cy = size.height / 2
            val start = if (mirrored) 50f else 130f
            val sweep = if (mirrored) -100f else 100f
            fun point(f: Float, radius: Float): Offset {
                val a = Math.toRadians((start + sweep * f).toDouble())
                return Offset(cx + radius * cos(a).toFloat(), cy + radius * sin(a).toFloat())
            }
            val topLeft = Offset(cx - r, cy - r)
            val box = Size(2 * r, 2 * r)
            val stroke = 6.dp.toPx()
            drawArc(track, start, sweep, false, topLeft, box, style = Stroke(stroke, cap = StrokeCap.Round))
            val shown = if (sweeping) selfTest.value * max else value
            val f = gaugeFraction(shown, max)
            if (shown != null && f > 0f) {
                val c = if (redFrom != null && shown >= redFrom) MRed else accent
                drawArc(c.copy(alpha = 0.3f * flash), start, sweep * f, false, topLeft, box, style = Stroke(stroke * 2.4f, cap = StrokeCap.Round))
                drawArc(c.copy(alpha = flash), start, sweep * f, false, topLeft, box, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            var v = 0f
            while (v <= max + 0.001f) {
                val major = abs(v / labelStep - Math.round(v / labelStep)) < 0.001f
                val len = (if (major) 18.dp else 9.dp).toPx()
                val red = redFrom != null && v >= redFrom
                val fr = v / max
                drawLine(
                    if (red) MRed else tick, point(fr, r - stroke), point(fr, r - stroke - len),
                    strokeWidth = (if (major) 2.dp else 1.dp).toPx(),
                )
                if (major) {
                    val text = measurer.measure(v.roundToInt().toString(), if (red) label.copy(color = MRed) else label)
                    val p = point(fr, r - stroke - len - 16.dp.toPx())
                    drawText(text, topLeft = p - Offset(text.size.width / 2f, text.size.height / 2f))
                }
                v += minorStep
            }
        }
        readout()
    }
}

@Composable
fun Readout(value: String, unit: String, size: Int) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(value, color = Pal.text, fontSize = size.sp, fontWeight = FontWeight.Bold)
    Text(unit, color = Pal.accent, fontSize = 16.sp)
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ClusterCenter(
    gpsFix: Boolean, gpsGranted: Boolean, vehicle: VehicleTelemetry, trip: TripState, onResetTrip: () -> Unit,
    onEnableGps: () -> Unit,
    modifier: Modifier,
) = Column(modifier.padding(horizontal = 8.dp), Arrangement.Center, Alignment.CenterHorizontally) {
    if (!gpsFix) {
        Box(Modifier.size(44.dp).border(2.dp, Pal.accent, CircleShape), Alignment.Center) {
            Text("!", color = Pal.accent, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        Text("No GPS", color = Pal.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        if (!gpsGranted) Button(onEnableGps, Modifier.heightIn(min = 48.dp), shape = CardShape) { Text("Enable GPS") }
        Spacer(Modifier.height(16.dp))
    }
    val coolant = vehicle.coolantTemperature?.roundToInt()?.let { "$it°C" } ?: "--"
    val battery = vehicle.batteryVoltage?.let { "%.1fV".format(Locale.ROOT, it) } ?: "--"
    val hot = coolantAlert(vehicle)
    val low = batteryAlert(vehicle)
    val blink = blinkAlpha(hot || low)
    Text(
        "COOLANT $coolant    BATT $battery",
        color = if (hot || low) MRed.copy(alpha = blink) else Pal.text.copy(alpha = 0.8f),
        fontSize = 13.sp, fontWeight = if (hot || low) FontWeight.Bold else null,
    )
    // Hold to reset, like a car's trip button; the Settings screen has a plain button too.
    Text(
        "TRIP ${tripText(trip)}", color = Pal.text.copy(alpha = 0.8f), fontSize = 13.sp,
        modifier = Modifier.padding(top = 8.dp).combinedClickable(onClick = {}, onLongClick = onResetTrip),
    )
}
