package com.ordelan.e39launcher

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.time.Instant

data class PkgInfo(
    val packageName: String,
    val label: String,
    val system: Boolean,
    val version: String?,
    val launchable: Boolean,
    val exportedActivities: List<String> = emptyList(),
)

private val STOCK_PREFIXES = listOf("android", "com.android.", "com.google.", "org.chromium.", "com.qti.", "com.qualcomm.")
private val CAR_WORDS = Regex(
    "radio|bluetooth|carplay|carlink|zlink|hicar|androidauto|mcu|canbus|dsp|avm|backcar|reverse|steer|swc|factory|mediatek|" +
        "syu|txz|hct|nwd|mtcd|\\bfm\\b|\\bbt\\b|\\bcan\\b|\\bcar\\b",
)

/** A system app outside stock Android/Google: the usual home of head-unit radio, BT and MCU code. */
fun isVendorSystemApp(p: PkgInfo): Boolean =
    p.system && STOCK_PREFIXES.none { p.packageName == it || p.packageName.startsWith(it) }

fun isCarKeywordMatch(p: PkgInfo): Boolean = CAR_WORDS.containsMatchIn("${p.packageName} ${p.label}".lowercase())

/** Packages whose exported activities are worth listing (keeps the report readable). */
fun isInteresting(p: PkgInfo): Boolean = isVendorSystemApp(p) || isCarKeywordMatch(p) || !p.system

fun buildReport(device: String, packages: List<PkgInfo>, homes: List<HomeApp>): String = buildString {
    fun line(p: PkgInfo) = "${p.packageName} | ${p.label} | ${if (p.system) "system" else "user"} | ${p.version ?: "?"}" +
        if (p.launchable) " | launchable" else ""
    fun withActivities(p: PkgInfo) {
        appendLine(line(p))
        p.exportedActivities.forEach { appendLine("    exported: $it") }
    }
    appendLine("E39 LAUNCHER DIAGNOSTICS")
    appendLine("Generated: ${Instant.now()}")
    appendLine()
    appendLine("== DEVICE ==")
    appendLine(device)
    appendLine()
    appendLine("== HOME HANDLERS ==")
    homes.forEach { appendLine("${it.packageName}/${it.activityName} | ${it.label} | priority ${it.priority}") }
    appendLine()
    val sorted = packages.sortedBy { it.packageName }
    appendLine("== VENDOR SYSTEM APPS (system, not stock Android/Google) ==")
    sorted.filter(::isVendorSystemApp).forEach(::withActivities)
    appendLine()
    appendLine("== CAR/RADIO/BLUETOOTH KEYWORD MATCHES ==")
    sorted.filter { isCarKeywordMatch(it) && !isVendorSystemApp(it) }.forEach(::withActivities)
    appendLine()
    appendLine("== USER-INSTALLED APPS ==")
    sorted.filter { !it.system }.forEach(::withActivities)
    appendLine()
    appendLine("== ALL PACKAGES (${packages.size}) ==")
    sorted.forEach { appendLine(line(it)) }
}

fun deviceInfo(context: Context): String {
    val m = context.resources.displayMetrics
    val pm = context.packageManager
    val features = listOf(
        "bluetooth", "bluetooth_le", "location.gps", "usb.host", "camera", "wifi", "telephony",
    ).joinToString { "$it=${pm.hasSystemFeature("android.hardware.$it")}" }
    return """
        Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}), patch ${Build.VERSION.SECURITY_PATCH}
        ${Build.MANUFACTURER} / ${Build.BRAND} / ${Build.MODEL} / ${Build.DEVICE} / ${Build.PRODUCT}
        Board ${Build.BOARD}, hardware ${Build.HARDWARE}, type ${Build.TYPE}, tags ${Build.TAGS}
        Fingerprint ${Build.FINGERPRINT}
        ABI ${Build.SUPPORTED_ABIS.joinToString()}
        Display ${m.widthPixels}x${m.heightPixels} px, ${m.densityDpi} dpi
        Features: $features
        System night mode: ${(context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES}
    """.trimIndent()
}

/** Reads every installed package. Needs QUERY_ALL_PACKAGES to see more than the apps we declared. */
fun collectPackages(context: Context): List<PkgInfo> {
    val pm = context.packageManager
    val launchable = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .map { it.activityInfo.packageName }.toSet()
    @Suppress("DEPRECATION")
    val apps = pm.getInstalledApplications(0)
    return apps.map { app ->
        val base = PkgInfo(
            packageName = app.packageName,
            label = app.loadLabel(pm).toString(),
            system = app.flags and ApplicationInfo.FLAG_SYSTEM != 0,
            version = null,
            launchable = app.packageName in launchable,
        )
        // Per-package lookup: one big GET_ACTIVITIES call for everything can exceed the binder size limit.
        if (!isInteresting(base)) return@map base
        try {
            @Suppress("DEPRECATION")
            val info = pm.getPackageInfo(app.packageName, PackageManager.GET_ACTIVITIES)
            base.copy(
                version = info.versionName,
                exportedActivities = info.activities.orEmpty().filter { it.exported }.map { it.name }.take(40),
            )
        } catch (e: Exception) { // package removed meanwhile, or a vendor ROM refusing the query
            base
        }
    }
}

/** Saves to the app folder and, on Android 10+, to the public Downloads folder. Returns a message for the screen. */
fun saveReport(context: Context, text: String): String {
    val name = "e39-diagnostics.txt"
    val saved = mutableListOf<String>()
    try {
        val dir = context.getExternalFilesDir(null)
        if (dir != null) {
            File(dir, name).writeText(text)
            saved += "${dir.absolutePath}/$name"
        }
    } catch (e: Exception) {
        saved += "app folder failed (${e.javaClass.simpleName})"
    }
    if (Build.VERSION.SDK_INT >= 29) {
        try {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            // Replace our own earlier report instead of piling up "e39-diagnostics (1).txt" copies.
            context.contentResolver.delete(MediaStore.Downloads.EXTERNAL_CONTENT_URI, "${MediaStore.Downloads.DISPLAY_NAME}=?", arrayOf(name))
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                saved += "Downloads/$name"
            }
        } catch (e: Exception) {
            saved += "Downloads failed (${e.javaClass.simpleName})"
        }
    }
    return "Saved: " + saved.joinToString("; ")
}
