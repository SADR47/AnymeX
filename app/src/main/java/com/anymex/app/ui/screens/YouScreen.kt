package com.anymex.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anymex.app.AnymeXApp
import com.anymex.app.data.ListFilter
import com.anymex.app.data.MediaType
import com.anymex.app.data.Progress
import com.anymex.app.data.label
import com.anymex.app.data.local.EntryEntity
import com.anymex.app.data.local.STATUS_REMOVED
import com.anymex.app.data.malStatus
import com.anymex.app.data.remote.Me
import com.anymex.app.ui.AnimatedCount
import com.anymex.app.ui.Avatar
import com.anymex.app.ui.Dimens
import com.anymex.app.ui.HeaderBand
import com.anymex.app.ui.LocalBarPadding
import com.anymex.app.ui.Motion
import com.anymex.app.ui.Poster
import com.anymex.app.ui.PosterRow
import com.anymex.app.ui.RoundIconButton
import com.anymex.app.ui.ScreenHeader
import com.anymex.app.ui.SectionHeader
import com.anymex.app.ui.TypeToggle
import com.anymex.app.ui.appBackground
import com.anymex.app.ui.contentWidth
import com.anymex.app.ui.glass
import com.anymex.app.ui.rememberAutoHideStatusBar
import com.anymex.app.ui.rememberHaptics
import com.anymex.app.ui.sharedContainer
import com.anymex.app.ui.squish
import com.anymex.app.ui.statusStyle
import com.anymex.app.ui.pill
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import java.util.Locale
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.ui.graphics.Color

