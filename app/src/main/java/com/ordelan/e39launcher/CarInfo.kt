package com.ordelan.e39launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.roundToInt

/** Second home page (swipe left): car data. Anything the car does not report shows `--`. */
@Composable
fun CarInfoScreen(settings: LauncherSettings, vehicle: VehicleTelemetry, trip: TripState, odometerKm: Double?) {
    val oil = oilRemainingKm(odometerKm, settings.serviceKm)
    val cards = listOf(
        Card("ODOMETER (EST.)", odometerKm?.let { "%,.0f".format(Locale.ROOT, it) } ?: "--", if (odometerKm == null) "set in Settings" else "km"),
        Card("TRIP", "%.1f".format(Locale.ROOT, trip.meters / 1000), "km"),
        Card("FUEL", vehicle.fuelLevel?.roundToInt()?.toString() ?: "--", "%"),
        Card("COOLANT", vehicle.coolantTemperature?.roundToInt()?.toString() ?: "--", "°C", coolantAlert(vehicle)),
        Card("OIL", vehicle.oilTemperature?.roundToInt()?.toString() ?: "--", "°C"),
        Card("BATTERY", vehicle.batteryVoltage?.let { "%.1f".format(Locale.ROOT, it) } ?: "--", "V", batteryAlert(vehicle)),
        Card("OIL SERVICE", oil?.let { if (it < 0) "OVERDUE" else "%,.0f".format(Locale.ROOT, it) } ?: "--", if (oil == null) "set in Settings" else "km left", oil != null && oil < 0),
        Card("AVG SPEED", avgKmh(trip)?.roundToInt()?.toString() ?: "--", "km/h"),
        Card("MAX SPEED", trip.maxMps.takeIf { it > 0 }?.let { (it * 3.6f).roundToInt().toString() } ?: "--", "km/h"),
    )
    Column(
        Modifier.fillMaxSize().mBackground(settings).safeDrawingPadding().padding(12.dp),
        Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            MLogo()
            Spacer(Modifier.width(10.dp))
            Text("CAR", color = Pal.text, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)
        }
        cards.chunked(3).forEach { row ->
            Row(Modifier.weight(1f).fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                row.forEach { InfoCard(it, Modifier.weight(1f)) }
            }
        }
    }
}

private data class Card(val label: String, val value: String, val unit: String, val alert: Boolean = false)

@Composable
private fun InfoCard(c: Card, modifier: Modifier) {
    val blink = blinkAlpha(c.alert)
    Box(modifier.fillMaxSize().clip(CardShape).background(if (c.alert) MRed.copy(alpha = 0.25f * blink) else Pal.surface.copy(alpha = 0.9f)), Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(c.label, color = Pal.text.copy(alpha = 0.7f), fontSize = 14.sp)
            Readout(c.value, c.unit, if (c.value.length > 5) 30 else 40)
        }
    }
}

@Composable
fun PageDots(current: Int, count: Int, modifier: Modifier = Modifier) =
    Row(modifier.padding(bottom = 6.dp), Arrangement.spacedBy(8.dp)) {
        repeat(count) { Box(Modifier.size(8.dp).clip(CircleShape).background(if (it == current) Pal.accent else Pal.text.copy(alpha = 0.3f))) }
    }
