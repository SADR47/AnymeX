package com.anymex.app.ui.screens

import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.IntOffset
import androidx.compose.runtime.snapshotFlow

import com.anymex.app.UndoEvent
import com.anymex.app.ui.rememberHaptics
import com.anymex.app.ui.dismissKeyboard
import com.anymex.app.ui.GlassSpinner
import com.anymex.app.ui.GlyphButton
import com.anymex.app.ui.Glyph
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Velocity
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.itemsIndexed

import com.anymex.app.ui.LiquidPillRow
import com.anymex.app.ui.sharedCard
import androidx.compose.material.icons.rounded.CloudOff

import com.anymex.app.ui.Chip
import com.anymex.app.ui.PlusButton
import com.anymex.app.ui.RollingNumber
import com.anymex.app.ui.squish
import com.anymex.app.ui.stagger
import com.anymex.app.ui.rememberStagger
import com.anymex.app.ui.LocalBarPadding
import com.anymex.app.ui.glass
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.itemsIndexed

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anymex.app.AnymeXApp
import com.anymex.app.data.ListFilter
import com.anymex.app.data.MediaType
import com.anymex.app.data.label
import com.anymex.app.data.local.EntryEntity
import com.anymex.app.data.malStatus
import com.anymex.app.data.unit
import com.anymex.app.ui.Cover
import com.anymex.app.ui.Dimens
import com.anymex.app.ui.HeaderBand
import com.anymex.app.ui.Motion
import com.anymex.app.ui.ProgressBar
import com.anymex.app.ui.RoundIconButton
import com.anymex.app.ui.SkeletonRows
import com.anymex.app.ui.TypeToggle
import com.anymex.app.ui.sharedCover
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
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
import com.anymex.app.ui.pill
import com.anymex.app.ui.pillTrack
import androidx.compose.ui.geometry.Size

private enum class SortBy(val label: String) { Status("Status"), Title("Alphabetical"), Score("Score"), Progress("Progress"), Updated("Last updated") }

private val statusOrder = listOf("watching", "reading", "completed", "on_hold", "dropped", "plan_to_watch", "plan_to_read")

private fun List<EntryEntity>.sortedBy(sort: SortBy): List<EntryEntity> = when (sort) {
    SortBy.Status -> sortedWith(compareBy<EntryEntity> { statusOrder.indexOf(it.status) }.thenByDescending { it.updatedAt.orEmpty() })
    SortBy.Updated -> sortedByDescending { it.updatedAt.orEmpty() }
    SortBy.Title -> sortedBy { it.title.lowercase() }
    SortBy.Score -> sortedWith(compareByDescending<EntryEntity> { it.score }.thenBy { it.title.lowercase() })
    SortBy.Progress -> sortedByDescending { if (it.total > 0) it.progress / it.total.toFloat() else 0f }
}

