package com.ordelan.e39launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeAppsTest {
    @Test
    fun excludesSelfAndSystemPlaceholders() {
        val oem = HomeApp("com.oem.launcher", ".Home", "OEM", 0)
        val all = listOf(
            oem,
            HomeApp("com.ordelan.e39launcher", ".MainActivity", "E39", 0),
            HomeApp("com.android.settings", ".FallbackHome", "Settings", -1000),
        )
        assertEquals(listOf(oem), otherHomeApps(all, "com.ordelan.e39launcher"))
    }
}
