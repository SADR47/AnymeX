package com.anymex.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anymex.app.data.MediaType
import com.anymex.app.data.SettingsRepository
import kotlinx.coroutines.flow.first

enum class ListStatus { Watching, Planned, Completed, Dropped }

fun ListStatus.label(type: MediaType) = when (this) {
    ListStatus.Watching -> if (type == MediaType.Anime) "Watching" else "Reading"
    else -> name
}

@Composable
fun LibraryScreen(settings: SettingsRepository, onOpen: (MediaType, Long) -> Unit) {
    var type by rememberSaveable { mutableStateOf<MediaType?>(null) }
    var status by rememberSaveable { mutableStateOf(ListStatus.Watching) }

    LaunchedEffect(Unit) { if (type == null) type = settings.defaultTab.first() }
    val current = type ?: return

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
            ListStatus.entries.forEach { s ->
                FilterChip(
                    selected = status == s,
                    onClick = { status = s },
                    label = { Text(s.label(current)) },
                )
            }
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "Nothing here yet",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
