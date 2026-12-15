package com.ordelan.e39launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsTest {
    private fun pkg(name: String, label: String = name, system: Boolean = true) = PkgInfo(name, label, system, "1.0", false)

    @Test
    fun vendorSystemAppsExcludeStockAndUserApps() {
        assertTrue(isVendorSystemApp(pkg("com.syu.radio")))
        assertFalse(isVendorSystemApp(pkg("com.android.settings")))
        assertFalse(isVendorSystemApp(pkg("com.google.android.gms")))
        assertFalse(isVendorSystemApp(pkg("android")))
        assertFalse(isVendorSystemApp(pkg("com.vendor.app", system = false)))
    }

    @Test
    fun keywordsFindRadioAndBluetoothButNotUnrelatedApps() {
        assertTrue(isCarKeywordMatch(pkg("com.foo.app", "FM Radio")))
        assertTrue(isCarKeywordMatch(pkg("com.zjinnova.zlink")))
        assertFalse(isCarKeywordMatch(pkg("com.android.calendar", "Calendar")))
    }

    @Test
    fun reportListsSectionsAndExportedActivities() {
        val radio = pkg("com.syu.radio", "Radio").copy(exportedActivities = listOf("com.syu.radio.Main"))
        val report = buildReport("DEVICE", listOf(pkg("com.android.settings"), radio), listOf(HomeApp("com.oem", ".Home", "OEM", 0)))
        assertTrue("== VENDOR SYSTEM APPS" in report)
        assertTrue("    exported: com.syu.radio.Main" in report)
        assertTrue("com.oem/.Home | OEM | priority 0" in report)
        assertEquals(1, Regex("== ALL PACKAGES \\(2\\)").findAll(report).count())
    }
}