/** Who you are and your numbers: anime, manga or both — whatever is in your list. */
@Composable
fun YouScreen(
    app: AnymeXApp,
    onOpen: (MediaType, Long) -> Unit,
    onSettings: () -> Unit,
    onProfile: () -> Unit,
) {
    val library = app.library
    val you = rememberYou(app)
    val allOrNull by library.allState.collectAsStateWithLifecycle()
    val all = allOrNull.orEmpty().filter { it.status != STATUS_REMOVED }
    val anime = remember(all) { all.filter { it.type == MediaType.Anime.name } }
    val manga = remember(all) { all.filter { it.type == MediaType.Manga.name } }
    val watching = remember(all) {
        all.filter { it.status == "watching" || it.status == "reading" }.sortedByDescending { it.updatedAt.orEmpty() }
    }
    val genres = rememberGenreCounts(app, all)
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberHaptics()
    val openStatus: (MediaType, ListFilter) -> Unit = { t, f ->
        haptics.tap()
        app.currentType.value = t
        app.libraryFilter.value = f
    }

    LazyColumn(
        Modifier.fillMaxSize().contentWidth(),
        contentPadding = PaddingValues(bottom = LocalBarPadding.current + Dimens.section),
    ) {
        item {
            HeaderBand {
                Row(
                    Modifier.padding(horizontal = Dimens.screen, vertical = Dimens.gapS).fillMaxWidth()
                        .squish(interaction, 0.97f)
                        .glass(RoundedCornerShape(24.dp))
                        .clickable(interaction, indication = null) {
                            haptics.tap()
                            onProfile()
                        }
                        .padding(Dimens.gapL),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(you.name, you.picture, Dimens.avatarL)
                    Column(Modifier.weight(1f).padding(horizontal = Dimens.gapM)) {
                        Text(you.name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Badge(you)
                    }
                    RoundIconButton(Icons.Rounded.Settings, "Settings", onSettings)
                }
            }
        }
        if (all.isEmpty() && allOrNull != null) {
            item {
                Text(
                    "Your stats show up here once something is in your list.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Dimens.screen, vertical = Dimens.section),
                )
            }
        }
        if (watching.isNotEmpty()) {
            item {
                SectionHeader("Currently Watching", trailing = "${watching.size}")
                PosterRow {
                    items(watching, key = { "${it.type}-${it.malId}" }) { e ->
                        val t = runCatching { MediaType.valueOf(e.type) }.getOrDefault(MediaType.Anime)
                        val unit = if (t == MediaType.Anime) "Ep" else "Ch"
                        Poster(e.cover, e.title, "$unit ${e.progress}" + if (e.total > 0) " / ${e.total}" else "", onClick = { onOpen(t, e.malId) })
                    }
                }
            }
        }
        if (anime.isNotEmpty()) {
            item {
                SectionHeader("Anime", trailing = "${anime.size} ${if (anime.size == 1) "Title" else "Titles"}")
                StatRow(
                    listOf(
                        "${you.episodes}" to "Episodes",
                        String.format(Locale.US, "%.1f", you.days) to "Days",
                        meanText(you.animeMean) to "Mean Score",
                    ),
                )
                StatusList(anime, MediaType.Anime) { openStatus(MediaType.Anime, it) }
            }
        }
        if (manga.isNotEmpty()) {
            item {
                val scored = manga.filter { it.score > 0 }
                SectionHeader("Manga", trailing = "${manga.size} ${if (manga.size == 1) "Title" else "Titles"}")
                StatRow(
                    listOf(
                        "${manga.sumOf { it.progress }}" to "Chapters",
                        "${manga.count { it.status == "completed" }}" to "Completed",
                        meanText(if (scored.isEmpty()) 0.0 else scored.map { it.score }.average()) to "Mean Score",
                    ),
                )
                StatusList(manga, MediaType.Manga) { openStatus(MediaType.Manga, it) }
            }
        }
        if (genres.isNotEmpty()) {
            item {
                SectionHeader("Top Genres")
                BarList(genres.take(6).map { (name, n) -> Triple(name, n, MaterialTheme.colorScheme.onSurface) }, onClick = null)
            }
        }
    }
}

private fun meanText(v: Double) = if (v > 0) String.format(Locale.US, "%.2f", v) else "–"

/** Your page: friends, and your Journey — what you finished, year by year. */
@Composable
fun ProfileScreen(
    app: AnymeXApp,
    onBack: () -> Unit,
    onOpen: (MediaType, Long) -> Unit,
    onFriends: () -> Unit,
    onFriend: (String) -> Unit,
) {
    val library = app.library
    val you = rememberYou(app)
    val allOrNull by library.allState.collectAsStateWithLifecycle()
    val all = allOrNull.orEmpty().filter { it.status != STATUS_REMOVED }
    val friends by remember { app.social.friends() }.collectAsStateWithLifecycle(emptyList())
    val years = remember(all) { journey(all) }

    LazyColumn(
        Modifier.fillMaxSize().contentWidth(),
        contentPadding = PaddingValues(bottom = Dimens.section),
    ) {
        item { ScreenHeader("Profile", onBack = onBack) }
        item {
            Column(Modifier.fillMaxWidth().padding(top = Dimens.gapS), horizontalAlignment = Alignment.CenterHorizontally) {
                Avatar(you.name, you.picture, 88.dp)
                Text(you.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = Dimens.gapM))
                Badge(you)
            }
        }
        item {
            SectionHeader("Friends", action = if (friends.isEmpty()) null else "See All", onAction = onFriends)
            if (friends.isEmpty()) {
                Row(
                    Modifier.padding(horizontal = Dimens.screen).fillMaxWidth().glass(RoundedCornerShape(Dimens.cardRadius))
                        .clickable(onClick = onFriends).padding(Dimens.gapL),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(Dimens.icon).pill(selected = true, shape = CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.PersonAdd, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(Dimens.glyph))
                    }
                    Column(Modifier.weight(1f).padding(horizontal = Dimens.gapM)) {
                        Text("Follow Friends", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "See what people you follow on MyAnimeList are watching.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight, null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(Dimens.glyph),
                    )
                }
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Dimens.screen),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.gapM),
                ) {
                    item {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(64.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onFriends),
                        ) {
                            Box(Modifier.size(Dimens.avatarL).pill(shape = CircleShape), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.PersonAdd, "Follow someone", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(Dimens.glyph))
                            }
                            Text("Follow", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                    items(friends, key = { it.id }) { p ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(64.dp).clip(RoundedCornerShape(12.dp)).clickable { onFriend(p.id) },
                        ) {
                            Avatar(p.name, p.avatarUrl, Dimens.avatarL)
                            Text(p.name, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
        }
        item {
            SectionHeader("Journey")
            Text(
                "What you completed, by the year you marked it done.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = Dimens.screen, end = Dimens.screen, bottom = Dimens.gapM),
            )
            if (years.isEmpty()) {
                Text(
                    "Finish something and it shows up here.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = Dimens.screen),
                )
            }
        }
        itemsIndexed(years, key = { _, y -> y.year }) { i, y ->
            JourneyYear(y, first = i == 0, last = i == years.lastIndex, onOpen = onOpen)
        }
    }
}

/** Genres of the titles in your list, from title info already saved on the phone (no network). */
@Composable
private fun rememberGenreMap(app: AnymeXApp, entries: List<EntryEntity>): Map<String, List<String>> {
    val keys = remember(entries) { entries.map { it.type to it.malId } }
    val map by produceState(emptyMap<String, List<String>>(), keys) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            keys.mapNotNull { (t, id) ->
                val type = runCatching { MediaType.valueOf(t) }.getOrNull() ?: return@mapNotNull null
                val node = app.library.cachedDetails(type, id) ?: app.library.storedDetails(type, id)
                node?.let { "$t-$id" to it.genres.map { g -> g.name }.filter { n -> n.isNotBlank() } }
            }.toMap()
        }
    }
    return map
}

