package com.anymex.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.anymex.app.data.LibraryRepository
import com.anymex.app.data.ListFilter
import com.anymex.app.data.MediaType
import com.anymex.app.data.SettingsRepository
import com.anymex.app.data.local.EntryEntity
import kotlinx.coroutines.flow.first

fun ListFilter.label(type: MediaType) = when (this) {
    ListFilter.Watching -> if (type == MediaType.Anime) "Watching" else "Reading"
    else -> name
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    settings: SettingsRepository,
    library: LibraryRepository,
    onOpen: (MediaType, Long) -> Unit,
) {
    var type by rememberSaveable { mutableStateOf<MediaType?>(null) }
    var filter by rememberSaveable { mutableStateOf(ListFilter.Watching) }

    LaunchedEffect(Unit) { if (type == null) type = settings.defaultTab.first() }
    val current = type ?: return

    val entries by remember(current, filter) { library.entries(current, filter) }
        .collectAsStateWithLifecycle(initialValue = null)
    val syncing by library.syncing.collectAsStateWithLifecycle()
    val error by library.error.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            MediaType.entries.forEachIndexed { i, t ->
                SegmentedButton(
                    selected = current == t,
                    onClick = { type = t },
                    shape = SegmentedButtonDefaults.itemShape(i, MediaType.entries.size),
                ) { Text(t.name) }
            }
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ListFilter.entries.forEach { s ->
                FilterChip(
                    selected = filter == s,
                    onClick = { filter = s },
                    label = { Text(s.label(current)) },
                )
            }
        }
        error?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        PullToRefreshBox(
            isRefreshing = syncing,
            onRefresh = { library.sync() },
            modifier = Modifier.fillMaxSize(),
        ) {
            val list = entries
            if (list != null && list.isEmpty() && !syncing) {
                // Scrollable so pull-to-refresh still works on an empty list.
                LazyColumn(Modifier.fillMaxSize()) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(top = 96.dp), contentAlignment = Alignment.Center) {
                            Text(
                                "Nothing here",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(list.orEmpty(), key = { it.malId }) { e ->
                        EntryRow(
                            e,
                            showPlusOne = filter != ListFilter.Completed,
                            onClick = { onOpen(current, e.malId) },
                            onPlusOne = { library.increment(current, e.malId) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EntryRow(e: EntryEntity, showPlusOne: Boolean, onClick: () -> Unit, onPlusOne: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = e.cover,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(width = 48.dp, height = 68.dp).clip(RoundedCornerShape(6.dp)),
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(e.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                "${e.progress} / ${if (e.total > 0) e.total else "?"}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (showPlusOne && (e.total == 0 || e.progress < e.total)) {
            Spacer(Modifier.width(12.dp))
            FilledTonalButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPlusOne()
                },
                contentPadding = PaddingValues(horizontal = 16.dp),
            ) { Text("+1", style = MaterialTheme.typography.titleMedium) }
        }
    }
}
