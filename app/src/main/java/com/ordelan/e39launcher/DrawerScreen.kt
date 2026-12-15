package com.ordelan.e39launcher

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** [pickSlot] != null: tapping an app assigns it to that dashboard slot instead of launching it. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun DrawerScreen(
    apps: List<AppEntry>,
    favorites: Set<String>,
    pickSlot: Int?,
    onTap: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(Pal.background).safeDrawingPadding().padding(12.dp), Arrangement.spacedBy(8.dp)) {
        Text(
            if (pickSlot != null) "Pick app for ${SLOT_LABELS[pickSlot]}" else "APPS · hold to favorite",
            color = Pal.accent, fontSize = 18.sp,
        )
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Search") })
        LazyVerticalGrid(GridCells.Adaptive(110.dp), Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(visibleApps(apps, query, favorites), key = { it.packageName }) { app ->
                Column(
                    Modifier.clip(CardShape).combinedClickable(
                        onClick = { onTap(app.packageName) },
                        onLongClick = { onToggleFavorite(app.packageName) },
                    ).padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    app.icon?.let { Image(it, null, Modifier.size(48.dp)) }
                    Text((if (app.packageName in favorites) "★ " else "") + app.label, color = Pal.text, fontSize = 12.sp, maxLines = 1)
                }
            }
        }
    }
}
