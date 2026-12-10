package com.anymex.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.anymex.app.AnymeXApp
import com.anymex.app.data.MediaType
import com.anymex.app.data.local.EntryEntity
import com.anymex.app.data.remote.Node
import com.anymex.app.data.unit
import com.anymex.app.ui.Cover
import com.anymex.app.ui.Dimens
import com.anymex.app.ui.ProgressBar
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailsScreen(app: AnymeXApp, type: MediaType, id: Long, onBack: () -> Unit, onEdit: () -> Unit) {
    val library = app.library
    val scope = rememberCoroutineScope()
    val entry by remember(type, id) { library.entry(type, id) }.collectAsStateWithLifecycle(null)
    var node by remember { mutableStateOf<Node?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(type, id) {
        try {
            node = library.details(type, id)
        } catch (_: IOException) {
            error = "Couldn't load details. Check your connection."
        }
    }

    val n = node
    val e = entry
    val title = n?.title ?: e?.title.orEmpty()
    val cover = n?.picture?.large ?: e?.cover ?: n?.cover
    val bg = MaterialTheme.colorScheme.background
    var recommending by remember { mutableStateOf(false) }
    if (recommending) RecommendDialog(app, title) { recommending = false }

    Column(
        Modifier.fillMaxSize().background(bg).verticalScroll(rememberScrollState()).navigationBarsPadding()
            .padding(bottom = 32.dp),
    ) {
        // 1 · Banner: blurred cover behind the cover, title and facts.
        Box(Modifier.fillMaxWidth()) {
            AsyncImage(
                cover, null, contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().blur(28.dp),
                alpha = 0.55f,
            )
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, bg))))
            Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
                Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp)) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Spacer(Modifier.weight(1f))
                    if (title.isNotBlank()) {
                        IconButton(onClick = { recommending = true }) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Recommend to a friend")
                        }
                    }
                }
                // 2 · Cover beside title and facts.
                Row(Modifier.padding(start = Dimens.screen, end = Dimens.screen, top = 4.dp, bottom = 8.dp)) {
                    Cover(cover, Modifier.width(118.dp).height(168.dp), shape = RoundedCornerShape(10.dp))
                    Column(Modifier.weight(1f).padding(start = 16.dp, top = 4.dp)) {
                        Text(
                            title,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 3, overflow = TextOverflow.Ellipsis,
                        )
                        n?.altTitles?.ja?.takeIf { it.isNotBlank() }?.let {
                            Text(
                                it, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        if (n != null) {
                            val total = n.total(type)
                            val facts = listOfNotNull(
                                n.meta().takeIf { it.isNotBlank() },
                                listOfNotNull(
                                    if (total > 0) "$total ${if (type == MediaType.Anime) "episodes" else "chapters"}" else null,
                                    n.statusLabel(),
                                ).joinToString(" · ").ifBlank { null },
                                n.creators(),
                            )
                            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                facts.forEach {
                                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        Column(Modifier.padding(horizontal = Dimens.screen), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // 4 · Genres.
            if (n != null && n.genres.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    n.genres.forEach { g ->
                        Text(
                            g.name, style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            // 3a · Ratings only: nothing to tap here.
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RatingTile("MAL score", n?.mean?.let { String.format(Locale.US, "%.2f", it) } ?: "–", n?.rank?.let { "#$it" }, false, Modifier.weight(1f))
                RatingTile("Your score", e?.score?.takeIf { it > 0 }?.toString() ?: "–", null, true, Modifier.weight(1f))
            }

            if (e != null) {
                // 3b · Progress with a quick +1.
                ProgressCard(e, type) { scope.launch { library.increment(type, id) } }
                // 3c · One Edit button.
                Row(
                    Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(50))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(50))
                        .clickable(onClick = onEdit),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Edit, null, modifier = Modifier.size(18.dp))
                    Text("  Edit", style = MaterialTheme.typography.labelLarge)
                }
            } else if (n != null) {
                Row(
                    Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable { library.add(type, n) },
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Add, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(
                        "  Add to list", style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            // 5 · Full synopsis.
            n?.synopsis?.takeIf { it.isNotBlank() }?.let {
                Text("Synopsis", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun RatingTile(label: String, value: String, extra: String?, mine: Boolean, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            val tint = if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            Icon(Icons.Filled.Star, null, tint = tint, modifier = Modifier.size(20.dp))
            Text(" $value", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), color = tint)
            if (extra != null) {
                Spacer(Modifier.weight(1f))
                Text(extra, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun statusName(status: String) = when (status) {
    "watching" -> "Watching"
    "reading" -> "Reading"
    "completed" -> "Completed"
    "on_hold" -> "On hold"
    "dropped" -> "Dropped"
    "plan_to_watch" -> "Plan to watch"
    "plan_to_read" -> "Plan to read"
    else -> status.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

@Composable
private fun ProgressCard(e: EntryEntity, type: MediaType, onPlus: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(statusName(e.status), style = MaterialTheme.typography.titleMedium)
            Text(
                "${e.progress} / ${if (e.total > 0) e.total else "??"} ${type.unit()}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
            )
            ProgressBar(if (e.total > 0) e.progress / e.total.toFloat() else 0f)
        }
        val canPlus = e.total == 0 || e.progress < e.total
        Box(
            Modifier.padding(start = 16.dp).size(52.dp).clip(CircleShape)
                .background(if (canPlus) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                .clickable(enabled = canPlus, onClick = onPlus),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "+1", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (canPlus) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
