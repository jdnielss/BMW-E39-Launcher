package com.ordelan.e39launcher

import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** True while the sun is above the horizon at [lat]/[lon] (NOAA approximation, about a minute accurate). */
fun sunUp(lat: Double, lon: Double, epochMs: Long): Boolean {
    val t = Instant.ofEpochMilli(epochMs).atZone(ZoneOffset.UTC)
    val g = 2 * Math.PI / 365 * (t.dayOfYear - 1 + (t.hour - 12) / 24.0)
    val eqTime = 229.18 * (0.000075 + 0.001868 * cos(g) - 0.032077 * sin(g) - 0.014615 * cos(2 * g) - 0.040849 * sin(2 * g))
    val decl = 0.006918 - 0.399912 * cos(g) + 0.070257 * sin(g) - 0.006758 * cos(2 * g) + 0.000907 * sin(2 * g) -
        0.002697 * cos(3 * g) + 0.00148 * sin(3 * g)
    val latR = Math.toRadians(lat)
    val cosH = (cos(Math.toRadians(90.833)) / (cos(latR) * cos(decl))) - tan(latR) * tan(decl)
    if (cosH > 1) return false // polar night
    if (cosH < -1) return true // midnight sun
    val halfDayMin = Math.toDegrees(acos(cosH)) * 4
    val noon = 720 - 4 * lon - eqTime
    val day = 1440.0
    val rise = ((noon - halfDayMin) % day + day) % day
    val set = ((noon + halfDayMin) % day + day) % day
    val m = t.hour * 60.0 + t.minute + t.second / 60.0
    return if (rise <= set) m in rise..set else m >= rise || m <= set
}
