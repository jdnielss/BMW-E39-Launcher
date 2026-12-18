package com.ordelan.e39launcher

/** Null means "not available": the UI shows `--`, never a made-up value. */
data class VehicleTelemetry(
    val speedKmh: Float? = null,
    val rpm: Int? = null,
    val coolantTemperature: Float? = null,
    val batteryVoltage: Float? = null,
    val fuelLevel: Float? = null, // percent
    val oilTemperature: Float? = null,
)

const val COOLANT_ALERT_C = 105f
const val BATTERY_ALERT_V = 11.8f

fun coolantAlert(v: VehicleTelemetry) = (v.coolantTemperature ?: 0f) > COOLANT_ALERT_C
fun batteryAlert(v: VehicleTelemetry) = (v.batteryVoltage ?: BATTERY_ALERT_V) < BATTERY_ALERT_V
