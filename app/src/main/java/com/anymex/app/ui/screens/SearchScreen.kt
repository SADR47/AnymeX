package com.anymex.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anymex.app.AnymeXApp
import com.anymex.app.data.MediaType
import com.anymex.app.data.remote.Node
import com.anymex.app.data.unit
import com.anymex.app.ui.Cover
import com.anymex.app.ui.Dimens
import com.anymex.app.ui.Divider
import com.anymex.app.ui.HeaderBand
import com.anymex.app.ui.Motion
import com.anymex.app.ui.SquareButton
import com.anymex.app.ui.TypeToggle
import com.anymex.app.ui.sharedCover
import kotlinx.coroutines.delay
import java.io.IOException

private sealed interface SearchState {
    data object Hint : SearchState
    data object Loading : SearchState
    data class Results(val items: List<Node>) : SearchState
    data class Error(val message: String) : SearchState
}

@Composable
fun SearchScreen(app: AnymeXApp, onOpen: (MediaType, Long) -> Unit) {
    val library = app.library
    var query by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(MediaType.Anime) }
    var state by remember { mutableStateOf<SearchState>(SearchState.Hint) }
    var lastResults by remember { mutableStateOf<List<Node>>(emptyList()) }
    val inList by remember(type) { library.idsInList(type) }.collectAsStateWithLifecycle(emptySet())

    LaunchedEffect(query, type) {
        val q = query.trim()
        if (q.length < 3) {
            state = SearchState.Hint
            return@LaunchedEffect
        }
        delay(400) // wait for typing to pause
        state = SearchState.Loading
        state = try {
            SearchState.Results(library.search(type, q)).also { lastResults = it.items }
        } catch (_: IOException) {
            SearchState.Error("Couldn't reach MyAnimeList. Check your connection.")
        }
    }

    Column(Modifier.fillMaxSize()) {
        HeaderBand {
            Row(
                Modifier.fillMaxWidth().height(Dimens.header).padding(horizontal = Dimens.screen),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Search", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                TypeToggle(type, onSelect = { type = it })
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(start = Dimens.screen, end = Dimens.screen, bottom = 12.dp),
                singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text(if (type == MediaType.Anime) "Frieren" else "Berserk") },
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                ),
            )
        }
        AnimatedVisibility(state is SearchState.Loading, enter = fadeIn(), exit = fadeOut()) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        Crossfade(
            targetState = state,
            animationSpec = Motion.spec(220),
            label = "search",
            modifier = Modifier.fillMaxSize(),
        ) { s ->
            when (s) {
                SearchState.Hint -> Message("Search MyAnimeList", "Type at least 3 letters of a title.")
                is SearchState.Error -> Message("Something went wrong", s.message)
                SearchState.Loading -> ResultList(lastResults, type, inList, library::add, onOpen)
                is SearchState.Results ->
                    if (s.items.isEmpty()) Message("No results for “${query.trim()}”", "Try another spelling or the Japanese title.")
                    else ResultList(s.items, type, inList, library::add, onOpen)
            }
        }
    }
}

@Composable
private fun Message(title: String, body: String) {
    Column(
        Modifier.fillMaxWidth().padding(top = 120.dp, start = 32.dp, end = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ResultList(
    items: List<Node>,
    type: MediaType,
    inList: Set<Long>,
    onAdd: (MediaType, Node) -> Unit,
    onOpen: (MediaType, Long) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize()) {
        items(items, key = { it.id }) { n ->
            val total = n.total(type)
            Row(
                Modifier.fillMaxWidth().height(112.dp).clickable { onOpen(type, n.id) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Cover(n.cover, Modifier.width(80.dp).fillMaxHeight().sharedCover(type, n.id))
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(n.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val facts = listOfNotNull(n.meta().takeIf { it.isNotBlank() }, if (total > 0) "$total ${type.unit()}" else null)
                    Text(
                        facts.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Box(Modifier.padding(end = 12.dp).size(48.dp), contentAlignment = Alignment.Center) {
                    Crossfade(n.id in inList, animationSpec = Motion.spec(200), label = "added") { added ->
                        if (added) {
                            Icon(Icons.Filled.Check, contentDescription = "In your list", tint = MaterialTheme.colorScheme.primary)
                        } else {
                            SquareButton(Icons.Filled.Add, "Add ${n.title} to Planned", { onAdd(type, n) })
                        }
                    }
                }
            }
            Divider()
        }
    }
}
