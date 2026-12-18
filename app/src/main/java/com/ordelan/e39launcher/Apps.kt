package com.ordelan.e39launcher

import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

data class AppEntry(val packageName: String, val label: String, val icon: ImageBitmap? = null)

private fun launcherActivities(pm: PackageManager, self: String) =
    pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .filter { it.activityInfo.packageName != self }

/** Cheap fingerprint of what [loadApps] would return: lets the caller skip the slow icon work when nothing was installed or removed. */
fun launcherPackages(pm: PackageManager, self: String): List<String> =
    launcherActivities(pm, self).map { it.activityInfo.packageName }.distinct().sorted()

fun loadApps(pm: PackageManager, self: String): List<AppEntry> =
    launcherActivities(pm, self)
        .map { AppEntry(it.activityInfo.packageName, it.loadLabel(pm).toString(), it.loadIcon(pm).toBitmap(96, 96).asImageBitmap()) }
        .distinctBy { it.packageName }

/**
 * Per-slot fallbacks (MAPS, PHONE, RADIO, CARPLAY), first installed wins. The vendor names are the
 * ZQ9109S head unit's own apps (android.car.app.* by Ziqi, zlink for CarPlay), found with the Diagnostics screen.
 */
val DEFAULT_SLOT_APPS = listOf(
    listOf("com.google.android.apps.maps", "com.waze"),
    listOf("android.car.app.bt"),
    listOf("android.car.app.radio"),
    listOf("com.zjinnova.zlink"),
)

/** The app a slot opens when the user has not assigned one. */
fun defaultSlotApp(slot: Int, apps: List<AppEntry>): String? =
    DEFAULT_SLOT_APPS.getOrNull(slot)?.firstOrNull { candidate -> apps.any { it.packageName == candidate } }

/** Filter by label, favorites first, then alphabetical. */
fun visibleApps(apps: List<AppEntry>, query: String, favorites: Set<String>): List<AppEntry> =
    apps.filter { it.label.contains(query.trim(), ignoreCase = true) }
        .sortedWith(compareByDescending<AppEntry> { it.packageName in favorites }.thenBy { it.label.lowercase() })
