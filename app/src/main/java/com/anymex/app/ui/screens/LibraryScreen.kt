package com.anymex.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.graphics.Color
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
import com.anymex.app.data.unit
import com.anymex.app.ui.Cover
import com.anymex.app.ui.Dimens
import com.anymex.app.ui.Divider
import com.anymex.app.ui.HeaderBand
import com.anymex.app.ui.Motion
import com.anymex.app.ui.ProgressBar
import com.anymex.app.ui.SkeletonRows
import com.anymex.app.ui.RoundIconButton
import com.anymex.app.ui.TypeToggle
import com.anymex.app.ui.sharedCover
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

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

    val pager = rememberPagerState { ListFilter.entries.size }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val online by app.network.online.collectAsStateWithLifecycle(true)
    val syncing by library.syncing.collectAsStateWithLifecycle()
    val hasSynced by library.hasSynced.collectAsStateWithLifecycle()
    val error by library.error.collectAsStateWithLifecycle()

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            HeaderBand {
                Row(
                    Modifier.fillMaxWidth().height(Dimens.header).padding(horizontal = Dimens.screen),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("AnymeX", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TypeToggle(current, onSelect = { app.currentType.value = it })
                }
                ScrollableTabRow(
                    selectedTabIndex = pager.currentPage,
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.primary,
                    edgePadding = 4.dp,
                    divider = {},
                ) {
                    ListFilter.entries.forEachIndexed { i, f ->
                        Tab(
                            selected = pager.currentPage == i,
                            onClick = { scope.launch { pager.animateScrollToPage(i, animationSpec = Motion.spec()) } },
                            text = { Text(f.label(current), style = MaterialTheme.typography.labelLarge) },
                            selectedContentColor = MaterialTheme.colorScheme.onSurface,
                            unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            AnimatedVisibility(!online, enter = expandVertically(Motion.spec()), exit = shrinkVertically(Motion.spec())) {
                Notice("Offline · changes will sync when you're back online")
            }
            AnimatedVisibility(online && error != null, enter = expandVertically(Motion.spec()), exit = shrinkVertically(Motion.spec())) {
                Notice(error.orEmpty())
            }
            run {
                val shownType = current
                HorizontalPager(state = pager, beyondViewportPageCount = 1, modifier = Modifier.fillMaxSize()) { page ->
                    val filter = ListFilter.entries[page]
                    val entries by remember(shownType, filter) { library.entries(shownType, filter) }
                        .collectAsStateWithLifecycle(null)
                    PullToRefreshBox(isRefreshing = syncing, onRefresh = { library.sync() }, modifier = Modifier.fillMaxSize()) {
                        val list = entries
                        when {
                            list == null || (list.isEmpty() && !hasSynced) -> LazyColumn(Modifier.fillMaxSize()) {
                                item { SkeletonRows() }
                            }
                            list.isEmpty() -> EmptyState(filter.label(shownType), onSearch)
                            else -> LazyColumn(Modifier.fillMaxSize()) {
                                item {
                                    Text(
                                        "${list.size} ${if (list.size == 1) "entry" else "entries"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                    )
                                }
                                items(list, key = { it.malId }) { e ->
                                    EntryRow(
                                        e = e,
                                        type = shownType,
                                        onOpen = { onOpen(shownType, e.malId) },
                                        onEdit = { onEdit(shownType, e.malId) },
                                        onPlus = {
                                            scope.launch {
                                                val prev = library.increment(shownType, e.malId) ?: return@launch
                                                snackbar.currentSnackbarData?.dismiss()
                                                val r = snackbar.showSnackbar(
                                                    "${e.title} · ${shownType.unit()} ${prev.progress + 1}",
                                                    actionLabel = "Undo",
                                                )
                                                if (r == SnackbarResult.ActionPerformed) library.restore(prev)
                                            }
                                        },
                                        modifier = Modifier.animateItem(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(12.dp))
    }
}

@Composable
private fun Notice(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = Dimens.screen, vertical = 8.dp),
    )
}

@Composable
private fun EmptyState(tab: String, onSearch: () -> Unit) {
    // Scrollable so pull-to-refresh still works.
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Column(
                Modifier.fillMaxWidth().padding(top = 120.dp, start = 32.dp, end = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Nothing in $tab yet", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Find something to add in Search.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onSearch) { Text("Search") }
            }
        }
    }
}

@Composable
private fun EntryRow(
    e: EntryEntity,
    type: MediaType,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Row(Modifier.fillMaxWidth().height(Dimens.rowHeight).clickable(onClick = onOpen)) {
            Cover(
                e.cover,
                Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp).width(Dimens.coverWidth - 8.dp).fillMaxHeight()
                    .sharedCover(type, e.malId),
            )
            Column(Modifier.weight(1f).fillMaxHeight().padding(start = 14.dp, top = 14.dp, bottom = 14.dp)) {
                Text(e.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(Modifier.padding(top = 4.dp)) {
                    Text(
                        e.meta, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
                    )
                    if (e.airing) {
                        Text(
                            if (type == MediaType.Anime) "Airing" else "Publishing",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                ProgressBar(if (e.total > 0) e.progress / e.total.toFloat() else 0f)
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (e.score > 0) {
                        Icon(Icons.Filled.Star, contentDescription = "Score", modifier = Modifier.size(16.dp))
                        Text(" ${e.score}", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.weight(1f))
                    AnimatedContent(
                        targetState = e.progress,
                        transitionSpec = {
                            (slideInVertically(Motion.spec()) { it } + fadeIn(Motion.spec())) togetherWith
                                (slideOutVertically(Motion.spec()) { -it } + fadeOut(Motion.spec()))
                        },
                        label = "progress",
                    ) { p ->
                        Text("$p", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    }
                    Text(
                        " / ${if (e.total > 0) e.total else "??"} ${type.unit()}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Column(
                Modifier.fillMaxHeight().padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            ) {
                RoundIconButton(Icons.Filled.Edit, "Edit ${e.title}", onEdit)
                RoundIconButton(
                    Icons.Filled.Add, "Add one ${type.unit()}", onPlus,
                    enabled = e.total == 0 || e.progress < e.total,
                    accent = true,
                )
            }
        }
    }
}
