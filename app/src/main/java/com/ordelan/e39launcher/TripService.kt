package com.ordelan.e39launcher

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Owns the GPS listener and the trip/odometer counters, so distance keeps counting while another app
 * (navigation, video) is in front. The launcher UI only reads the state in the companion.
 */
class TripService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val prefs by lazy { Prefs(applicationContext) }
    private val tracker by lazy { GpsSpeed(applicationContext).also { it.onFix = ::onFix } }
    private var prev: Fix? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel(CHANNEL, "Trip tracking", NotificationManager.IMPORTANCE_LOW))
        }
        val note: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("E39 Launcher")
            .setContentText("Tracking speed and trip")
            .setOngoing(true)
            .build()
        try {
            ServiceCompat.startForeground(this, 1, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } catch (e: SecurityException) { // location permission missing: nothing to track
            stopSelf()
            return
        }
        gps = tracker
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        scope.launch {
            load(prefs)
            tracker.start()
        }
        return START_STICKY
    }

    private fun onFix(f: Fix) {
        if (!loaded) return
        trip = advance(trip, prev, f)
        odo = advance(odo, prev, f)
        prev = f
        lastFix = f
        lastFixMs = SystemClock.elapsedRealtime()
        saveSometimes(applicationContext)
    }

    override fun onDestroy() {
        tracker.stop()
        gps = null
        save(applicationContext)
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "trip"
        var trip by mutableStateOf(TripState())
        var odo by mutableStateOf(TripState())
        var gps by mutableStateOf<GpsSpeed?>(null)
        var lastFix by mutableStateOf<Fix?>(null)
        private var loaded = false
        private var lastFixMs = 0L
        private var lastObdMs = 0L
        private var lastSave = 0L

        /** OBD speed as a trip fallback: counts only while GPS has had no fix for 3 s (tunnel, garage). */
        fun obdSpeed(context: Context, kmh: Float) {
            val now = SystemClock.elapsedRealtime()
            val dt = now - lastObdMs
            lastObdMs = now
            if (!loaded || !obdFallbackDue(now, lastFixMs)) return
            trip = advanceBySpeed(trip, kmh, dt)
            odo = advanceBySpeed(odo, kmh, dt)
            saveSometimes(context)
        }

        private fun saveSometimes(context: Context) {
            val now = System.currentTimeMillis()
            if (now - lastSave > 30_000) { lastSave = now; save(context) }
        }

        fun start(context: Context) = ContextCompat.startForegroundService(context, Intent(context, TripService::class.java))

        /** Loads the saved counters once; safe to call from the UI and the service. */
        suspend fun load(prefs: Prefs) {
            if (loaded) return
            val s = prefs.settings.first()
            if (loaded) return // another caller finished while this one was reading
            trip = s.trip
            odo = TripState(s.odoMeters)
            if (lastFix == null && s.lastLat != null && s.lastLon != null) lastFix = Fix(s.lastLat, s.lastLon, 0f, 0L) // so Auto theme knows the sun right after boot
            loaded = true
        }

        // Own scope: this also runs from onDestroy, after the service scope is cancelled.
        private fun save(context: Context) {
            if (!loaded) return // counters are still the defaults; saving would overwrite the stored trip and odometer with zeros
            val t = trip
            val o = odo.meters
            val pos = lastFix
            val p = Prefs(context)
            CoroutineScope(Dispatchers.IO).launch { p.setTrip(t); p.setOdoMeters(o); pos?.let { p.setLastPosition(it.lat, it.lon) } }
        }
    }
}
