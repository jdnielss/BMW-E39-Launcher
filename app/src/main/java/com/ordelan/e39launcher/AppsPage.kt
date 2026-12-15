package com.ordelan.e39launcher

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

const val APPS_PER_PAGE = 10 // 5 columns x 2 rows
private const val APP_COLUMNS = 5

fun appPageCount(appCount: Int) = maxOf(1, (appCount + APPS_PER_PAGE - 1) / APPS_PER_PAGE)

/** One home page of apps, CarPlay style: bare icons on the dark background, 5 columns x 2 rows. Tap launches, hold toggles favorite (favorites sort first). */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun AppsPage(settings: LauncherSettings, pageApps: List<AppEntry>, onLaunch: (String) -> Unit, onToggleFavorite: (String) -> Unit) {
    Column(
        Modifier.fillMaxSize().mBackground(settings)
            .safeDrawingPadding().padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 32.dp), // bottom room for the page dots
        Arrangement.spacedBy(8.dp),
    ) {
        pageApps.chunked(APP_COLUMNS).let { rows -> rows + List(2 - rows.size) { emptyList() } }.forEach { row ->
            Row(Modifier.weight(1f).fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                repeat(APP_COLUMNS) { i ->
                    val app = row.getOrNull(i)
                    if (app == null) Spacer(Modifier.weight(1f))
                    else Column(
                        Modifier.weight(1f).fillMaxSize().clip(CardShape)
                            .combinedClickable(onClick = { onLaunch(app.packageName) }, onLongClick = { onToggleFavorite(app.packageName) }),
                        Arrangement.Center, Alignment.CenterHorizontally,
                    ) {
                        app.icon?.let { Image(it, null, Modifier.size(76.dp).clip(RoundedCornerShape(18.dp))) }
                        Spacer(Modifier.height(8.dp))
                        Text(app.label, color = Pal.text, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
