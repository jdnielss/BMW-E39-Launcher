package com.ordelan.e39launcher

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** Slot indices match [SLOT_LABELS]: MAPS, PHONE, RADIO, CARPLAY. */
@Composable
fun SlotIcon(slot: Int, modifier: Modifier = Modifier.size(32.dp)) {
    val c = Pal.accent
    when (slot) {
        0 -> Icon(Icons.Default.Place, null, modifier, tint = c)
        1 -> Icon(Icons.Default.Phone, null, modifier, tint = c)
        2 -> Canvas(modifier) { radio(c) }
        else -> Canvas(modifier) { car(c) }
    }
}

@Composable
fun AppsIcon(modifier: Modifier = Modifier.size(32.dp)) {
    val c = Pal.accent
    Canvas(modifier) {
        val u = size.width / 28f
        for (x in 0..2) for (y in 0..2) drawCircle(c, 2.2f * u, Offset((6f + x * 8f) * u, (6f + y * 8f) * u))
    }
}

/** Shows the assigned app's own icon, or the slot's placeholder icon (dimmed) when nothing is assigned. */
@Composable
fun ShortcutIcon(slot: Int, app: AppEntry?) {
    val icon = app?.icon
    if (icon != null) Image(icon, null, Modifier.size(40.dp)) else SlotIcon(slot, Modifier.size(32.dp).alpha(0.55f))
}

private fun DrawScope.radio(c: Color) {
    val u = size.width / 28f
    val s = Stroke(2f * u, cap = StrokeCap.Round)
    drawRoundRect(c, Offset(2f * u, 9f * u), Size(24f * u, 16f * u), CornerRadius(3f * u), style = s)
    drawLine(c, Offset(8f * u, 9f * u), Offset(20f * u, 3f * u), 2f * u, StrokeCap.Round)
    drawCircle(c, 3.5f * u, Offset(9f * u, 17f * u), style = s)
    drawLine(c, Offset(16f * u, 14.5f * u), Offset(22f * u, 14.5f * u), 2f * u, StrokeCap.Round)
    drawLine(c, Offset(16f * u, 19.5f * u), Offset(22f * u, 19.5f * u), 2f * u, StrokeCap.Round)
}

private fun DrawScope.car(c: Color) {
    val u = size.width / 28f
    val s = Stroke(2f * u, cap = StrokeCap.Round)
    val roof = Path().apply {
        moveTo(6f * u, 13f * u); lineTo(10f * u, 6f * u); lineTo(18f * u, 6f * u); lineTo(22f * u, 13f * u)
    }
    drawPath(roof, c, style = s)
    drawRoundRect(c, Offset(2f * u, 13f * u), Size(24f * u, 8f * u), CornerRadius(3f * u), style = s)
    drawCircle(c, 3f * u, Offset(8f * u, 22f * u), style = s)
    drawCircle(c, 3f * u, Offset(20f * u, 22f * u), style = s)
}
