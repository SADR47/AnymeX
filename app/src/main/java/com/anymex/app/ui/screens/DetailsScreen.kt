package com.anymex.app.ui.screens

import coil.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.FilterQuality

import com.anymex.app.UndoEvent
import com.anymex.app.ui.StatusBar
import com.anymex.app.ui.rememberHaptics
import com.anymex.app.ui.GlyphButton
import com.anymex.app.ui.Glyph
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import kotlinx.coroutines.delay

import com.anymex.app.ui.sharedContainer
import com.anymex.app.ui.appBackground
import com.anymex.app.ui.RoundIconButton
import com.anymex.app.ui.Motion
import androidx.compose.animation.animateContentSize
import androidx.compose.material.icons.rounded.Remove

import com.anymex.app.ui.StatusChip
import com.anymex.app.ui.PlusButton
import com.anymex.app.ui.RollingNumber
import com.anymex.app.ui.glass
import com.anymex.app.ui.sharedCover
import android.os.Build
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer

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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Star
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
import kotlinx.coroutines.flow.first

@OptIn(ExperimentalLayoutApi::class, androidx.compose.animation.ExperimentalAnimationApi::class)
@Composable
fun DetailsScreen(
    app: AnymeXApp,
    type: MediaType,
    id: Long,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onOpen: (MediaType, Long) -> Unit = { _, _ -> },
) {
    val library = app.library
    val scope = rememberCoroutineScope()
    val entryRaw by remember(type, id) { library.entry(type, id) }.collectAsStateWithLifecycle(null)
    // A removed title counts as not in the list (shows "Add to list" again).
    val entry = entryRaw?.takeIf { it.status != com.anymex.app.data.local.STATUS_REMOVED }
    val haptics = rememberHaptics()
    // Shows what we have at once (memory, then the copy on the phone), then refreshes quietly.
    var node by remember { mutableStateOf(library.cachedDetails(type, id)) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(type, id) {
        if (node == null) node = library.storedDetails(type, id)
        try {
            node = library.details(type, id)
        } catch (_: IOException) {
            if (node == null) error = "Couldn't load details. Check your connection."
        }
    }

    val n = node
    val e = entry
    val title = n?.title ?: e?.title.orEmpty()
    val cover = n?.picture?.large ?: e?.cover ?: n?.cover
    var recommending by remember { mutableStateOf(false) }
    if (recommending) RecommendDialog(app, title) { recommending = false }

    // Full screen while reading about a title.
    DisposableEffect(Unit) {
        StatusBar.hide()
        onDispose { StatusBar.show() }
    }
    // The heavy parts (genres, info, related, synopsis) are only built once the page has finished opening,
    // so no frame of the opening animation has to lay them out.
    val navScope = com.anymex.app.ui.LocalNavScope.current
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val t = navScope?.transition
        if (t != null) {
            kotlinx.coroutines.withTimeoutOrNull(700) {
                snapshotFlow { t.currentState == androidx.compose.animation.EnterExitState.Visible && !t.isRunning }
                    .first { it }
            }
        } else {
            delay(320)
        }
        ready = true
    }
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val haptics = rememberHaptics()

    val info: @Composable ColumnScope.() -> Unit = {
        // Cover beside title and facts.
        Row {
            Cover(cover, Modifier.width(Dimens.posterLarge).aspectRatio(0.7f), RoundedCornerShape(16.dp))
            Column(Modifier.weight(1f).padding(start = Dimens.gapL)) {
                Text(title, style = MaterialTheme.typography.headlineSmall, maxLines = 4, overflow = TextOverflow.Ellipsis)
                e?.let { StatusChip(it.status, Modifier.padding(top = Dimens.gapS)) }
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
                            if (total > 0) "$total ${if (type == MediaType.Anime) "Episodes" else "Chapters"}" else null,
                            n.statusLabel(),
                        ).joinToString(" · ").ifBlank { null },
                        n.creators(),
                    )
                    Column(Modifier.padding(top = Dimens.gapS), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        facts.forEach {
                            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        AnimatedVisibility(ready && n != null && n.genres.isNotEmpty(), enter = fadeIn(Motion.spec())) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.gapS), verticalArrangement = Arrangement.spacedBy(Dimens.gapS)) {
                n?.genres.orEmpty().forEach { g ->
                    Text(
                        g.name, style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.pill()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapS)) {
            RatingTile("MAL score", n?.mean?.let { String.format(Locale.US, "%.2f", it) } ?: "–", n?.rank?.let { "#$it" }, Modifier.weight(1f))
            RatingTile("Your score", e?.score?.takeIf { it > 0 }?.toString() ?: "–", null, Modifier.weight(1f))
        }
    }

    val more: @Composable ColumnScope.() -> Unit = {
        if (e != null) {
            ProgressCard(
                e, type,
                onPlus = {
                    scope.launch {
                        val updated = library.increment(type, id)
                        if (updated != null && updated.status != e.status) {
                            app.undo.tryEmit(UndoEvent("Marked as ${statusName(updated.status)}") {
                                library.save(type, id, e.status, e.progress, e.score)
                            })
                        }
                    }
                },
                onMinus = { library.save(type, id, e.status, e.progress - 1, e.score) },
            )
        } else if (n != null) {
            PillButton(
                "Add to list",
                onClick = {
                    haptics.confirm()
                    library.add(type, n)
                },
                modifier = Modifier.fillMaxWidth(), icon = Icons.Rounded.Add, accent = true,
            )
        }

        AnimatedVisibility(ready, enter = fadeIn(Motion.spec())) {
            n?.synopsis?.takeIf { it.isNotBlank() }?.let {
                Column {
                    SectionHeader("Synopsis", inset = false)
                    // First paragraph only, without MAL's "[Written by ...]" credit; tap to read the rest.
                    val paragraphs = remember(it) {
                        it.split("\n").map { p -> p.trim() }
                            .filter { p -> p.isNotBlank() && !p.startsWith("[Written by") && !p.startsWith("(Source:") }
                    }
                    var open by remember { mutableStateOf(false) }
                    Text(
                        if (open) paragraphs.joinToString("\n\n") else paragraphs.firstOrNull().orEmpty(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                        modifier = Modifier.animateContentSize(Motion.soft()),
                    )
                    if (paragraphs.size > 1) {
                        // Its own line under the text (not inside the growing block), so it is never clipped.
                        Text(
                            if (open) "Show less" else "Read more",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(top = Dimens.gapS).clip(RoundedCornerShape(50))
                                .clickable { open = !open }.padding(vertical = 6.dp),
                        )
                    }
                }
            }
        }
        if (ready && n != null) {
            InfoCard(n, type)
            RelatedRows(n, type, onOpen)
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }

    Box(Modifier.fillMaxSize().sharedContainer("card-${type.name}-$id").appBackground()) {
        CoverGlow(cover)
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(
                "",
                onBack = onBack,
            )
            val pane = Modifier.padding(start = Dimens.screen, end = Dimens.screen, top = Dimens.gapS, bottom = Dimens.section)
            val gap = Arrangement.spacedBy(Dimens.gapM)
            if (landscape) {
                // Sideways: the title on the left, progress and synopsis on the right, each scrolling on its own.
                Row(Modifier.fillMaxSize().navigationBarsPadding()) {
                    Column(Modifier.weight(0.45f).fillMaxHeight().verticalScroll(rememberScrollState()).then(pane), verticalArrangement = gap, content = info)
                    Column(Modifier.weight(0.55f).fillMaxHeight().verticalScroll(rememberScrollState()).then(pane), verticalArrangement = gap, content = more)
                }
            } else {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().then(pane),
                    verticalArrangement = gap,
                ) {
                    info()
                    more()
                    if (e != null) Spacer(Modifier.height(72.dp))
                }
            }
        }
        // Edit and Remove sit at the bottom, in reach of the thumb.
        if (e != null) {
            var confirmRemove by remember { mutableStateOf(false) }
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
                    .padding(horizontal = Dimens.screen, vertical = Dimens.gapM),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.gapM),
            ) {
                PillButton("Edit", onClick = onEdit, modifier = Modifier.weight(1f), icon = Icons.Rounded.Edit, accent = true)
                RoundIconButton(Icons.Rounded.Delete, "Remove from list", { confirmRemove = true })
            }
            if (confirmRemove) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { confirmRemove = false },
                    title = { Text("Remove ${e.title}?") },
                    text = { Text("It comes off your list, along with your progress and score.") },
                    confirmButton = {
                        androidx.compose.material3.TextButton(onClick = {
                            confirmRemove = false
                            haptics.heavy()
                            library.remove(type, id)
                        }) { Text("Remove") }
                    },
                    dismissButton = { androidx.compose.material3.TextButton(onClick = { confirmRemove = false }) { Text("Cancel") } },
                )
            }
        }
    }
}

