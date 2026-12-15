package com.ordelan.e39launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class AppsTest {
    private val apps = listOf(AppEntry("p.waze", "Waze"), AppEntry("p.maps", "Maps"), AppEntry("p.radio", "Radio"))

    @Test
    fun sortsAlphabeticallyWithFavoritesFirst() {
        assertEquals(listOf("p.waze", "p.maps", "p.radio"), visibleApps(apps, "", setOf("p.waze")).map { it.packageName })
    }

    @Test
    fun searchIsCaseInsensitiveAndTrimmed() {
        assertEquals(listOf("p.maps"), visibleApps(apps, " MAP ", emptySet()).map { it.packageName })
    }
}

class NavAndGpsTest {
    @Test
    fun navSlotPrefersGoogleMapsThenWaze() {
        assertEquals("com.waze", defaultSlotApp(0, listOf(AppEntry("com.waze", "Waze"))))
        assertEquals("com.google.android.apps.maps", defaultSlotApp(0, listOf(AppEntry("com.waze", "Waze"), AppEntry("com.google.android.apps.maps", "Maps"))))
        assertEquals(null, defaultSlotApp(0, emptyList()))
    }

    @Test
    fun appPagesHoldTenAndAlwaysHaveAtLeastOne() {
        assertEquals(1, appPageCount(0))
        assertEquals(1, appPageCount(10))
        assertEquals(2, appPageCount(11))
        assertEquals(3, appPageCount(21))
    }

    @Test
    fun headUnitSlotsDefaultToVendorApps() {
        val installed = listOf("android.car.app.bt", "android.car.app.radio", "com.zjinnova.zlink").map { AppEntry(it, it) }
        assertEquals("android.car.app.bt", defaultSlotApp(1, installed))
        assertEquals("android.car.app.radio", defaultSlotApp(2, installed))
        assertEquals("com.zjinnova.zlink", defaultSlotApp(3, installed))
        assertEquals(null, defaultSlotApp(9, installed))
    }

    @Test
    fun convertsMetersPerSecondToKmh() = assertEquals(90f, toKmh(25f), 0.01f)
}

class ThemeTest {
    @Test
    fun autoModeSwitchesAtSixAndEighteen() {
        assertEquals(listOf(true, false, false, true), listOf(5, 6, 17, 18).map { isNight(ThemeMode.AUTO, it) })
    }

    @Test
    fun fixedModesIgnoreTheClock() {
        assertEquals(true, isNight(ThemeMode.SYSTEM, 12, systemDark = true))
        assertEquals(false, isNight(ThemeMode.SYSTEM, 3, systemDark = false))
        assertEquals(true, isNight(ThemeMode.NIGHT, 12))
        assertEquals(false, isNight(ThemeMode.DAY, 23))
    }
}
