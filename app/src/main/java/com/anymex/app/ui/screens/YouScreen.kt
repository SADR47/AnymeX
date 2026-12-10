package com.anymex.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anymex.app.AnymeXApp
import com.anymex.app.data.MediaType
import com.anymex.app.data.Progress
import com.anymex.app.data.remote.Me
import com.anymex.app.ui.Cover
import com.anymex.app.ui.HeaderBand
import com.anymex.app.ui.SectionLabel
import java.util.Locale

@Composable
fun YouScreen(app: AnymeXApp, onOpen: (MediaType, Long) -> Unit, onSettings: () -> Unit) {
    val library = app.library
    var me by remember { mutableStateOf<Me?>(library.cachedProfile()) }
    LaunchedEffect(Unit) { runCatching { library.profile() }.getOrNull()?.let { me = it } }
    val all by remember { library.all() }.collectAsStateWithLifecycle(emptyList())

    val topRated = remember(all) { all.filter { it.status == "completed" && it.score > 0 }.sortedByDescending { it.score }.take(12) }
    val finishedYear = remember(all) { Progress.finishedThisYear(all) }
    val inProgress = all.count { it.status == "watching" || it.status == "reading" }
    val stats = me?.stats

    Column(Modifier.fillMaxSize()) {
        HeaderBand {
            Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 18.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Cover(me?.picture, Modifier.size(56.dp), CircleShape)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(me?.name ?: "You", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    me?.joinedAt?.take(4)?.let {
                        Text("On MyAnimeList since $it", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, contentDescription = "Settings") }
            }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(stats?.episodes?.toString() ?: "–", "episodes", Modifier.weight(1f))
                    StatTile(stats?.days?.let { String.format(Locale.US, "%.1f", it) } ?: "–", "days", Modifier.weight(1f))
                    StatTile(stats?.meanScore?.takeIf { it > 0 }?.let { String.format(Locale.US, "%.2f", it) } ?: "–", "mean score", Modifier.weight(1f))
                }
            }
            item {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    SectionLabel("This year")
                    Text(
                        "$finishedYear finished · $inProgress in progress",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            if (topRated.isNotEmpty()) {
                item { Column(Modifier.padding(horizontal = 20.dp)) { SectionLabel("Your top rated") } }
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(topRated, key = { it.type + it.malId }) { e ->
                            Column(Modifier.width(100.dp).clickable { onOpen(MediaType.valueOf(e.type), e.malId) }) {
                                Cover(e.cover, Modifier.fillMaxWidth().height(142.dp))
                                Spacer(Modifier.height(6.dp))
                                Text(e.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("★ ${e.score}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

