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
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import com.anymex.app.ui.Avatar
import com.anymex.app.ui.PillButton
import com.anymex.app.ui.Poster
import com.anymex.app.ui.PosterRow
import com.anymex.app.ui.ProfileBlock
import com.anymex.app.ui.ScreenHeader
import com.anymex.app.ui.SearchField
import com.anymex.app.ui.SectionHeader
import com.anymex.app.ui.card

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
    var recommending by remember { mutableStateOf(false) }
    if (recommending) RecommendDialog(app, title) { recommending = false }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            "",
            onBack = onBack,
            actions = {
                if (title.isNotBlank()) {
                    IconButton(onClick = { recommending = true }) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Recommend to a friend")
                    }
                }
            },
        )
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(start = Dimens.screen, end = Dimens.screen, top = Dimens.gapS, bottom = Dimens.section),
            verticalArrangement = Arrangement.spacedBy(Dimens.gapM),
        ) {
            // Cover beside title and facts.
            Row {
                Cover(cover, Modifier.width(Dimens.posterLarge).aspectRatio(0.7f))
                Column(Modifier.weight(1f).padding(start = Dimens.gapL)) {
                    Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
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
                        Column(Modifier.padding(top = Dimens.gapS), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            facts.forEach {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            if (n != null && n.genres.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.gapS), verticalArrangement = Arrangement.spacedBy(Dimens.gapS)) {
                    n.genres.forEach { g ->
                        Text(
                            g.name, style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .padding(horizontal = Dimens.gapM, vertical = 6.dp),
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapS)) {
                RatingTile("MAL score", n?.mean?.let { String.format(Locale.US, "%.2f", it) } ?: "–", n?.rank?.let { "#$it" }, Modifier.weight(1f))
                RatingTile("Your score", e?.score?.takeIf { it > 0 }?.toString() ?: "–", null, Modifier.weight(1f))
            }

            if (e != null) {
                ProgressCard(e, type) { scope.launch { library.increment(type, id) } }
                PillButton("Edit", onClick = onEdit, modifier = Modifier.fillMaxWidth(), filled = false, icon = Icons.Filled.Edit)
            } else if (n != null) {
                PillButton("Add to list", onClick = { library.add(type, n) }, modifier = Modifier.fillMaxWidth(), icon = Icons.Filled.Add)
            }

            n?.synopsis?.takeIf { it.isNotBlank() }?.let {
                Column {
                    SectionHeader("Synopsis", inset = false)
                    Text(it, style = MaterialTheme.typography.bodyMedium)
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun RatingTile(label: String, value: String, extra: String?, modifier: Modifier) {
    Column(modifier.card().padding(horizontal = Dimens.gapL, vertical = Dimens.gapM)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            Icon(Icons.Filled.Star, null, modifier = Modifier.size(18.dp))
            Text(" $value", style = MaterialTheme.typography.titleLarge)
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
        Modifier.fillMaxWidth().card().padding(Dimens.gapL),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(statusName(e.status), style = MaterialTheme.typography.titleMedium)
            Text(
                "${e.progress} / ${if (e.total > 0) e.total else "?"} ${type.unit()}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = Dimens.gapS),
            )
            ProgressBar(if (e.total > 0) e.progress / e.total.toFloat() else 0f)
        }
        val canPlus = e.total == 0 || e.progress < e.total
        val c = MaterialTheme.colorScheme
        Box(
            Modifier.padding(start = Dimens.gapL).size(48.dp).clip(CircleShape)
                .background(if (canPlus) c.onSurface else c.surfaceVariant)
                .clickable(enabled = canPlus, onClick = onPlus),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "+1", style = MaterialTheme.typography.titleMedium,
                color = if (canPlus) c.surface else c.onSurfaceVariant,
            )
        }
    }
}
