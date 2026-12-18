package com.ordelan.e39launcher

import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class Fix(val lat: Double, val lon: Double, val speedMps: Float, val timeMs: Long, val accuracyM: Float = 0f)

/** Distance and driving time of the current trip. Stationary time is not counted. */
data class TripState(val meters: Double = 0.0, val movingMs: Long = 0, val maxMps: Float = 0f)

private const val MAX_GAP_MS = 10_000L // longer gaps mean the listener was off (parked, tunnel): don't bridge them
private const val MAX_ACCURACY_M = 50f
private const val MAX_PLAUSIBLE_MPS = 84f // ~300 km/h: faster readings are GPS glitches and must not become the trip maximum
private const val MOVING_MPS = 1f // below ~3.6 km/h the position is mostly GPS drift

fun distanceM(a: Fix, b: Fix): Double {
    val r = 6_371_000.0
    val dLat = Math.toRadians(b.lat - a.lat)
    val dLon = Math.toRadians(b.lon - a.lon)
    val h = sin(dLat / 2) * sin(dLat / 2) + cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2) * sin(dLon / 2)
    return 2 * r * atan2(sqrt(h), sqrt(1 - h))
}

fun advance(state: TripState, prev: Fix?, cur: Fix): TripState {
    if (prev == null) return state
    val dt = cur.timeMs - prev.timeMs
    if (dt <= 0 || dt > MAX_GAP_MS || cur.accuracyM > MAX_ACCURACY_M || cur.speedMps < MOVING_MPS) return state
    val d = distanceM(prev, cur)
    if (d > cur.speedMps * dt / 1000.0 * 3 + 30) return state // implausible jump for the reported speed
    return TripState(state.meters + d, state.movingMs + dt, maxOf(state.maxMps, cur.speedMps.takeIf { it < MAX_PLAUSIBLE_MPS } ?: 0f))
}

/** Estimated odometer: the value the user entered plus GPS distance driven since. Null until the user sets a starting value. */
fun odometerKm(baseKm: Double?, drivenMeters: Double): Double? = baseKm?.plus(drivenMeters / 1000)

fun tripText(t: TripState): String {
    val minutes = t.movingMs / 60_000
    return "%.1f km  %d:%02d".format(Locale.ROOT, t.meters / 1000, minutes / 60, minutes % 60)
}

private const val MAX_OBD_DT_MS = 2_000L // OBD polls are ~1 s apart; a longer gap means the link dropped

/** Fallback when GPS has no fix: integrate the OBD speed instead. Same stationary cutoff as GPS. */
fun advanceBySpeed(state: TripState, speedKmh: Float, dtMs: Long): TripState {
    val mps = speedKmh / 3.6f
    if (dtMs <= 0 || dtMs > MAX_OBD_DT_MS || mps < MOVING_MPS) return state
    return TripState(state.meters + mps * dtMs / 1000.0, state.movingMs + dtMs, maxOf(state.maxMps, mps))
}

fun avgKmh(t: TripState): Float? = if (t.movingMs < 10_000) null else (t.meters / (t.movingMs / 1000.0) * 3.6).toFloat()

const val OIL_INTERVAL_KM = 5000.0

/** Km left until the next oil change, negative when overdue; null until both the odometer and the last service are known. */
fun oilRemainingKm(odometerKm: Double?, lastServiceKm: Double?): Double? =
    if (odometerKm == null || lastServiceKm == null) null else OIL_INTERVAL_KM - (odometerKm - lastServiceKm)

/** OBD speed counts only when GPS has had no fix for 3 s. */
fun obdFallbackDue(nowMs: Long, lastFixMs: Long) = nowMs - lastFixMs >= 3_000
