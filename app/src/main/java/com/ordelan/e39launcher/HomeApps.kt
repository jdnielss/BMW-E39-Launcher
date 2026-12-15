package com.ordelan.e39launcher

data class HomeApp(val packageName: String, val activityName: String, val label: String, val priority: Int)

// Negative priority marks system placeholders (Settings' FallbackHome), which show a blank screen.
fun otherHomeApps(all: List<HomeApp>, self: String): List<HomeApp> =
    all.filter { it.packageName != self && it.priority >= 0 }
