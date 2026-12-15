package com.ordelan.e39launcher

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class LauncherTheme(val label: String) { OEM_AMBER("OEM Amber"), MOTORSPORT("Motorsport"), MONOCHROME("Monochrome") }
enum class ThemeMode(val label: String) { AUTO("Auto (sunrise/sunset)"), SYSTEM("System (Android day/night)"), DAY("Day"), NIGHT("Night") }

class Palette(val accent: Color, val background: Color, val surface: Color, val text: Color, val onAccent: Color, val night: Boolean)

val CardShape = RoundedCornerShape(6.dp)

/** Auto follows sunrise/sunset at the last GPS position (06:00-18:00 until the first fix). System follows Android's day/night flag, which a head unit may drive from the headlight signal. */
fun isNight(mode: ThemeMode, hour: Int, systemDark: Boolean = false, sunUp: Boolean? = null): Boolean = when (mode) {
    ThemeMode.NIGHT -> true
    ThemeMode.DAY -> false
    ThemeMode.AUTO -> if (sunUp != null) !sunUp else hour < 6 || hour >= 18 // no GPS fix yet: fixed hours
    ThemeMode.SYSTEM -> systemDark
}

fun palette(theme: LauncherTheme, night: Boolean): Palette {
    val accent = when (theme) {
        LauncherTheme.OEM_AMBER -> if (night) 0xFFE39A51 else 0xFFA8590F
        LauncherTheme.MOTORSPORT -> if (night) 0xFF81C4FF else 0xFF0066B1
        LauncherTheme.MONOCHROME -> if (night) 0xFFD0D0D0 else 0xFF303030
    }
    return if (night) Palette(Color(accent), Color(0xFF101010), Color(0xFF202020), Color(0xFFEEEEEE), Color(0xFF101010), true)
    else Palette(Color(accent), Color(0xFFF2F2F2), Color(0xFFFFFFFF), Color(0xFF141414), Color.White, false)
}

private val LocalPalette = staticCompositionLocalOf { palette(LauncherTheme.MOTORSPORT, true) }

/** Compose-scoped accessors for the current palette. */
object Pal {
    val accent @Composable get() = LocalPalette.current.accent
    val background @Composable get() = LocalPalette.current.background
    val surface @Composable get() = LocalPalette.current.surface
    val text @Composable get() = LocalPalette.current.text
}

@Composable
fun E39Theme(palette: Palette, content: @Composable () -> Unit) = CompositionLocalProvider(LocalPalette provides palette) {
    val scheme = if (palette.night) darkColorScheme() else lightColorScheme()
    MaterialTheme(
        colorScheme = scheme.copy(
            primary = palette.accent, onPrimary = palette.onAccent, background = palette.background, onBackground = palette.text,
            surface = palette.surface, onSurface = palette.text, surfaceVariant = palette.surface,
        ),
        content = content,
    )
}
