package com.ordelan.e39launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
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
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.roundToInt

private const val REDLINE_RPM_K = 7f // E39 M5 redline; ticks and arc turn red from here

@Composable
fun DashboardScreen(
    settings: LauncherSettings,
    speedKmh: Float?,
    gpsGranted: Boolean,
    vehicle: VehicleTelemetry,
    trip: TripState,
    onResetTrip: () -> Unit,
    media: MediaState?,
    mediaAccess: Boolean,
    onEnableGps: () -> Unit,
    onEnableMedia: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onMenu: () -> Unit,
) {
    val glow = Pal.accent
    // GPS is preferred; the OBD speed only fills in when there is no fix.
    val speed = speedKmh ?: vehicle.speedKmh
    val rpmK = vehicle.rpm?.let { it / 1000f }
    Column(
        Modifier.fillMaxSize()
            .background(Pal.background.copy(alpha = if (settings.wallpaper) 0.6f else 1f))
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        listOf(glow.copy(alpha = 0.35f), Color.Transparent),
                        center = Offset(size.width / 2, size.height * 1.05f), radius = size.width * 0.55f,
                    ),
                )
            }
            .safeDrawingPadding().padding(12.dp),
        Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            MLogo()
            Spacer(Modifier.width(10.dp))
            Text("E39 MOTORSPORT", color = Pal.text, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic, modifier = Modifier.weight(1f))
            Clock(settings.clock24)
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier.size(48.dp).clip(CardShape).background(Pal.surface.copy(alpha = 0.9f)).clickable(onClick = onMenu),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Default.Settings, contentDescription = "Menu", tint = Pal.accent, modifier = Modifier.size(28.dp)) }
        }
        Row(Modifier.weight(1f).fillMaxWidth()) {
            ArcGauge(speed, 300f, 50f, 10f, mirrored = false, redFrom = null, Modifier.weight(0.36f).fillMaxSize()) {
                Readout(speed?.roundToInt()?.toString() ?: "--", "km/h", 72)
            }
            ClusterCenter(
                gpsFix = speedKmh != null, gpsGranted = gpsGranted, vehicle = vehicle, trip = trip, onResetTrip = onResetTrip, media = media, mediaAccess = mediaAccess,
                onEnableGps = onEnableGps, onEnableMedia = onEnableMedia, onPrevious = onPrevious, onPlayPause = onPlayPause, onNext = onNext,
                modifier = Modifier.weight(0.28f).fillMaxSize(),
            )
            ArcGauge(rpmK, 8f, 1f, 0.5f, mirrored = true, redFrom = REDLINE_RPM_K, Modifier.weight(0.36f).fillMaxSize()) {
                Readout(rpmK?.let { "%.1f".format(Locale.ROOT, it) } ?: "--", "x1000 r/min", 64)
            }
        }
    }
}

@Composable
private fun Clock(is24: Boolean) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(60_000L - now.second * 1000L - now.nano / 1_000_000)
        }
    }
    val time = DateTimeFormatter.ofPattern(if (is24) "HH:mm" else "h:mm a").format(now)
    val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(now)
    Text("$time  ·  $date", color = Pal.text, fontSize = 18.sp)
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun Tile(description: String, modifier: Modifier, onClick: () -> Unit, onLongClick: (() -> Unit)? = null, icon: @Composable () -> Unit) {
    Box(
        modifier.fillMaxSize().clip(CardShape).background(Pal.surface.copy(alpha = 0.9f))
            .semantics { contentDescription = description } // icon-only, so screen readers need the name
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        contentAlignment = Alignment.Center,
    ) { icon() }
}
