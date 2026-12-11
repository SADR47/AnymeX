package com.anymex.app.ui.screens

import com.anymex.app.ui.TopInset
import androidx.activity.compose.BackHandler
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf

import com.anymex.app.ui.TypeToggle
import com.anymex.app.ui.dismissKeyboard
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically

import com.anymex.app.data.Shelf
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer

import com.anymex.app.ui.BookmarkButton
import com.anymex.app.ui.LocalBarPadding
import com.anymex.app.ui.glass
import com.anymex.app.ui.stagger
import com.anymex.app.ui.rememberStagger
import androidx.compose.foundation.lazy.itemsIndexed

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.automirrored.rounded.*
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
    var shelves by remember(type) { mutableStateOf<List<Shelf>?>(null) }
    var focused by remember { mutableStateOf(false) }

    LaunchedEffect(type) {
        shelves = library.cachedShelves(type)
        if (shelves == null) shelves = runCatching { library.shelves(type) }.getOrDefault(emptyList())
    }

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

    // Searching = the field is in use. Suggestions step aside and an Anime | Manga switch shows instead.
    val searching = focused || query.isNotBlank()
    // The search bar scrolls away with the page and slides back as soon as you scroll up.
    // The space under the (hidden) status bar stays, so content never moves above where it starts.
    var barHeight by remember { mutableIntStateOf(0) }
    var barOffset by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(searching) { if (searching) barOffset = 0f }
    // Back while searching clears the search instead of leaving the app.
    val focusManager = LocalFocusManager.current
    BackHandler(enabled = searching) {
        query = ""
        focusManager.clearFocus()
    }
    val collapse = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y >= 0f) return Offset.Zero
                val next = (barOffset + available.y).coerceIn(-barHeight.toFloat(), 0f)
                val used = next - barOffset
                barOffset = next
                return Offset(0f, used)
            }
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (consumed.y + available.y <= 0f) return Offset.Zero
                val next = (barOffset + consumed.y + available.y).coerceIn(-barHeight.toFloat(), 0f)
                barOffset = next
                return Offset.Zero
            }
        }
    }
    Column(Modifier.fillMaxSize().nestedScroll(collapse)) {
        TopInset()
        Column(
            Modifier.clipToBounds().layout { m, c ->
                val p = m.measure(c)
                barHeight = p.height
                val shown = (p.height + barOffset).toInt().coerceIn(0, p.height)
                layout(p.width, shown) { p.place(0, barOffset.toInt()) }
            },
        ) {
            Spacer(Modifier.height(Dimens.gapS))
            SearchField(query, { query = it }, "Search $noun, in English or Japanese", onFocusChange = { focused = it })
            AnimatedVisibility(searching, enter = expandVertically(Motion.spec()) + fadeIn(), exit = shrinkVertically(Motion.spec()) + fadeOut()) {
                TypeToggle(type, { app.currentType.value = it }, Modifier.padding(start = Dimens.screen, bottom = Dimens.gapM))
            }
        }
        AnimatedVisibility(state is SearchState.Loading, enter = fadeIn(), exit = fadeOut()) {
            LinearProgressIndicator(
                Modifier.fillMaxWidth().padding(horizontal = Dimens.screen).clip(RoundedCornerShape(50)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
            )
        }
        Crossfade(
            targetState = state,
            animationSpec = Motion.spec(Motion.EXIT),
            label = "search",
            modifier = Modifier.fillMaxSize().dismissKeyboard(),
        ) { s ->
            when (s) {
                SearchState.Idle -> if (searching) Recent(
                    recent = recent,
                    onRecent = { query = it },
                    onClear = { scope.launch { app.settings.clearRecentSearches(type) } },
                ) else Discover(
                    type = type,
                    shelves = shelves,
                    inList = inList,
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

/** Recent searches; only shown while the search field is focused and empty. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Recent(recent: List<String>, onRecent: (String) -> Unit, onClear: () -> Unit) {
    if (recent.isEmpty()) {
        Text(
            "Type a title to search MyAnimeList.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxSize().padding(horizontal = Dimens.screen, vertical = Dimens.gapL),
        )
        return
    }
    Column(Modifier.fillMaxSize()) {
        SectionHeader("Recent", action = "Clear", onAction = onClear)
        FlowRow(
            Modifier.padding(horizontal = Dimens.screen),
            horizontalArrangement = Arrangement.spacedBy(Dimens.gapS),
            verticalArrangement = Arrangement.spacedBy(Dimens.gapS),
        ) {
            recent.forEach { q ->
                Row(
                    Modifier.height(Dimens.control).glass(RoundedCornerShape(50)).clickable { onRecent(q) }.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(Dimens.glyph))
                    Text("  $q", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun Discover(
    type: MediaType,
    shelves: List<Shelf>?,
    inList: Set<Long>,
    onAdd: (Node) -> Unit,
    onOpen: (MediaType, Long) -> Unit,
    onSwitch: () -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBarPadding.current + Dimens.section)) {
        if (shelves == null) {
            items(4) {
                Column {
                    SectionHeader(" ")
                    PosterRow {
                        items(5) {
                            Box(Modifier.width(Dimens.poster).aspectRatio(0.7f).glass(RoundedCornerShape(Dimens.coverRadius)))
                        }
                    }
                }
            }
        } else {
            items(shelves, key = { it.title }) { s ->
                Column {
                    SectionHeader(s.title)
                    PosterRow {
                        items(s.items, key = { it.id }) { n -> DiscoverCard(n, type, n.id in inList, onAdd, onOpen) }
                    }
                }
            }
            if (shelves.isEmpty()) {
                item { Message("Couldn't load Discover", "Check your connection and come back.") }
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

/** Big auto-scrolling carousel of what's trending; neighbours peek in and shrink slightly. */
@Composable
private fun Hero(items: List<Node>, type: MediaType, inList: Set<Long>, onAdd: (Node) -> Unit, onOpen: (MediaType, Long) -> Unit) {
    val count = items.size.coerceAtLeast(1)
    val pager = rememberPagerState { count }
    LaunchedEffect(items) {
        if (items.size < 2) return@LaunchedEffect
        while (true) {
            delay(5000)
            if (!pager.isScrollInProgress) {
                pager.animateScrollToPage((pager.currentPage + 1) % items.size, animationSpec = tween(700, easing = Motion.easing))
            }
        }
    }
    Column(Modifier.padding(top = Dimens.gapS)) {
        HorizontalPager(
            pager,
            contentPadding = PaddingValues(horizontal = 28.dp),
            pageSpacing = Dimens.gapM,
            modifier = Modifier.fillMaxWidth().height(230.dp),
        ) { page ->
            val off = ((pager.currentPage - page) + pager.currentPageOffsetFraction).let { kotlin.math.abs(it) }.coerceAtMost(1f)
            val n = items.getOrNull(page)
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { val s = 1f - off * 0.07f; scaleX = s; scaleY = s; alpha = 1f - off * 0.3f }
                    .glass(RoundedCornerShape(24.dp))
                    .then(if (n != null) Modifier.clickable { onOpen(type, n.id) } else Modifier),
            ) {
                if (n != null) {
                    Cover(n.picture?.large ?: n.cover, Modifier.fillMaxSize(), RoundedCornerShape(24.dp))
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f)), startY = 200f),
                            RoundedCornerShape(24.dp),
                        ),
                    )
                    Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.Bottom) {
                        Column(Modifier.weight(1f)) {
                            Text("Trending", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.75f))
                            Text(n.title, style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        BookmarkButton(n.id in inList, "Add ${n.title} to Planned", { onAdd(n) }, Modifier.padding(start = Dimens.gapM))
                    }
                }
            }
        }
        if (items.size > 1) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.Center) {
                items.indices.forEach { i ->
                    val on = i == pager.currentPage
                    val w by animateDpAsState(if (on) 18.dp else 6.dp, Motion.soft(), label = "dot")
                    Box(
                        Modifier.padding(horizontal = 3.dp).height(6.dp).width(w).clip(RoundedCornerShape(50))
                            .background(if (on) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)),
                    )
                }
            }
        }
    }
}
@Composable
private fun DiscoverCard(n: Node, type: MediaType, added: Boolean, onAdd: (Node) -> Unit, onOpen: (MediaType, Long) -> Unit) {
    Poster(n.cover, n.title, null, onClick = { onOpen(type, n.id) }, width = Dimens.posterLarge) {
        BookmarkButton(added, "Add ${n.title} to Planned", { onAdd(n) }, Modifier.align(Alignment.BottomEnd).padding(8.dp))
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
    val stg = rememberStagger(items)
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = Dimens.gapS, bottom = LocalBarPadding.current + Dimens.gapS),
        verticalArrangement = Arrangement.spacedBy(Dimens.gapM),
    ) {
        itemsIndexed(items, key = { _, it -> it.id }) { i, n ->
            val total = n.total(type)
            Row(
                Modifier.stagger(stg, i).padding(horizontal = Dimens.screen).fillMaxWidth().height(Dimens.rowHeight)
                    .glass(RoundedCornerShape(Dimens.cardRadius))
                    .clickable { onOpen(type, n.id) }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Cover(n.cover, Modifier.width(Dimens.coverWidth).fillMaxHeight())
                Column(Modifier.weight(1f).fillMaxHeight().padding(start = Dimens.gapM, top = 2.dp, bottom = 2.dp)) {
                    Text(n.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val facts = listOfNotNull(n.meta().takeIf { it.isNotBlank() }, if (total > 0) "$total ${if (type == MediaType.Anime) "Episodes" else "Chapters"}" else null)
                    Text(
                        facts.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                BookmarkButton(n.id in inList, "Add ${n.title} to Planned", { onAdd(n) }, Modifier.padding(start = Dimens.gapM))
            }
        }
    }
}
