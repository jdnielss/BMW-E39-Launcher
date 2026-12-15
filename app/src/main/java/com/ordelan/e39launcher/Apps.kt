package com.ordelan.e39launcher

import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

data class AppEntry(val packageName: String, val label: String, val icon: ImageBitmap? = null)

fun loadApps(pm: PackageManager, self: String): List<AppEntry> =
    pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .filter { it.activityInfo.packageName != self }
        .map { AppEntry(it.activityInfo.packageName, it.loadLabel(pm).toString(), it.loadIcon(pm).toBitmap(96, 96).asImageBitmap()) }
        .distinctBy { it.packageName }

val NAV_APPS = listOf("com.google.android.apps.maps", "com.waze")

/** MAPS slot fallback when the user has not picked a navigation app. */
fun defaultNavApp(apps: List<AppEntry>): String? =
    NAV_APPS.firstOrNull { nav -> apps.any { it.packageName == nav } }

/** Filter by label, favorites first, then alphabetical. */
fun visibleApps(apps: List<AppEntry>, query: String, favorites: Set<String>): List<AppEntry> =
    apps.filter { it.label.contains(query.trim(), ignoreCase = true) }
        .sortedWith(compareByDescending<AppEntry> { it.packageName in favorites }.thenBy { it.label.lowercase() })
