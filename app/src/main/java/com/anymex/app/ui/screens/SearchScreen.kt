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
    val focus = LocalFocusManager.current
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
        HeaderBand {
            Text(
                "Search $noun",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = Dimens.screen).height(Dimens.header).padding(top = 14.dp),
            )
            TextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(start = Dimens.screen, end = Dimens.screen, bottom = 12.dp),
                singleLine = true,
                shape = RoundedCornerShape(50),
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear")
                    }
                },
                placeholder = { Text("Titles, in English or Japanese") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            )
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
    val noun = if (type == MediaType.Anime) "anime" else "manga"
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Text(
                "Find your next $noun",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.padding(start = Dimens.screen, end = Dimens.screen, top = 28.dp, bottom = 4.dp),
            )
        }
        if (recent.isNotEmpty()) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(start = Dimens.screen, end = 4.dp, top = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Recent", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = onClearRecent) { Text("Clear") }
                }
                FlowRow(
                    Modifier.padding(horizontal = Dimens.screen),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    recent.forEach { q ->
                        Row(
                            Modifier.clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable { onRecent(q) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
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
        item {
            Text(
                if (type == MediaType.Anime) "Top airing now" else "Most popular manga",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(start = Dimens.screen, end = Dimens.screen, top = 28.dp, bottom = 12.dp),
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = Dimens.screen),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val list = discover
                if (list == null) {
                    items(5) {
                        Box(
                            Modifier.width(120.dp).aspectRatio(0.7f).clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        )
                    }
                } else {
                    items(list, key = { it.id }) { n -> DiscoverCard(n, type, n.id in inList, onAdd, onOpen) }
                }
            }
        }
        item {
            TextButton(
                onClick = onSwitch,
                modifier = Modifier.padding(start = 4.dp, top = 28.dp),
            ) { Text(if (type == MediaType.Anime) "Looking for manga instead?" else "Looking for anime instead?") }
        }
    }
}

@Composable
private fun DiscoverCard(n: Node, type: MediaType, added: Boolean, onAdd: (Node) -> Unit, onOpen: (MediaType, Long) -> Unit) {
    Column(Modifier.width(120.dp).clickable { onOpen(type, n.id) }) {
        Box {
            Cover(n.cover, Modifier.fillMaxWidth().aspectRatio(0.7f).sharedCover(type, n.id), shape = RoundedCornerShape(10.dp))
            Box(Modifier.align(Alignment.BottomEnd).padding(6.dp)) {
                Crossfade(added, animationSpec = Motion.spec(Motion.EXIT), label = "added") { a ->
                    if (a) {
                        Box(
                            Modifier.size(36.dp).clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Filled.Check, "In your list", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp)) }
                    } else {
                        Box(
                            Modifier.size(36.dp).clip(RoundedCornerShape(50))
                                .background(Color.Black.copy(alpha = 0.6f)).clickable { onAdd(n) },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Filled.Add, "Add ${n.title} to Planned", tint = Color.White, modifier = Modifier.size(20.dp)) }
                    }
                }
            }
        }
        Text(
            n.title, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun Message(title: String, body: String) {
    Column(
        Modifier.fillMaxWidth().padding(top = 96.dp, start = 32.dp, end = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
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
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
        items(items, key = { it.id }) { n ->
            val total = n.total(type)
            Row(
                Modifier.fillMaxWidth().height(112.dp).clickable { onOpen(type, n.id) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Cover(n.cover, Modifier.width(70.dp).fillMaxHeight().sharedCover(type, n.id))
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(n.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val facts = listOfNotNull(n.meta().takeIf { it.isNotBlank() }, if (total > 0) "$total ${type.unit()}" else null)
                    Text(
                        facts.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Crossfade(n.id in inList, animationSpec = Motion.spec(Motion.EXIT), label = "added") { added ->
                        if (added) {
                            Icon(Icons.Filled.Check, contentDescription = "In your list", tint = MaterialTheme.colorScheme.primary)
                        } else {
                            RoundIconButton(Icons.Filled.Add, "Add ${n.title} to Planned", { onAdd(n) }, accent = true)
                        }
                    }
                }
            }
        }
    }
}
