package com.ordelan.e39launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class TripTest {
    @Test
    fun odometerNeedsABaseThenAddsDrivenDistance() {
        assertEquals(null, odometerKm(null, 5000.0))
        assertEquals(123_005.0, odometerKm(123_000.0, 5000.0)!!, 0.001)
    }

    private fun fix(lat: Double, t: Long, speed: Float = 20f, acc: Float = 5f) = Fix(lat, 0.0, speed, t, acc)

    @Test
    fun oneDegreeOfLatitudeIsAbout111Km() = assertEquals(111_195.0, distanceM(fix(0.0, 0), fix(1.0, 0)), 100.0)

    @Test
    fun movingFixesAddDistanceAndTime() {
        // 0.0001 deg ~ 11.1 m in 1 s at 20 m/s is plausible
        val t = advance(TripState(), fix(0.0, 0), fix(0.0001, 1000))
        assertEquals(11.1, t.meters, 0.1)
        assertEquals(1000L, t.movingMs)
    }

    @Test
    fun stationaryDriftBadAccuracyGapsAndJumpsAreIgnored() {
        val start = TripState(100.0, 5000)
        assertEquals(start, advance(start, fix(0.0, 0), fix(0.0001, 1000, speed = 0.3f))) // standing still
        assertEquals(start, advance(start, fix(0.0, 0), fix(0.0001, 1000, acc = 80f)))    // poor accuracy
        assertEquals(start, advance(start, fix(0.0, 0), fix(0.0001, 30_000)))             // listener was off
        assertEquals(start, advance(start, fix(0.0, 0), fix(0.01, 1000)))                 // 1.1 km in 1 s
        assertEquals(start, advance(start, null, fix(0.0001, 1000)))                      // first fix
    }

    @Test
    fun formatsKilometersAndHoursMinutes() {
        assertEquals("12.3 km  1:05", tripText(TripState(12_345.0, 65 * 60_000L)))
        assertEquals("0.0 km  0:00", tripText(TripState()))
    }
}