private fun agoLabel(then: Long, now: Long): String {
    val mins = (now - then) / 60_000
    return when {
        mins < 1 -> "Synced just now"
        mins < 60 -> "Synced ${mins}m ago"
        mins < 24 * 60 -> "Synced ${mins / 60}h ago"
        else -> "Synced ${mins / (24 * 60)}d ago"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    app: AnymeXApp,
    onOpen: (MediaType, Long) -> Unit,
    onEdit: (MediaType, Long) -> Unit,
    onSearch: () -> Unit,
) {
    val library = app.library
    val type by app.currentType.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { if (app.currentType.value == null) app.currentType.value = app.settings.defaultTab.first() }
    val current = type ?: return

    // Page 0 is All (every status); then one page per status.
    val pages = remember { listOf<ListFilter?>(null) + ListFilter.entries }
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val guest by app.authStore.isGuest.collectAsStateWithLifecycle(false)
    fun statusName(status: String) = ListFilter.entries.firstOrNull { it.malStatus(current) == status }?.label(current) ?: status
    // Inside Library a sideways swipe only changes status; leftover swipe never spills into the next tab.
    val keepSwipe = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) = Offset(available.x, 0f)
            override suspend fun onPostFling(consumed: Velocity, available: Velocity) = Velocity(available.x, 0f)
        }
    }
    val pull = rememberPullToRefreshState()
    LaunchedEffect(Unit) {
        app.libraryFilter.collect { f ->
            if (f != null) {
                pager.animateScrollToPage(f.ordinal + 1, animationSpec = Motion.spec())
                delay(400)
                app.libraryFilter.value = null
            }
        }
    }
    val online by app.network.online.collectAsStateWithLifecycle(true)
    val syncing by library.syncing.collectAsStateWithLifecycle()
    val hasSynced by library.hasSynced.collectAsStateWithLifecycle()
    val error by library.error.collectAsStateWithLifecycle()
    val lastSynced by library.lastSynced.collectAsStateWithLifecycle()

    var sort by rememberSaveable { mutableStateOf(SortBy.Updated) }
    var airingOnly by rememberSaveable { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var quick by remember { mutableStateOf<EntryEntity?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = System.currentTimeMillis()
        }
    }

    quick?.let { e ->
        QuickSheet(
            e, current,
            onDismiss = { quick = null },
            onSave = { status, progress, score ->
                library.save(current, e.malId, status, progress, score)
                quick = null
                if (status != e.status) {
                    app.undo.tryEmit(UndoEvent("Moved to ${statusName(status)}") { library.save(current, e.malId, e.status, e.progress, e.score) })
                }
            },
            onFullEdit = {
                quick = null
                onEdit(current, e.malId)
            },
        )
    }

    Column(Modifier.fillMaxSize()) {
        HeaderBand {
            // No page title: the tab bar already says where you are.
            Row(
                Modifier.fillMaxWidth().height(56.dp).padding(horizontal = Dimens.screen),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.gapS),
            ) {
                TypeToggle(current, onSelect = { app.currentType.value = it })
                Spacer(Modifier.weight(1f))
                RoundIconButton(if (searching) Icons.Rounded.Close else Icons.Rounded.Search, "Search your list", {
                    searching = !searching
                    if (!searching) query = ""
                })
                Box {
                    RoundIconButton(Icons.AutoMirrored.Rounded.Sort, "Sort and filter", { sortMenu = true })
                    DropdownMenu(
                        expanded = sortMenu,
                        onDismissRequest = { sortMenu = false },
                        shape = RoundedCornerShape(Dimens.cardRadius),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        SortBy.entries.forEach { s ->
                            DropdownMenuItem(
                                text = { Text(s.label) },
                                onClick = { sort = s; sortMenu = false },
                                trailingIcon = { if (s == sort) Icon(Icons.Rounded.Check, null, modifier = Modifier.size(Dimens.glyph)) },
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        DropdownMenuItem(
                            text = { Text(if (current == MediaType.Anime) "Airing only" else "Publishing only") },
                            onClick = { airingOnly = !airingOnly; sortMenu = false },
                            trailingIcon = { if (airingOnly) Icon(Icons.Rounded.Check, null, modifier = Modifier.size(Dimens.glyph)) },
                        )
                    }
                }
            }
            AnimatedVisibility(searching, enter = expandVertically(Motion.spec()), exit = shrinkVertically(Motion.spec())) {
                SearchField(query, { query = it }, "Search your list")
            }
            StatusStrip(
                pages.map { it?.label(current) ?: "All" },
                pager,
                onSelect = { i -> scope.launch { pager.animateScrollToPage(i, animationSpec = Motion.spec()) } },
                modifier = Modifier.padding(start = Dimens.screen, end = Dimens.screen, bottom = Dimens.gapM),
            )
        }
        AnimatedVisibility(!online, enter = expandVertically(Motion.spec()), exit = shrinkVertically(Motion.spec())) {
            Notice("Offline · changes sync when you're back online")
        }
        AnimatedVisibility(online && error != null, enter = expandVertically(Motion.spec()), exit = shrinkVertically(Motion.spec())) {
            Notice(error.orEmpty())
        }
        val shownType = current
        HorizontalPager(
            state = pager,
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxSize().nestedScroll(keepSwipe).dismissKeyboard(),
        ) { page ->
            val filter = pages[page]
            val entries by remember(shownType, filter) {
                if (filter == null) library.allEntriesState(shownType) else library.entriesState(shownType, filter)
            }.collectAsStateWithLifecycle()
            PullToRefreshBox(
                isRefreshing = syncing,
                onRefresh = {
                    haptics.confirm()
                    library.sync()
                },
                state = pull,
                modifier = Modifier.fillMaxSize(),
                indicator = {
                    GlassSpinner(
                        pull.distanceFraction, syncing,
                        Modifier.align(Alignment.TopCenter).graphicsLayer {
                            translationY = (if (syncing) 1f else pull.distanceFraction.coerceAtMost(1.3f)) * 56.dp.toPx() - 40.dp.toPx()
                        },
                    )
                },
            ) {
                val raw = entries
                val stg = rememberStagger(raw == null)
                val list = raw?.let { l ->
                    l.filter { (!airingOnly || it.airing) && (query.isBlank() || it.title.contains(query.trim(), ignoreCase = true)) }
                        .sortedBy(sort)
                }
                when {
                    raw == null || list == null || (raw.isEmpty() && !hasSynced) -> LazyColumn(Modifier.fillMaxSize()) { item { SkeletonRows() } }
                    raw.isEmpty() -> EmptyState(filter, shownType, onSearch)
                    // One column on a phone; two side by side when there's room (landscape, tablets).
                    else -> LazyVerticalGrid(
                        GridCells.Adaptive(400.dp),
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = LocalBarPadding.current + Dimens.gapM),
                        verticalArrangement = Arrangement.spacedBy(Dimens.gapM),
                    ) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            val count = "${list.size} ${if (list.size == 1) "Entry" else "Entries"}"
                            Text(
                                listOfNotNull(count, lastSynced?.let { agoLabel(it, now) }).joinToString(" · "),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.outline,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            )
                        }
                        if (list.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    "No matches",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(top = 40.dp),
                                )
                            }
                        }
                        itemsIndexed(list, key = { _, it -> it.malId }) { i, e ->
                            EntryRow(
                                e = e,
                                type = shownType,
                                onOpen = { onOpen(shownType, e.malId) },
                                onLongPress = {
                                    haptics.heavy()
                                    quick = e
                                },
                                onPlus = {
                                    scope.launch {
                                        val n = library.increment(shownType, e.malId)
                                        if (n != null && n.status != e.status) {
                                            app.undo.tryEmit(
                                                UndoEvent("Moved to ${statusName(n.status)}") {
                                                    library.save(shownType, e.malId, e.status, e.progress, e.score)
                                                },
                                            )
                                        }
                                    }
                                },
                                unsynced = e.pendingSync && !guest,
                                showStatus = filter == null,
                                modifier = Modifier.animateItem().stagger(stg, i),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * The statuses as one glass bar (not separate pills). The highlight follows your finger while you swipe
 * between pages, stretching a little like liquid, and the bar slides along so the next status at either
 * end comes into view.
 */
@Composable
private fun StatusStrip(options: List<String>, pager: PagerState, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    val bounds = remember(options) { mutableStateListOf<Pair<Float, Float>>().apply { repeat(options.size) { add(0f to 0f) } } }
    var viewport by remember { mutableIntStateOf(0) }
    val position by remember { derivedStateOf { (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, options.lastIndex.toFloat()) } }

    // Where the highlight sits for a (possibly fractional) page: blend between the two labels it is between.
    fun at(p: Float): Pair<Float, Float> {
        val i = p.toInt().coerceIn(0, options.lastIndex)
        val j = (i + 1).coerceAtMost(options.lastIndex)
        val f = p - i
        val (l1, w1) = bounds[i]
        val (l2, w2) = bounds[j]
        return (l1 + (l2 - l1) * f) to (w1 + (w2 - w1) * f)
    }

    // A light tick each time the status changes (swipe, tap or slide).
    val haptics = rememberHaptics()
    LaunchedEffect(pager) { snapshotFlow { pager.targetPage }.drop(1).collect { haptics.tick() } }

    // Keep the highlighted status centred, so the end ones slide into view as you go.
    LaunchedEffect(viewport) {
        snapshotFlow { position to bounds.toList() }.collect { (p, _) ->
            if (viewport == 0) return@collect
            val (left, width) = at(p)
            scroll.scrollTo((left + width / 2 - viewport / 2f).toInt().coerceIn(0, scroll.maxValue))
        }
    }

    Box(
        modifier.fillMaxWidth().height(40.dp).pillTrack()
            .onSizeChanged { viewport = it.width },
    ) {
        // Soft fade at an edge while more statuses are hidden past it, so nothing looks sliced off.
        Box(
            Modifier.fillMaxHeight()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val f = 28.dp.toPx()
                    if (scroll.value > 0) drawRect(
                        Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), startX = 0f, endX = f),
                        size = Size(f, size.height), blendMode = BlendMode.DstIn,
                    )
                    if (scroll.value < scroll.maxValue) drawRect(
                        Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = size.width - f, endX = size.width),
                        topLeft = Offset(size.width - f, 0f), size = Size(f, size.height), blendMode = BlendMode.DstIn,
                    )
                }
                .horizontalScroll(scroll, enabled = false).padding(4.dp),
        ) {
            val (left, width) = at(position)
            val frac = position - kotlin.math.floor(position)
            val stretch = (if (frac < 0.5f) frac else 1f - frac) * 0.25f
            if (width > 0f) {
                Box(
                    Modifier.offset { IntOffset((left - width * stretch / 2).toInt(), 0) }
                        .width(with(density) { (width * (1f + stretch)).toDp() }).fillMaxHeight()
                        .pill(selected = true),
                )
            }
            // Short lists spread across the whole bar; long ones scroll.
            Row(
                Modifier.fillMaxHeight().widthIn(min = with(density) { viewport.toDp() } - 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                options.forEachIndexed { i, label ->
                    val near = 1f - kotlin.math.abs(position - i).coerceAtMost(1f)
                    Box(
                        Modifier.fillMaxHeight()
                            .onPlaced { bounds[i] = it.positionInParent().x to it.size.width.toFloat() }
                            .clip(RoundedCornerShape(50))
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(i) }
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelLarge,
                            color = androidx.compose.ui.graphics.lerp(c.onSurfaceVariant, c.onPrimary, near),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Notice(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Dimens.screen, vertical = 4.dp)
            .pill().padding(horizontal = Dimens.gapL, vertical = 10.dp),
    )
}

@Composable
private fun EmptyState(filter: ListFilter?, type: MediaType, onSearch: () -> Unit) {
    val tab = filter?.label(type) ?: "your list"
    // Each status has its own icon, from the same rounded set as the rest of the app.
    val icon = when (filter) {
        null -> Icons.Rounded.CollectionsBookmark
        ListFilter.Watching -> if (type == MediaType.Anime) Icons.Rounded.PlayCircle else Icons.AutoMirrored.Rounded.MenuBook
        ListFilter.Completed -> Icons.Rounded.TaskAlt
        ListFilter.OnHold -> Icons.Rounded.PauseCircle
        ListFilter.Dropped -> Icons.Rounded.DoNotDisturbOn
        ListFilter.Planned -> Icons.Rounded.Schedule
    }
    // Scrollable so pull-to-refresh still works.
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Column(
                Modifier.fillMaxWidth().padding(top = 120.dp, start = 32.dp, end = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    icon, null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(44.dp),
                )
                Text("Nothing in $tab yet", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Find something to add in Discover.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PillButton("Find something in Discover", onClick = onSearch, accent = true, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EntryRow(
    e: EntryEntity,
    type: MediaType,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
    unsynced: Boolean = false,
    showStatus: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val done = e.total > 0 && e.progress >= e.total
    Row(
        modifier.padding(horizontal = Dimens.screen).sharedCard(type, e.malId).fillMaxWidth().height(Dimens.rowHeight)
            .squish(interaction, 0.98f)
            .glass(RoundedCornerShape(Dimens.cardRadius))
            .combinedClickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onLongClick = onLongPress,
                onClick = onOpen,
            )
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(e.cover, Modifier.width(Dimens.coverWidth).fillMaxHeight().sharedCover(type, e.malId))
        Column(Modifier.weight(1f).fillMaxHeight().padding(start = Dimens.gapM, top = 2.dp, bottom = 2.dp)) {
            Text(e.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(
                    e.meta.ifBlank { null },
                    if (e.airing) (if (type == MediaType.Anime) "Airing" else "Publishing") else null,
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.padding(top = 2.dp),
            )
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val label = MaterialTheme.typography.labelLarge
                val grey = MaterialTheme.colorScheme.onSurfaceVariant
                Text(if (type == MediaType.Anime) "Ep " else "Ch ", style = label, color = grey)
                RollingNumber(e.progress, label.copy(fontWeight = FontWeight.Bold))
                Text(" / ${if (e.total > 0) e.total else "?"}", style = label, color = grey)
                Spacer(Modifier.weight(1f))
                if (showStatus) {
                    val (statusLabel, statusColor) = com.anymex.app.ui.statusStyle(e.status)
                    Text(statusLabel, style = MaterialTheme.typography.labelMedium, color = statusColor, maxLines = 1)
                    Spacer(Modifier.width(8.dp))
                }
                if (unsynced) {
                    Icon(
                        Icons.Rounded.CloudOff, contentDescription = "Waiting to sync",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(Dimens.glyph),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                if (e.score > 0) {
                    Icon(Icons.Rounded.Star, contentDescription = "Score", tint = Color(0xFFFFC857), modifier = Modifier.size(Dimens.glyph))
                    Text(" ${e.score}", style = MaterialTheme.typography.labelLarge)
                }
            }
            ProgressBar(if (e.total > 0) e.progress / e.total.toFloat() else 0f, Modifier.padding(top = 8.dp))
        }
        // Finished titles need no button: the full bar and "Completed" already say it.
        if (!done) {
        PlusButton(
            "Add one ${type.unit()}", onPlus,
            modifier = Modifier.padding(start = Dimens.gapM),
            fraction = if (e.total > 0) e.progress / e.total.toFloat() else 0f,
            enabled = !done,
            completes = e.total > 0 && e.progress + 1 >= e.total,
            done = done,
            // The bar under the title already shows how far along you are.
            liquid = false,
        )
        }
    }
}
/** Long-press: change progress, status and score without opening the editor. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun QuickSheet(
    e: EntryEntity,
    type: MediaType,
    onDismiss: () -> Unit,
    onSave: (status: String, progress: Int, score: Int) -> Unit,
    onFullEdit: () -> Unit,
) {
    var progress by remember { mutableStateOf(e.progress) }
    var status by remember { mutableStateOf(e.status) }
    var score by remember { mutableStateOf(e.score) }
    val max = if (e.total > 0) e.total else Int.MAX_VALUE
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
    )

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Dimens.screen).navigationBarsPadding().padding(bottom = Dimens.gapL)) {
            Text(e.title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)

            Row(Modifier.fillMaxWidth().padding(top = Dimens.gapL), verticalAlignment = Alignment.CenterVertically) {
                Text(if (type == MediaType.Anime) "Episode" else "Chapter", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                GlyphButton(Glyph.Minus, "One less", { progress = (progress - 1).coerceAtLeast(0) }, enabled = progress > 0)
                Text(
                    "$progress / ${if (e.total > 0) e.total else "?"}",
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(96.dp),
                )
                PlusButton(
                    "One more", {
                        progress = (progress + 1).coerceAtMost(max)
                        if (e.total > 0 && progress >= e.total) status = "completed"
                    },
                    enabled = progress < max,
                    completes = e.total > 0 && progress + 1 >= e.total,
                    done = e.total > 0 && progress >= e.total,
                    fraction = if (e.total > 0) progress / e.total.toFloat() else 0f,
                )
            }

            SectionHeader("Status", inset = false)
            LiquidPillRow(
                ListFilter.entries.map { it.label(type) },
                ListFilter.entries.indexOfFirst { it.malStatus(type) == status }.coerceAtLeast(0),
                onSelect = { status = ListFilter.entries[it].malStatus(type) },
            )

            SectionHeader("Score", inset = false)
            LiquidPillRow((0..10).map { if (it == 0) "–" else "$it" }, score, onSelect = { score = it })

            Row(Modifier.fillMaxWidth().padding(top = Dimens.section), verticalAlignment = Alignment.CenterVertically) {
                PillButton("Full editor", onClick = onFullEdit, filled = false)
                Spacer(Modifier.weight(1f))
                PillButton("Save", onClick = { onSave(status, progress, score) }, accent = true)
            }
        }
    }
}
