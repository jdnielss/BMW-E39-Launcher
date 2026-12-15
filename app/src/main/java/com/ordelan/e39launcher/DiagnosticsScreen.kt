package com.ordelan.e39launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun DiagnosticsScreen(report: String?, status: String, onRefresh: () -> Unit, onSave: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Pal.background).safeDrawingPadding().padding(16.dp), Arrangement.spacedBy(8.dp)) {
        Text("DIAGNOSTICS", color = Pal.accent, style = MaterialTheme.typography.headlineSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onRefresh, Modifier.weight(1f).heightIn(min = 48.dp), shape = CardShape) { Text("Refresh") }
            Button(onSave, Modifier.weight(1f).heightIn(min = 48.dp), shape = CardShape, enabled = report != null) { Text("Save to file") }
        }
        if (status.isNotEmpty()) Text(status, color = Pal.text, fontSize = 13.sp)
        if (report == null) {
            Text("Reading installed apps…", color = Pal.text)
        } else {
            val lines = report.lines()
            LazyColumn(Modifier.weight(1f)) {
                items(lines) { Text(it, color = Pal.text, fontSize = 11.sp, fontFamily = FontFamily.Monospace) }
            }
        }
    }
}
