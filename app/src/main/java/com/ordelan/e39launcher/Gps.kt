package com.ordelan.e39launcher

import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

const val STALE_FIX_MS = 5_000L

fun toKmh(speedMps: Float): Float = speedMps * 3.6f

/** GPS speed in km/h, or null (shown as "--") when there is no fresh fix. Caller must hold location permission. */
class GpsSpeed(context: Context) : LocationListener {
    private val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val handler = Handler(Looper.getMainLooper())
    private val expire = Runnable { speedKmh = null }
    /** Called for every raw fix; the trip meter listens here. */
    var onFix: (Fix) -> Unit = {}
    var speedKmh by mutableStateOf<Float?>(null)
        private set

    fun start() {
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this)
        } catch (e: SecurityException) { // permission revoked
            speedKmh = null
        } catch (e: IllegalArgumentException) { // head unit without a GPS provider
            speedKmh = null
        }
    }

    fun stop() {
        lm.removeUpdates(this)
        handler.removeCallbacks(expire)
        speedKmh = null
    }

    override fun onLocationChanged(location: Location) {
        speedKmh = if (location.hasSpeed()) toKmh(location.speed) else null
        if (location.hasSpeed()) {
            onFix(Fix(location.latitude, location.longitude, location.speed, location.time, if (location.hasAccuracy()) location.accuracy else 0f))
        }
        handler.removeCallbacks(expire)
        handler.postDelayed(expire, STALE_FIX_MS)
    }

    override fun onProviderDisabled(provider: String) { speedKmh = null }
    override fun onProviderEnabled(provider: String) = Unit
    @Deprecated("Required on API < 30")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
}