/** Most common genres across what you've watched or read (planned titles left out), most first. */
@Composable
private fun rememberGenreCounts(app: AnymeXApp, all: List<EntryEntity>): List<Pair<String, Int>> {
    val seen = remember(all) { all.filter { !it.status.startsWith("plan_to") } }
    val map = rememberGenreMap(app, seen)
    return remember(map) {
        map.values.flatten().groupingBy { it }.eachCount().toList().sortedByDescending { it.second }
    }
}

private class JourneyYearData(val year: Int, val items: List<EntryEntity>) {
    val anime = items.count { it.type == MediaType.Anime.name }
    val manga = items.size - anime
}

private fun journey(all: List<EntryEntity>): List<JourneyYearData> {
    val zone = java.time.ZoneId.systemDefault()
    return all.filter { it.status == "completed" }
        .mapNotNull { e -> Progress.parseTime(e.updatedAt)?.let { it.atZone(zone).year to e } }
        .groupBy({ it.first }, { it.second })
        .map { (year, list) -> JourneyYearData(year, list.sortedByDescending { it.updatedAt.orEmpty() }) }
        .sortedByDescending { it.year }
}

/** One year on the timeline: a dot on the line, the year, what you finished, and their covers. */
@Composable
private fun JourneyYear(y: JourneyYearData, first: Boolean, last: Boolean, onOpen: (MediaType, Long) -> Unit) {
    val line = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val dot = MaterialTheme.colorScheme.onPrimaryContainer
    // The line and dot are drawn on the row itself (a poster row can't be asked for its height in advance).
    Row(
        Modifier.fillMaxWidth().padding(start = Dimens.screen).drawBehind {
                val x = 10.dp.toPx()
                val dotY = 12.dp.toPx()
                if (!first) drawLine(line, Offset(x, 0f), Offset(x, dotY), 2.dp.toPx())
                if (!last) drawLine(line, Offset(x, dotY), Offset(x, size.height), 2.dp.toPx())
                drawCircle(dot.copy(alpha = 0.25f), 8.dp.toPx(), Offset(x, dotY))
                drawCircle(dot, 4.dp.toPx(), Offset(x, dotY))
            },
    ) {
        Spacer(Modifier.width(20.dp))
        Column(Modifier.weight(1f).padding(start = Dimens.gapM, bottom = Dimens.section)) {
            Text("${y.year}", style = MaterialTheme.typography.titleLarge)
            Text(
                listOfNotNull(
                    "${y.items.size} Finished",
                    if (y.anime > 0 && y.manga > 0) "${y.anime} Anime · ${y.manga} Manga" else null,
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = Dimens.gapM),
            )
            LazyRow(
                contentPadding = PaddingValues(end = Dimens.screen),
                horizontalArrangement = Arrangement.spacedBy(Dimens.gapS),
            ) {
                items(y.items, key = { "${it.type}-${it.malId}" }) { e ->
                    val t = runCatching { MediaType.valueOf(e.type) }.getOrDefault(MediaType.Anime)
                    Poster(e.cover, e.title, null, onClick = { onOpen(t, e.malId) }, width = 84.dp)
                }
            }
        }
    }
}



/** Name, picture and totals: MAL's own numbers when signed in, worked out from the list for guests. */
private class You(
    val name: String,
    val picture: String?,
    val guest: Boolean,
    val since: String?,
    val episodes: Int,
    val days: Double,
    val mean: Double,
    val animeMean: Double,
)

@Composable
private fun rememberYou(app: AnymeXApp): You {
    val library = app.library
    val guest by app.authStore.isGuest.collectAsStateWithLifecycle(false)
    val guestName by app.authStore.guestName.collectAsStateWithLifecycle("You")
    val guestPicture by app.authStore.guestPicture.collectAsStateWithLifecycle(null)
    var me by remember { mutableStateOf<Me?>(library.cachedProfile()) }
    LaunchedEffect(guest) { if (!guest) runCatching { library.profile() }.getOrNull()?.let { me = it } }
    val allOrNull by library.allState.collectAsStateWithLifecycle()
    val all = allOrNull.orEmpty().filter { it.status != STATUS_REMOVED }
    val localEpisodes = all.filter { it.type == MediaType.Anime.name }.sumOf { it.progress }
    val scored = all.filter { it.score > 0 }
    val stats = me?.stats.takeIf { !guest }
    return You(
        name = if (guest) guestName else me?.name ?: "You",
        picture = if (guest) guestPicture else me?.picture,
        guest = guest,
        since = me?.joinedAt?.take(4)?.takeIf { !guest },
        episodes = stats?.episodes ?: localEpisodes,
        days = stats?.days ?: (localEpisodes * 24 / 1440.0),
        mean = stats?.meanScore ?: (if (scored.isEmpty()) 0.0 else scored.map { it.score }.average()),
        animeMean = stats?.meanScore ?: scored.filter { it.type == MediaType.Anime.name }.map { it.score }.let { if (it.isEmpty()) 0.0 else it.average() },
    )
}

