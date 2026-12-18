package com.ordelan.e39launcher

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

const val SLOT_COUNT = 4 // MAPS, PHONE, RADIO, CARPLAY
val SLOT_LABELS = listOf("MAPS", "PHONE", "RADIO", "CARPLAY")

data class LauncherSettings(
    val shortcuts: List<String?> = List(SLOT_COUNT) { null },
    val favorites: Set<String> = emptySet(),
    val clock24: Boolean = true,
    val theme: LauncherTheme = LauncherTheme.MOTORSPORT,
    val obdAddress: String? = null,
    val trip: TripState = TripState(),
    val mode: ThemeMode = ThemeMode.AUTO,
    val wallpaper: Boolean = false,
    val startupAnim: Boolean = true,
    val startupSound: Boolean = true,
    val fullscreen: Boolean = true,
    val odoBaseKm: Double? = null,
    val odoMeters: Double = 0.0,
    val serviceKm: Double? = null,
    val lastLat: Double? = null,
    val lastLon: Double? = null,
)

private val Context.store by preferencesDataStore("launcher")
private val FAVORITES = stringSetPreferencesKey("favorites")
private val CLOCK24 = booleanPreferencesKey("clock24")
private val TRIP_METERS = doublePreferencesKey("trip_meters")
private val TRIP_MS = longPreferencesKey("trip_ms")
private val OBD_ADDRESS = stringPreferencesKey("obd_address")
private val THEME = stringPreferencesKey("theme")
private val MODE = stringPreferencesKey("mode")
private val WALLPAPER = booleanPreferencesKey("wallpaper")
private val STARTUP_ANIM = booleanPreferencesKey("startup_anim")
private val STARTUP_SOUND = booleanPreferencesKey("startup_sound")
private val FULLSCREEN = booleanPreferencesKey("fullscreen")
private val ODO_BASE_KM = doublePreferencesKey("odo_base_km")
private val ODO_METERS = doublePreferencesKey("odo_meters")
private val LAST_LAT = doublePreferencesKey("last_lat")
private val LAST_LON = doublePreferencesKey("last_lon")
private val SERVICE_KM = doublePreferencesKey("service_km")
private val TRIP_MAX = floatPreferencesKey("trip_max_mps")
private inline fun <reified T : Enum<T>> Preferences.enum(key: Preferences.Key<String>, default: T): T =
    enumValues<T>().firstOrNull { it.name == this[key] } ?: default
private fun slotKey(i: Int) = stringPreferencesKey("shortcut_$i")

class Prefs(private val context: Context) {
    val settings = context.store.data.map { p: Preferences ->
        LauncherSettings(
            shortcuts = List(SLOT_COUNT) { p[slotKey(it)] },
            favorites = p[FAVORITES] ?: emptySet(),
            clock24 = p[CLOCK24] ?: true,
            theme = p.enum(THEME, LauncherTheme.MOTORSPORT),
            obdAddress = p[OBD_ADDRESS],
            trip = TripState(p[TRIP_METERS] ?: 0.0, p[TRIP_MS] ?: 0L, p[TRIP_MAX] ?: 0f),
            mode = p.enum(MODE, ThemeMode.AUTO),
            wallpaper = p[WALLPAPER] ?: false,
            startupAnim = p[STARTUP_ANIM] ?: true,
            startupSound = p[STARTUP_SOUND] ?: true,
            fullscreen = p[FULLSCREEN] ?: true,
            odoBaseKm = p[ODO_BASE_KM],
            odoMeters = p[ODO_METERS] ?: 0.0,
            serviceKm = p[SERVICE_KM],
            lastLat = p[LAST_LAT],
            lastLon = p[LAST_LON],
        )
    }

    suspend fun setShortcut(slot: Int, packageName: String?) = context.store.edit {
        if (packageName == null) it.remove(slotKey(slot)) else it[slotKey(slot)] = packageName
    }

    suspend fun toggleFavorite(packageName: String) = context.store.edit {
        val cur = it[FAVORITES] ?: emptySet()
        it[FAVORITES] = if (packageName in cur) cur - packageName else cur + packageName
    }

    suspend fun setClock24(value: Boolean) = context.store.edit { it[CLOCK24] = value }
    suspend fun setObdAddress(value: String?) = context.store.edit {
        if (value == null) it.remove(OBD_ADDRESS) else it[OBD_ADDRESS] = value
    }
    suspend fun setTrip(value: TripState) = context.store.edit {
        it[TRIP_METERS] = value.meters
        it[TRIP_MS] = value.movingMs
        it[TRIP_MAX] = value.maxMps
    }
    suspend fun setTheme(value: LauncherTheme) = context.store.edit { it[THEME] = value.name }
    suspend fun setMode(value: ThemeMode) = context.store.edit { it[MODE] = value.name }
    suspend fun setWallpaper(value: Boolean) = context.store.edit { it[WALLPAPER] = value }
    suspend fun setStartupAnim(value: Boolean) = context.store.edit { it[STARTUP_ANIM] = value }
    suspend fun setStartupSound(value: Boolean) = context.store.edit { it[STARTUP_SOUND] = value }
    suspend fun setFullscreen(value: Boolean) = context.store.edit { it[FULLSCREEN] = value }
    /** Starting odometer typed by the user; distance driven restarts from zero. */
    suspend fun setOdometer(km: Double) = context.store.edit {
        it[ODO_BASE_KM] = km
        it[ODO_METERS] = 0.0
        // A corrected (lower) odometer would make the old service point look like it is in the future.
        if (km < (it[SERVICE_KM] ?: 0.0)) it.remove(SERVICE_KM)
    }
    suspend fun setLastPosition(lat: Double, lon: Double) = context.store.edit { it[LAST_LAT] = lat; it[LAST_LON] = lon }
    suspend fun setServiceKm(km: Double) = context.store.edit { it[SERVICE_KM] = km }
    suspend fun setOdoMeters(value: Double) = context.store.edit { it[ODO_METERS] = value }
}
