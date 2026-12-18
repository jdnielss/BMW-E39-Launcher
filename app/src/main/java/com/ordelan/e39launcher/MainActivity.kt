package com.ordelan.e39launcher

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.Alignment
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalTime

private inline fun <reified T : Enum<T>> T.next(): T = enumValues<T>().let { it[(ordinal + 1) % it.size] }

private enum class Screen { DASHBOARD, DRAWER, OBD, DIAGNOSTICS, SETTINGS }

class MainActivity : ComponentActivity() {
    private val prefs by lazy { Prefs(applicationContext) }
    private var apps by mutableStateOf(emptyList<AppEntry>())
    private var appsKey = emptyList<String>()
    private var homes by mutableStateOf(emptyList<HomeApp>())
    private var isDefault by mutableStateOf(false)
    private val trip get() = TripService.trip
    private val odo get() = TripService.odo
    private var fullscreenOn = true
    private var homePresses by mutableIntStateOf(0)
    private var gpsGranted by mutableStateOf(false)
    private val locationPermissions = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    private val requestLocation = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refreshGps() }
    private val obd by lazy { ObdController(applicationContext, lifecycleScope) }
    private val requestBluetooth = registerForActivityResult(ActivityResultContracts.RequestPermission()) { startObd() }
    private var report by mutableStateOf<String?>(null)
    private var reportStatus by mutableStateOf("")
    private var screen by mutableStateOf(Screen.DASHBOARD)
    private var pickSlot by mutableStateOf<Int?>(null)

    // Home button while already running: singleTask re-delivers the intent here.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (Intent.CATEGORY_HOME in (intent.categories ?: emptySet())) { screen = Screen.DASHBOARD; pickSlot = null; homePresses++ }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            // null until DataStore loads (milliseconds), so the startup preference is known before anything is drawn.
            val loaded by prefs.settings.collectAsState(null)
            val settings = loaded
            var hour by remember { mutableIntStateOf(LocalTime.now().hour) }
            LaunchedEffect(Unit) { while (true) { delay(60_000); hour = LocalTime.now().hour } }
            val systemDark = isSystemInDarkTheme()
            // derivedStateOf: lastFix changes every second, but the sun flag only at sunrise/sunset, so the whole screen is not recomposed per fix.
            val sun by remember { derivedStateOf { hour; TripService.lastFix?.let { sunUp(it.lat, it.lon, System.currentTimeMillis()) } } }
            E39Theme(palette(settings?.theme ?: LauncherTheme.MOTORSPORT, isNight(settings?.mode ?: ThemeMode.AUTO, hour, systemDark, sun))) {
                if (settings == null) return@E39Theme
                val scope = rememberCoroutineScope()
                val pager = rememberPagerState(initialPage = 1) { 3 + appPageCount(apps.size) } // menu, cluster, car info, then app pages
                LaunchedEffect(homePresses) { if (homePresses > 0) pager.scrollToPage(1) }
                LaunchedEffect(settings.fullscreen) { fullscreenOn = settings.fullscreen; applyFullscreen() }
                var splash by remember { mutableStateOf(settings.startupAnim && !BootState.shown) }
                LaunchedEffect(Unit) { BootState.shown = true }
                LaunchedEffect(splash) { if (!splash) GaugeSweep.go = true }
                // A steady speed does not change the state, so poll once a second instead of reacting to changes.
                LaunchedEffect(Unit) { while (true) { delay(1_000); obd.telemetry.speedKmh?.let { TripService.obdSpeed(applicationContext, it) } } }
                Box(Modifier.fillMaxSize()) {
                // Back leaves a sub-screen; the pager stays on the menu page it was opened from.
                BackHandler(screen != Screen.DASHBOARD) {
                    pickSlot = null
                    screen = Screen.DASHBOARD
                }
                when (screen) {
                    Screen.DASHBOARD -> Box(Modifier.fillMaxSize()) {
                    HorizontalPager(pager, Modifier.fillMaxSize()) { page -> if (page == 0) MenuScreen(
                        settings, apps,
                        onLaunch = ::launchApp,
                        onAssign = { pickSlot = it; screen = Screen.DRAWER },
                        onApps = { screen = Screen.DRAWER },
                        onObd = { screen = Screen.OBD },
                        onDiagnostics = { screen = Screen.DIAGNOSTICS; refreshReport() },
                        onSettings = { screen = Screen.SETTINGS },
                    ) else if (page == 1) DashboardScreen(
                        settings,
                        speedKmh = TripService.gps?.speedKmh,
                        gpsGranted = gpsGranted,
                        vehicle = obd.telemetry,
                        trip = trip,
                        onResetTrip = ::resetTrip,
                        onEnableGps = { requestLocation.launch(locationPermissions) },
                    ) else if (page == 2) CarInfoScreen(settings, obd.telemetry, trip, odometerKm(settings.odoBaseKm, odo.meters))
                    else AppsPage(
                        settings, visibleApps(apps, "", settings.favorites).chunked(APPS_PER_PAGE).getOrElse(page - 3) { emptyList() },
                        onLaunch = ::launchApp, onToggleFavorite = { scope.launch { prefs.toggleFavorite(it) } },
                    ) }
                    PageDots(pager.currentPage, pager.pageCount, Modifier.align(Alignment.BottomCenter))
                    }
                    Screen.DRAWER -> DrawerScreen(
                        apps, settings.favorites, pickSlot,
                        onTap = { pkg ->
                            val slot = pickSlot
                            if (slot != null) {
                                scope.launch { prefs.setShortcut(slot, pkg) }
                                pickSlot = null; screen = Screen.DASHBOARD
                            } else launchApp(pkg)
                        },
                        onToggleFavorite = { scope.launch { prefs.toggleFavorite(it) } },
                    )
                    Screen.OBD -> ObdScreen(
                        adapterLabel = settings.obdAddress?.let { a -> pairedDevices(this@MainActivity).firstOrNull { it.second == a }?.first ?: a } ?: "None",
                        status = obd.status.label,
                        vehicle = obd.telemetry,
                        onAdapter = { cycleObdAdapter(settings.obdAddress) },
                    )
                    Screen.DIAGNOSTICS -> DiagnosticsScreen(
                        report, reportStatus,
                        onRefresh = ::refreshReport,
                        onSave = { report?.let { text -> lifecycleScope.launch { reportStatus = withContext(Dispatchers.IO) { saveReport(applicationContext, text) } } } },
                    )
                    Screen.SETTINGS -> SettingsScreen(
                        settings, isDefault = isDefault, otherHomes = homes, diagnostics = diagnostics(), version = version(),
                        onClock24 = { scope.launch { prefs.setClock24(it) } },
                        onTheme = { scope.launch { prefs.setTheme(settings.theme.next()) } },
                        onMode = { scope.launch { prefs.setMode(settings.mode.next()) } },
                        onWallpaper = { scope.launch { prefs.setWallpaper(it) } },
                        onStartupAnim = { scope.launch { prefs.setStartupAnim(it) } },
                        onTestSound = { playChime(applicationContext) },
                        onStartupSound = { scope.launch { prefs.setStartupSound(it) } },
                        onFullscreen = { scope.launch { prefs.setFullscreen(it) } },
                        odometerKm = odometerKm(settings.odoBaseKm, odo.meters),
                        onOdometer = { km -> TripService.odo = TripState(); scope.launch { prefs.setOdometer(km) } },
                        onOilChanged = { odometerKm(settings.odoBaseKm, odo.meters)?.let { km -> scope.launch { prefs.setServiceKm(km) } } },
                        onClearShortcut = { scope.launch { prefs.setShortcut(it, null) } },
                        onResetTrip = ::resetTrip,
                        onChooseDefault = { open(Intent(Settings.ACTION_HOME_SETTINGS)) },
                        onOpenHome = {
                            open(
                                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                                    .setComponent(ComponentName(it.packageName, it.activityName))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        },
                        onAndroidSettings = { open(Intent(Settings.ACTION_SETTINGS)) },
                        onAppInfo = { open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) },
                    )
                }
                if (splash) BootSplash(settings.startupSound) { splash = false }
                }
            }
        }
    }

    // GPS and the trip meter run in TripService; OBD runs only while the launcher is visible (see onStop).
    override fun onStart() {
        super.onStart()
        lifecycleScope.launch { TripService.load(prefs) }
        refreshGps()
        startObd()
    }

    private fun refreshReport() {
        report = null
        reportStatus = ""
        lifecycleScope.launch {
            report = withContext(Dispatchers.IO) {
                buildReport(deviceInfo(applicationContext), collectPackages(applicationContext), installedHomeApps())
            }
        }
    }

    private fun resetTrip() {
        TripService.trip = TripState()
        lifecycleScope.launch { prefs.setTrip(TripState()) }
    }

    // Sticky immersive: bars stay hidden; an edge swipe shows them briefly. Vendor-drawn bars may ignore this.
    private fun applyFullscreen() {
        val c = WindowCompat.getInsetsController(window, window.decorView)
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (fullscreenOn) c.hide(WindowInsetsCompat.Type.systemBars()) else c.show(WindowInsetsCompat.Type.systemBars())
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyFullscreen()
    }

    private fun startObd() {
        lifecycleScope.launch { obd.start(prefs.settings.first().obdAddress) }
    }

    // Bluetooth devices can only be listed with BLUETOOTH_CONNECT on Android 12+; older versions use install-time permissions.
    private fun cycleObdAdapter(current: String?) {
        if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestBluetooth.launch(Manifest.permission.BLUETOOTH_CONNECT)
            return
        }
        val options = listOf<String?>(null) + pairedDevices(this).map { it.second }
        val next = options[(options.indexOf(current) + 1) % options.size]
        lifecycleScope.launch {
            prefs.setObdAddress(next)
            obd.start(next)
        }
    }

    override fun onStop() {
        obd.stop()
        super.onStop()
    }

    private fun refreshGps() {
        gpsGranted = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (gpsGranted) TripService.start(this)
    }

    // Refresh platform state after returning from other apps or Settings.
    override fun onResume() {
        super.onResume()
        // Icons are slow to draw (~10-25 ms each), so reload only when an app was installed or removed.
        lifecycleScope.launch {
            val loaded = withContext(Dispatchers.Default) {
                val key = launcherPackages(packageManager, packageName)
                if (key == appsKey) null else loadApps(packageManager, packageName).also { appsKey = key }
            }
            if (loaded != null) apps = loaded
        }
        homes = otherHomeApps(installedHomeApps(), packageName)
        isDefault = packageManager.resolveActivity(homeIntent(), PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName == packageName
    }

    private fun launchApp(pkg: String) {
        val intent = packageManager.getLaunchIntentForPackage(pkg)
        if (intent == null) toast("App not available") else open(intent)
    }

    // Vendor ROMs may remove screens or apps; a crash here would take down HOME.
    private fun open(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: RuntimeException) {
            toast("Not available on this unit: ${e.javaClass.simpleName}")
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()

    private fun homeIntent() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)

    private fun installedHomeApps(): List<HomeApp> =
        packageManager.queryIntentActivities(homeIntent(), 0).map {
            HomeApp(it.activityInfo.packageName, it.activityInfo.name, it.loadLabel(packageManager).toString(), it.priority)
        }

    private fun version(): String = runCatching {
        val p = packageManager.getPackageInfo(packageName, 0)
        "${p.versionName} (build ${androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(p)})"
    }.getOrDefault("?")

    private fun diagnostics(): String {
        val m = resources.displayMetrics
        return """
            v${version()} · Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})
            ${Build.MANUFACTURER} ${Build.MODEL} / ${Build.DEVICE}
            ABI ${Build.SUPPORTED_ABIS.joinToString()}
            Display ${m.widthPixels}×${m.heightPixels} px, ${m.densityDpi} dpi
            ${Build.FINGERPRINT}
        """.trimIndent()
    }
}