@Composable
private fun Badge(you: You) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        Text(
            if (you.guest) "Guest" else "MyAnimeList",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.pill(selected = true).padding(horizontal = 8.dp, vertical = 3.dp),
        )
        if (you.since != null) {
            Text("  Since ${you.since}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Big numbers side by side, no boxes. */
@Composable
private fun StatRow(stats: List<Pair<String, String>>) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Dimens.screen, vertical = Dimens.gapS)) {
        stats.forEach { (value, label) ->
            Column(Modifier.weight(1f)) {
                Text(value, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
                Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

/**
 * Your list as a ring split by status, the total in the middle, and a legend beside it.
 * Tap a status (in the ring or the legend) to open it in My list.
 */
@Composable
private fun StatusList(entries: List<EntryEntity>, type: MediaType, onStatus: (ListFilter) -> Unit) {
    val c = MaterialTheme.colorScheme
    val parts = ListFilter.entries.map { f ->
        val s = f.malStatus(type)
        Triple(f, entries.count { it.status == s }, statusStyle(s).let { it.first to it.second })
    }
    val total = parts.sumOf { it.second }.coerceAtLeast(1)
    // Grow the ring in once, the first time it shows.
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(Unit) { sweep.animateTo(1f, tween(700, easing = Motion.easing)) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Dimens.screen, vertical = Dimens.gapM),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(132.dp).pointerInput(parts) {
                detectTapGestures { p ->
                    // Which slice was tapped, by its angle from the top.
                    val dx = p.x - size.width / 2f
                    val dy = p.y - size.height / 2f
                    var a = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                    if (a < 0) a += 360f
                    var acc = 0f
                    for ((f, n, _) in parts) {
                        acc += n * 360f / total
                        if (n > 0 && a <= acc) { onStatus(f); break }
                    }
                }
            },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val w = 14.dp.toPx()
                val box = Size(size.width - w, size.height - w)
                val tl = Offset(w / 2, w / 2)
                drawArc(c.onSurface.copy(alpha = 0.06f), 0f, 360f, false, tl, box, style = Stroke(w))
                val gap = if (parts.count { it.second > 0 } > 1) 3f else 0f
                var start = -90f
                parts.forEach { (_, n, style) ->
                    if (n == 0) return@forEach
                    val full = n * 360f / total
                    val s = (full - gap).coerceAtLeast(0.5f) * sweep.value
                    drawArc(style.second, start + gap / 2, s, false, tl, box, style = Stroke(w, cap = StrokeCap.Butt))
                    start += full * sweep.value
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${entries.size}", style = MaterialTheme.typography.headlineSmall)
                Text("Titles", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
            }
        }
        Column(Modifier.weight(1f).padding(start = Dimens.gapL)) {
            parts.forEach { (f, n, style) ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onStatus(f) }.padding(vertical = 6.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(if (n > 0) style.second else c.onSurface.copy(alpha = 0.15f)))
                    Text(
                        f.label(type), style = MaterialTheme.typography.bodyMedium, maxLines = 1,
                        color = if (n > 0) c.onSurface else c.onSurfaceVariant,
                        modifier = Modifier.weight(1f).padding(start = Dimens.gapS),
                    )
                    Text("$n", style = MaterialTheme.typography.labelLarge, color = if (n > 0) c.onSurface else c.onSurfaceVariant)
                }
            }
        }
    }
}

/** Label, count and a thin bar for each row; bars are relative to the biggest. */
@Composable
private fun BarList(rows: List<Triple<String, Int, Color>>, onClick: ((Int) -> Unit)?) {
    val max = rows.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
    Column(Modifier.padding(horizontal = Dimens.screen, vertical = Dimens.gapS)) {
        rows.forEachIndexed { i, (label, n, color) ->
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .then(if (onClick != null) Modifier.clickable { onClick(i) } else Modifier)
                    .padding(vertical = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("$n", style = MaterialTheme.typography.labelLarge)
                }
                Box(
                    Modifier.padding(top = 6.dp).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)),
                ) {
                    if (n > 0) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(n.toFloat() / max).clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.85f)))
                    }
                }
            }
        }
    }
}