/** The cover, heavily blurred and faded into the page, so each title tints its own screen. */
/** The cover, heavily blurred and faded into the page, so each title tints its own screen. */
@Composable
private fun CoverGlow(url: String?) {
    if (url == null) return
    val bg = MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxWidth().height(440.dp)) {
        // A tiny copy of the cover stretched up looks just like a heavy blur but costs nothing to draw,
        // and works on every Android version.
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current).data(url).size(24).build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.Low,
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 0.6f },
        )
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(bg.copy(alpha = 0.15f), bg.copy(alpha = 0.7f), bg))))
    }
}

@Composable
private fun RatingTile(label: String, value: String, extra: String?, modifier: Modifier) {
    Column(modifier.glass(RoundedCornerShape(Dimens.cardRadius)).padding(horizontal = Dimens.gapL, vertical = 14.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            Icon(Icons.Rounded.Star, null, tint = Color(0xFFFFC857), modifier = Modifier.size(Dimens.glyph))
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

/** Glass stepper: minus, the episode count rolling, and the liquid plus. */
@Composable
private fun ProgressCard(e: EntryEntity, type: MediaType, onPlus: () -> Unit, onMinus: () -> Unit) {
    val done = e.total > 0 && e.progress >= e.total
    val fraction = if (e.total > 0) e.progress / e.total.toFloat() else 0f
    Row(
        Modifier.fillMaxWidth().glass(RoundedCornerShape(Dimens.cardRadius)).padding(horizontal = Dimens.gapM, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphButton(Glyph.Minus, "One less", onMinus, enabled = e.progress > 0)
        Column(Modifier.weight(1f).padding(horizontal = Dimens.gapM), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val grey = MaterialTheme.colorScheme.onSurfaceVariant
                Text(if (type == MediaType.Anime) "Episode " else "Chapter ", style = MaterialTheme.typography.bodyMedium, color = grey)
                RollingNumber(e.progress, MaterialTheme.typography.titleMedium)
                Text(" of ${if (e.total > 0) e.total else "?"}", style = MaterialTheme.typography.bodyMedium, color = grey)
            }
            ProgressBar(fraction, Modifier.padding(top = Dimens.gapS))
            if (done) {
                Text("Completed", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(top = 6.dp))
            }
        }
        PlusButton(
            "Add one ${type.unit()}", onPlus,
            fraction = fraction,
            enabled = !done,
            completes = e.total > 0 && e.progress + 1 >= e.total,
            done = done,
        )
    }
}

/** Everything else worth knowing about a title, as label and value rows in one card. */
@Composable
private fun InfoCard(n: Node, type: MediaType) {
    val rows = remember(n, type) { infoRows(n, type) }
    if (rows.isEmpty()) return
    Column {
        SectionHeader("Info", inset = false)
        Column(
            Modifier.fillMaxWidth().glass(RoundedCornerShape(Dimens.cardRadius))
                .padding(horizontal = Dimens.gapL, vertical = 6.dp),
        ) {
            rows.forEachIndexed { i, (label, value) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    Text(
                        label, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(116.dp),
                    )
                    Text(value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                }
                if (i < rows.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
            }
        }
    }
}

/** Sequels, prequels and adaptations (anime and manga), then what fans recommend. */
@Composable
private fun RelatedRows(n: Node, type: MediaType, onOpen: (MediaType, Long) -> Unit) {
    val related = remember(n) {
        (n.relatedAnime.map { MediaType.Anime to it } + n.relatedManga.map { MediaType.Manga to it })
            .distinctBy { (t, r) -> "${t.name}-${r.node.id}" }
    }
    if (related.isNotEmpty()) {
        Column {
            SectionHeader("Related", inset = false)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(Dimens.gapM)) {
                items(related, key = { (t, r) -> "${t.name}-${r.node.id}" }) { (t, r) ->
                    Poster(
                        r.node.cover, r.node.title,
                        listOfNotNull(r.relation, if (t != type) t.name else null).joinToString(" · ").ifBlank { null },
                        onClick = { onOpen(t, r.node.id) },
                    )
                }
            }
        }
    }
    if (n.recommendations.isNotEmpty()) {
        Column {
            SectionHeader("Fans also like", inset = false)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(Dimens.gapM)) {
                items(n.recommendations, key = { it.node.id }) { r ->
                    Poster(r.node.cover, r.node.title, null, onClick = { onOpen(type, r.node.id) })
                }
            }
        }
    }
}

private fun String.cap() = replaceFirstChar { it.uppercase() }

private fun infoRows(n: Node, type: MediaType): List<Pair<String, String>> = buildList {
    val anime = type == MediaType.Anime
    n.altTitles?.en?.takeIf { it.isNotBlank() && it != n.title }?.let { add("English" to it) }
    n.altTitles?.ja?.takeIf { it.isNotBlank() }?.let { add("Japanese" to it) }
    n.mediaType?.let { com.anymex.app.data.remote.prettyType(it) }?.let { add("Type" to it) }
    if (anime) {
        n.numEpisodes?.takeIf { it > 0 }?.let { add("Episodes" to "$it") }
        n.episodeSeconds?.takeIf { it > 0 }?.let { s ->
            val m = s / 60
            add("Length" to if (m >= 60) "${m / 60} h ${m % 60} min per episode" else "$m min per episode")
        }
    } else {
        n.numVolumes?.takeIf { it > 0 }?.let { add("Volumes" to "$it") }
        n.numChapters?.takeIf { it > 0 }?.let { add("Chapters" to "$it") }
    }
    n.statusLabel()?.let { add("Status" to it) }
    dateRange(n.startDate, n.endDate, n.airing)?.let { add((if (anime) "Aired" else "Published") to it) }
    if (anime) {
        n.startSeason?.let { s -> listOfNotNull(s.season?.cap(), s.year?.toString()).joinToString(" ") }
            ?.takeIf { it.isNotBlank() }?.let { add("Season" to it) }
        n.broadcast?.takeIf { !it.day.isNullOrBlank() && n.airing }?.let { b ->
            add("Broadcast" to "${b.day!!.cap()}s" + (b.time?.let { " at $it (JST)" } ?: ""))
        }
        n.studios.map { it.name }.filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }
            ?.let { add((if (it.size > 1) "Studios" else "Studio") to it.joinToString(", ")) }
        n.source?.takeIf { it.isNotBlank() && it != "unknown" }?.let { add("Source" to prettySource(it)) }
        n.rating?.let(::prettyRating)?.let { add("Rating" to it) }
    } else {
        n.authors.map { listOfNotNull(it.node.firstName, it.node.lastName).filter { s -> s.isNotBlank() }.joinToString(" ") }
            .filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }
            ?.let { add((if (it.size > 1) "Authors" else "Author") to it.joinToString(", ")) }
        n.serialization.map { it.node.name }.filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }
            ?.let { add("Magazine" to it.joinToString(", ")) }
    }
    n.rank?.let { add("Rank" to "#$it") }
    n.popularity?.let { add("Popularity" to "#$it") }
    n.members?.takeIf { it > 0 }?.let { add("Members" to compact(it)) }
}

