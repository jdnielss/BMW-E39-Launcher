package com.ordelan.e39launcher

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarLogicTest {
    private fun jakartaUp(utc: String) = sunUp(-6.2, 106.8, Instant.parse(utc).toEpochMilli())

    @Test
    fun sunUpFollowsSunriseAndSunsetInJakartaInDecember() { // UTC+7
        assertEquals(listOf(false, true, true, false), listOf(
            jakartaUp("2026-12-14T22:30:00Z"), // 05:30 local
            jakartaUp("2026-12-14T23:30:00Z"), // 06:30 local, crosses the UTC date line
            jakartaUp("2026-12-15T10:30:00Z"), // 17:30 local
            jakartaUp("2026-12-15T11:30:00Z"), // 18:30 local
        ))
    }

    @Test
    fun polarDayAndNight() {
        assertTrue(sunUp(69.6, 19.0, Instant.parse("2026-06-21T22:00:00Z").toEpochMilli())) // midnight sun
        assertEquals(false, sunUp(69.6, 19.0, Instant.parse("2026-12-21T11:00:00Z").toEpochMilli())) // polar night at noon
    }

    @Test
    fun autoModeUsesSunWhenKnownElseClock() {
        assertEquals(false, isNight(ThemeMode.AUTO, 3, sunUp = true))
        assertEquals(true, isNight(ThemeMode.AUTO, 12, sunUp = false))
        assertEquals(true, isNight(ThemeMode.AUTO, 3)) // no fix yet
    }

    @Test
    fun alertsOnOverheatAndLowBatteryButNotOnMissingData() {
        assertTrue(coolantAlert(VehicleTelemetry(coolantTemperature = 108f)))
        assertEquals(false, coolantAlert(VehicleTelemetry(coolantTemperature = 95f)))
        assertEquals(false, coolantAlert(VehicleTelemetry()))
        assertTrue(batteryAlert(VehicleTelemetry(batteryVoltage = 11.5f)))
        assertEquals(false, batteryAlert(VehicleTelemetry(batteryVoltage = 13.8f)))
        assertEquals(false, batteryAlert(VehicleTelemetry()))
    }

    @Test
    fun oilRemainingCountsFrom5000AndGoesNegativeWhenOverdue() {
        assertNull(oilRemainingKm(120_000.0, null))
        assertNull(oilRemainingKm(null, 120_000.0))
        assertEquals(3_500.0, oilRemainingKm(121_500.0, 120_000.0)!!, 0.001)
        assertEquals(-200.0, oilRemainingKm(125_200.0, 120_000.0)!!, 0.001)
    }

    @Test
    fun obdSpeedFallbackIntegratesAndIgnoresStopsAndGaps() {
        val t = advanceBySpeed(TripState(), 72f, 1000) // 20 m/s for 1 s
        assertEquals(20.0, t.meters, 0.01)
        assertEquals(20f, t.maxMps, 0.01f)
        assertEquals(t, advanceBySpeed(t, 2f, 1000))   // standing
        assertEquals(t, advanceBySpeed(t, 72f, 5000))  // link dropped
    }

    @Test
    fun averageSpeedNeedsTenSecondsOfDriving() {
        assertNull(avgKmh(TripState(100.0, 5_000)))
        assertEquals(36f, avgKmh(TripState(1000.0, 100_000))!!, 0.01f)
    }

    @Test
    fun obdFallbackOnlyAfterThreeSecondsWithoutGps() {
        assertEquals(false, obdFallbackDue(10_000, 8_000))
        assertEquals(true, obdFallbackDue(10_000, 7_000))
    }

    @Test
    fun gpsSpeedGlitchDoesNotBecomeTheMaximum() {
        val a = Fix(0.0, 0.0, 20f, 0)
        val b = Fix(0.0002, 0.0, 120f, 1000) // 120 m/s is above 300 km/h
        assertEquals(0f, advance(TripState(), a, b).maxMps, 0f)
        assertEquals(20f, advance(TripState(), a, Fix(0.0002, 0.0, 20f, 1000)).maxMps, 0f)
    }
}
