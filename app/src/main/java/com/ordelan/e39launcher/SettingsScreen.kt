package com.ordelan.e39launcher

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.roundToInt

@Composable
private fun Page(title: String, content: @Composable () -> Unit) = Column(
    Modifier.fillMaxSize().background(Pal.background).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
    Arrangement.spacedBy(8.dp),
) {
    Text(title, color = Pal.accent, style = MaterialTheme.typography.headlineSmall)
    content()
}

/** Hub: quick-launch shortcuts, then one tile per section. */
@Composable
fun MenuScreen(
    settings: LauncherSettings,
    apps: List<AppEntry>,
    onLaunch: (String) -> Unit,
    onAssign: (slot: Int) -> Unit,
    onApps: () -> Unit,
    onObd: () -> Unit,
    onDiagnostics: () -> Unit,
    onSettings: () -> Unit,
) = Page("MENU") {
    Row(Modifier.fillMaxWidth().height(72.dp), Arrangement.spacedBy(8.dp)) {
        SLOT_LABELS.forEachIndexed { i, label ->
            val pkg = settings.shortcuts[i] ?: defaultSlotApp(i, apps)
            val app = apps.firstOrNull { it.packageName == pkg }
            Tile(
                description = "$label ${app?.label ?: "(hold to assign)"}", modifier = Modifier.weight(1f),
                onClick = { if (app != null) onLaunch(app.packageName) else onAssign(i) },
                onLongClick = { onAssign(i) },
            ) { ShortcutIcon(i, app) }
        }
    }
    Row(Modifier.fillMaxWidth().height(140.dp), Arrangement.spacedBy(8.dp)) {
        SectionTile("Apps", Modifier.weight(1f), onApps) { AppsIcon(Modifier.size(48.dp)) }
        SectionTile("OBD", Modifier.weight(1f), onObd) { ObdIcon(Modifier.size(48.dp)) }
        SectionTile("Diagnostics", Modifier.weight(1f), onDiagnostics) {
            Icon(Icons.Default.Info, null, Modifier.size(48.dp), tint = Pal.accent)
        }
        SectionTile("Settings", Modifier.weight(1f), onSettings) {
            Icon(Icons.Default.Settings, null, Modifier.size(48.dp), tint = Pal.accent)
        }
    }
}

@Composable
private fun SectionTile(label: String, modifier: Modifier, onClick: () -> Unit, icon: @Composable () -> Unit) =
    Tile(label, modifier, onClick) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            icon()
            Text(label, color = Pal.text, fontSize = 18.sp)
        }
    }

@Composable
fun ObdScreen(
    adapterLabel: String,
    status: String,
    vehicle: VehicleTelemetry,
    onAdapter: () -> Unit,
) = Page("OBD") {
    Action("Adapter: $adapterLabel", onAdapter)
    Text("Status: $status", color = Pal.text)
    Text("Pair the ELM327 Bluetooth dongle in Android Bluetooth settings first, then pick it here.", color = Pal.text.copy(alpha = 0.7f), fontSize = 14.sp)
    Text("LIVE DATA", color = Pal.accent, modifier = Modifier.padding(top = 8.dp))
    val rows = listOf(
        "RPM" to vehicle.rpm?.toString(),
        "Speed" to vehicle.speedKmh?.roundToInt()?.let { "$it km/h" },
        "Coolant" to vehicle.coolantTemperature?.roundToInt()?.let { "$it °C" },
        "Battery" to vehicle.batteryVoltage?.let { "%.1f V".format(Locale.ROOT, it) },
        "Fuel" to vehicle.fuelLevel?.roundToInt()?.let { "$it %" },
        "Oil temp" to vehicle.oilTemperature?.roundToInt()?.let { "$it °C" },
    )
    rows.forEach { (name, value) -> Text("$name: ${value ?: "--"}", color = Pal.text, fontSize = 18.sp) }
}

