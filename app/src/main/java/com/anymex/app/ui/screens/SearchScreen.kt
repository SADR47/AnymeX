package com.anymex.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anymex.app.AnymeXApp
import com.anymex.app.data.MediaType
import com.anymex.app.data.remote.Node
import com.anymex.app.data.unit
import com.anymex.app.ui.Cover
import com.anymex.app.ui.Dimens
import com.anymex.app.ui.HeaderBand
import com.anymex.app.ui.Motion
import com.anymex.app.ui.RoundIconButton
import com.anymex.app.ui.sharedCover
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.IOException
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

private sealed interface SearchState {
    data object Idle : SearchState
    data object Loading : SearchState
    data class Results(val items: List<Node>) : SearchState
    data class Error(val message: String) : SearchState
}

/** Search follows the side (anime or manga) chosen in My list, so the two never mix. */
@Composable
fun SearchScreen(app: AnymeXApp, onOpen: (MediaType, Long) -> Unit) {
    val library = app.library
    val scope = rememberCoroutineScope()
    val typeOrNull by app.currentType.collectAsStateWithLifecycle()
    val type = typeOrNull ?: MediaType.Anime
    var query by rememberSaveable { mutableStateOf("") }
    var state by remember { mutableStateOf<SearchState>(SearchState.Idle) }
    var lastResults by remember { mutableStateOf<List<Node>>(emptyList()) }
    val inList by remember(type) { library.idsInList(type) }.collectAsStateWithLifecycle(emptySet())
    val recent by remember(type) { app.settings.recentSearches(type) }.collectAsStateWithLifecycle(emptyList())
    var discover by remember(type) { mutableStateOf<List<Node>?>(null) }

    LaunchedEffect(type) { discover = runCatching { library.discover(type) }.getOrDefault(emptyList()) }

    LaunchedEffect(query, type) {
        val q = query.trim()
        if (q.length < 2) {
            state = SearchState.Idle
            return@LaunchedEffect
        }
        delay(350) // wait for typing to pause
        state = SearchState.Loading
        state = try {
            SearchState.Results(library.search(type, q)).also {
                lastResults = it.items
                app.settings.addRecentSearch(type, q)
            }
        } catch (_: IOException) {
            SearchState.Error("Couldn't reach MyAnimeList. Check your connection.")
        }
    }

    val noun = if (type == MediaType.Anime) "anime" else "manga"
    val add: (Node) -> Unit = { library.add(type, it) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Discover") {
            SearchField(query, { query = it }, "Search $noun, in English or Japanese")
        }
        AnimatedVisibility(state is SearchState.Loading, enter = fadeIn(), exit = fadeOut()) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        Crossfade(
            targetState = state,
            animationSpec = Motion.spec(Motion.EXIT),
            label = "search",
            modifier = Modifier.fillMaxSize(),
        ) { s ->
            when (s) {
                SearchState.Idle -> Discover(
                    type = type,
                    recent = recent,
                    discover = discover,
                    inList = inList,
                    onRecent = { query = it },
                    onClearRecent = { scope.launch { app.settings.clearRecentSearches(type) } },
                    onAdd = add,
                    onOpen = onOpen,
                    onSwitch = {
                        query = ""
                        app.currentType.value = if (type == MediaType.Anime) MediaType.Manga else MediaType.Anime
                    },
                )
                is SearchState.Error -> Message("Something went wrong", s.message)
                SearchState.Loading -> ResultList(lastResults, type, inList, add, onOpen)
                is SearchState.Results ->
                    if (s.items.isEmpty()) Message("No results for “${query.trim()}”", "Try another spelling or the Japanese title.")
                    else ResultList(s.items, type, inList, add, onOpen)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Discover(
    type: MediaType,
    recent: List<String>,
    discover: List<Node>?,
    inList: Set<Long>,
    onRecent: (String) -> Unit,
    onClearRecent: () -> Unit,
    onAdd: (Node) -> Unit,
    onOpen: (MediaType, Long) -> Unit,
    onSwitch: () -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Dimens.section)) {
        if (recent.isNotEmpty()) {
            item {
                Column {
                    SectionHeader("Recent", action = "Clear", onAction = onClearRecent)
                    FlowRow(
                        Modifier.padding(horizontal = Dimens.screen),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.gapS),
                        verticalArrangement = Arrangement.spacedBy(Dimens.gapS),
                    ) {
                        recent.forEach { q ->
                            Row(
                                Modifier.clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .clickable { onRecent(q) }
                                    .padding(horizontal = Dimens.gapM, vertical = Dimens.gapS),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Filled.History, contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp),
                                )
                                Text("  $q", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
        item {
            Column {
                SectionHeader(if (type == MediaType.Anime) "Top airing now" else "Most popular manga")
                PosterRow {
                    val list = discover
                    if (list == null) {
                        items(5) {
                            Box(
                                Modifier.width(Dimens.posterLarge).aspectRatio(0.7f).clip(RoundedCornerShape(Dimens.coverRadius))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            )
                        }
                    } else {
                        items(list, key = { it.id }) { n -> DiscoverCard(n, type, n.id in inList, onAdd, onOpen) }
                    }
                }
            }
        }
        item {
            PillButton(
                if (type == MediaType.Anime) "Looking for manga instead?" else "Looking for anime instead?",
                onClick = onSwitch,
                modifier = Modifier.padding(start = Dimens.screen, top = Dimens.section),
                filled = false,
            )
        }
    }
}

@Composable
private fun DiscoverCard(n: Node, type: MediaType, added: Boolean, onAdd: (Node) -> Unit, onOpen: (MediaType, Long) -> Unit) {
    Poster(n.cover, n.title, null, onClick = { onOpen(type, n.id) }, width = Dimens.posterLarge) {
        Box(Modifier.align(Alignment.BottomEnd).padding(6.dp)) {
            Crossfade(added, animationSpec = Motion.spec(Motion.EXIT), label = "added") { a ->
                val c = MaterialTheme.colorScheme
                Box(
                    Modifier.size(32.dp).clip(CircleShape).background(if (a) c.surface else c.onSurface)
                        .clickable(enabled = !a) { onAdd(n) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (a) Icons.Filled.Check else Icons.Filled.Add,
                        contentDescription = if (a) "In your list" else "Add ${n.title} to Planned",
                        tint = if (a) c.onSurface else c.surface,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Message(title: String, body: String) {
    Column(
        Modifier.fillMaxWidth().padding(top = 96.dp, start = 32.dp, end = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.gapS),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ResultList(
    items: List<Node>,
    type: MediaType,
    inList: Set<Long>,
    onAdd: (Node) -> Unit,
    onOpen: (MediaType, Long) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Dimens.gapS)) {
        items(items, key = { it.id }) { n ->
            val total = n.total(type)
            Row(Modifier.fillMaxWidth().height(Dimens.rowHeight).clickable { onOpen(type, n.id) }) {
                Cover(
                    n.cover,
                    Modifier.padding(start = Dimens.screen, top = 8.dp, bottom = 8.dp).width(Dimens.coverWidth - 8.dp).fillMaxHeight(),
                )
                Column(Modifier.weight(1f).fillMaxHeight().padding(start = Dimens.gapM, top = 10.dp, bottom = 10.dp)) {
                    Text(n.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val facts = listOfNotNull(n.meta().takeIf { it.isNotBlank() }, if (total > 0) "$total ${type.unit()}" else null)
                    Text(
                        facts.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Box(Modifier.fillMaxHeight().padding(horizontal = Dimens.gapM), contentAlignment = Alignment.Center) {
                    Crossfade(n.id in inList, animationSpec = Motion.spec(Motion.EXIT), label = "added") { added ->
                        if (added) {
                            Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Check, contentDescription = "In your list", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            RoundIconButton(Icons.Filled.Add, "Add ${n.title} to Planned", { onAdd(n) }, accent = true)
                        }
                    }
                }
            }
        }
    }
}