private val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** "2023-09-29" → "Sep 29, 2023"; "2023-09" → "Sep 2023"; "2023" stays. */
private fun prettyDate(d: String?): String? {
    if (d.isNullOrBlank()) return null
    val p = d.split("-")
    val year = p.getOrNull(0) ?: return null
    val month = p.getOrNull(1)?.toIntOrNull()?.let { months.getOrNull(it - 1) }
    val day = p.getOrNull(2)?.toIntOrNull()
    return when {
        month != null && day != null -> "$month $day, $year"
        month != null -> "$month $year"
        else -> year
    }
}

private fun dateRange(start: String?, end: String?, ongoing: Boolean): String? {
    val s = prettyDate(start) ?: return null
    val e = prettyDate(end)
    return when {
        e == null && ongoing -> "Since $s"
        e == null || e == s -> s
        else -> "$s – $e"
    }
}

private fun prettySource(s: String): String = when (s) {
    "4_koma_manga" -> "4-koma manga"
    else -> s.replace('_', ' ').cap()
}

private fun prettyRating(r: String): String? = when (r) {
    "g" -> "G · All ages"
    "pg" -> "PG · Children"
    "pg_13" -> "PG-13 · Teens 13 and up"
    "r" -> "R · 17 and up"
    "r+" -> "R+ · Mild nudity"
    "rx" -> "Rx · Adults only"
    else -> null
}

private fun compact(n: Int): String = when {
    n >= 1_000_000 -> String.format(Locale.US, "%.1fM", n / 1_000_000.0)
    n >= 1_000 -> String.format(Locale.US, "%.1fK", n / 1_000.0)
    else -> "$n"
}