@Composable
fun SettingsScreen(
    settings: LauncherSettings,
    isDefault: Boolean,
    otherHomes: List<HomeApp>,
    diagnostics: String,
    version: String,
    onClock24: (Boolean) -> Unit,
    onTheme: () -> Unit,
    onMode: () -> Unit,
    onWallpaper: (Boolean) -> Unit,
    onStartupAnim: (Boolean) -> Unit,
    onStartupSound: (Boolean) -> Unit,
    onTestSound: () -> Unit,
    onFullscreen: (Boolean) -> Unit,
    odometerKm: Double?,
    onOdometer: (Double) -> Unit,
    onOilChanged: () -> Unit,
    onClearShortcut: (Int) -> Unit,
    onResetTrip: () -> Unit,
    onChooseDefault: () -> Unit,
    onOpenHome: (HomeApp) -> Unit,
    onAndroidSettings: () -> Unit,
    onAppInfo: () -> Unit,
) = Page("SETTINGS") {
    Action("Theme: ${settings.theme.label}", onTheme)
    Action("Brightness: ${settings.mode.label}", onMode)
    SwitchRow("24-hour clock", settings.clock24, onClock24)
    SwitchRow("Show system wallpaper", settings.wallpaper, onWallpaper)
    SwitchRow("Startup animation", settings.startupAnim, onStartupAnim)
    SwitchRow("Startup sound (with the animation)", settings.startupSound, onStartupSound)
    Action("Play startup sound now", onTestSound)
    SwitchRow("Full screen (hide system bars)", settings.fullscreen, onFullscreen)
    var odo by remember { mutableStateOf("") }
    Text("Odometer: ${odometerKm?.let { "%,.0f km (estimate: your value + GPS distance)".format(Locale.ROOT, it) } ?: "not set"}", color = Pal.text)
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        OutlinedTextField(
            odo, { odo = it.filter(Char::isDigit).take(7) }, Modifier.weight(1f), singleLine = true,
            label = { Text("Current odometer (km)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        Button({ odo.toDoubleOrNull()?.let { onOdometer(it); odo = "" } }, Modifier.heightIn(min = 48.dp), shape = CardShape) { Text("Set") }
    }
    val oil = oilRemainingKm(odometerKm, settings.serviceKm)
    Text("Oil change every ${OIL_INTERVAL_KM.toInt()} km: ${oil?.let { if (it < 0) "overdue by %,.0f km".format(Locale.ROOT, -it) else "%,.0f km left".format(Locale.ROOT, it) } ?: "set the odometer, then mark the last change"}", color = Pal.text)
    if (odometerKm != null) Action("Oil changed now (at ${"%,.0f".format(Locale.ROOT, odometerKm)} km)", onOilChanged)
    SLOT_LABELS.forEachIndexed { i, label ->
        if (settings.shortcuts[i] != null) Action("Clear $label shortcut") { onClearShortcut(i) }
    }
    Action("Reset trip", onResetTrip)
    Text("LAUNCHER RECOVERY", color = Pal.accent, modifier = Modifier.padding(top = 8.dp))
    Text(if (isDefault) "Default HOME: YES" else "Default HOME: NO", color = Pal.text)
    Action("Choose default launcher", onChooseDefault)
    otherHomes.forEach { Action("Open ${it.label}") { onOpenHome(it) } }
    Action("Android settings", onAndroidSettings)
    Action("App info / uninstall", onAppInfo)
    Text("ABOUT", color = Pal.accent, modifier = Modifier.padding(top = 8.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MLogo(Modifier.height(28.dp).width(80.dp))
        Column {
            Text("E39 Motorsport Launcher", color = Pal.text, fontWeight = FontWeight.Bold)
            Text("Version $version", color = Pal.text)
        }
    }
    Text(
        "Home launcher for the BMW E39 head unit (ZQ9109S-4G). Cluster-style speedometer and tachometer, car info, trip computer, read-only OBD-II.\n" +
            "Open source, MIT license: github.com/jdnielss/BMW-E39-Launcher\n" +
            "Not affiliated with BMW AG. Readings are for information only; the instrument cluster is the reference.",
        color = Pal.text.copy(alpha = 0.8f),
    )
    Text(diagnostics, color = Pal.text, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Pal.text, modifier = Modifier.weight(1f))
        Switch(checked, onChange)
    }

@Composable
private fun Action(label: String, onClick: () -> Unit) =
    Button(onClick, Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = CardShape) { Text(label) }

/** OBD-II port: trapezoid connector with two rows of pins. */
@Composable
fun ObdIcon(modifier: Modifier = Modifier.size(32.dp)) {
    val c = Pal.accent
    Canvas(modifier) {
        val u = size.width / 28f
        val body = Path().apply {
            moveTo(2f * u, 8f * u); lineTo(26f * u, 8f * u); lineTo(23f * u, 22f * u); lineTo(5f * u, 22f * u); close()
        }
        drawPath(body, c, style = Stroke(2f * u, cap = StrokeCap.Round))
        for (x in 0..3) {
            drawCircle(c, 1.2f * u, Offset((8f + x * 4f) * u, 12f * u))
            drawCircle(c, 1.2f * u, Offset((9f + x * 3.3f) * u, 17.5f * u))
        }
    }
}
