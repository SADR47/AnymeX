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
        val scores = all.filter { it.score > 0 }
        if (scores.isNotEmpty()) {
            item {
                SectionHeader("Your Scores", trailing = "${scores.size} Rated")
                ScoreSpread(scores.groupingBy { it.score }.eachCount())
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

/** Your page: friends, and badges you earn from your list. */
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
    val genreSets = rememberCompletedGenres(app, all)
    val badges = remember(all, you.episodes, you.days, genreSets) { buildBadges(all, you, genreSets) }
    val earned = badges.count { it.level > 0 }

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
                        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(Dimens.glyphL),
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
        item { SectionHeader("Badges", trailing = "$earned of ${badges.size}") }
        // Two badges per row.
        items(badges.chunked(2)) { pair ->
            Row(
                Modifier.padding(horizontal = Dimens.screen).padding(bottom = Dimens.gapS),
                horizontalArrangement = Arrangement.spacedBy(Dimens.gapS),
            ) {
                pair.forEach { b -> BadgeTile(b, Modifier.weight(1f)) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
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

/** Distinct genres among finished titles, for the Explorer badge. */
@Composable
private fun rememberCompletedGenres(app: AnymeXApp, all: List<EntryEntity>): Set<String> {
    val done = remember(all) { all.filter { it.status == "completed" } }
    val map = rememberGenreMap(app, done)
    return remember(map) { map.values.flatten().toSet() }
}

/** A badge with up to three tiers (bronze, silver, gold); [level] is how many tiers are reached. */
private class BadgeInfo(
    val name: String,
    val what: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val value: Int,
    val tiers: List<Int>,
) {
    val level = tiers.count { value >= it }
    val next: Int? = tiers.getOrNull(level)
}

private fun buildBadges(all: List<EntryEntity>, you: You, genres: Set<String>): List<BadgeInfo> {
    val done = all.filter { it.status == "completed" }
    val doneAnime = done.count { it.type == MediaType.Anime.name }
    val doneManga = done.count { it.type == MediaType.Manga.name }
    val chapters = all.filter { it.type == MediaType.Manga.name }.sumOf { it.progress }
    val longest = done.maxOfOrNull { it.total } ?: 0
    return listOf(
        BadgeInfo("Finisher", "Titles completed", Icons.Rounded.EmojiEvents, done.size, listOf(10, 50, 100)),
        BadgeInfo("Binger", "Episodes watched", Icons.Rounded.Movie, you.episodes, listOf(100, 1000, 5000)),
        BadgeInfo("Page Turner", "Chapters read", Icons.AutoMirrored.Rounded.MenuBook, chapters, listOf(100, 1000, 5000)),
        BadgeInfo("Long Haul", "Longest series finished", Icons.Rounded.Timeline, longest, listOf(50, 100, 500)),
        BadgeInfo("Critic", "Titles rated", Icons.Rounded.Star, all.count { it.score > 0 }, listOf(10, 50, 150)),
        BadgeInfo("Explorer", "Genres finished", Icons.Rounded.Explore, genres.size, listOf(5, 10, 15)),
        BadgeInfo("Time Traveller", "Days watched", Icons.Rounded.Schedule, you.days.toInt(), listOf(7, 30, 100)),
        BadgeInfo("Both Worlds", "Anime and manga finished", Icons.Rounded.AutoAwesome, minOf(doneAnime, doneManga), listOf(1, 10, 25)),
    )
}

private val tierNames = listOf("Bronze", "Silver", "Gold")
private val tierColors = listOf(Color(0xFFD29A6C), Color(0xFFC9CDD6), Color(0xFFF2CF6B))

@Composable
private fun BadgeTile(b: BadgeInfo, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    val tint = if (b.level > 0) tierColors[b.level - 1] else c.outline
    Column(modifier.glass(RoundedCornerShape(Dimens.cardRadius)).padding(Dimens.gapM)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(Dimens.icon).clip(CircleShape).background(tint.copy(alpha = if (b.level > 0) 0.18f else 0.08f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(b.icon, null, tint = tint, modifier = Modifier.size(Dimens.glyph))
            }
            Column(Modifier.padding(start = Dimens.gapS).weight(1f)) {
                Text(
                    b.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (b.level > 0) c.onSurface else c.onSurfaceVariant,
                )
                Text(
                    if (b.level > 0) tierNames[b.level - 1] else "Locked",
                    style = MaterialTheme.typography.labelSmall, color = tint,
                )
            }
        }
        Text(
            b.what, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = Dimens.gapS),
        )
        val target = b.next ?: b.tiers.last()
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(50)).background(c.onSurface.copy(alpha = 0.08f))) {
                Box(
                    Modifier.fillMaxHeight().fillMaxWidth((b.value.toFloat() / target).coerceIn(0f, 1f))
                        .clip(RoundedCornerShape(50)).background(tint.copy(alpha = 0.8f)),
                )
            }
            Text(
                if (b.next == null) "Done" else "${minOf(b.value, target)} / $target",
                style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant,
                modifier = Modifier.padding(start = Dimens.gapS),
            )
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

/** One status per line with its count and a thin bar; tap a status to open it in My list. */
@Composable
private fun StatusList(entries: List<EntryEntity>, type: MediaType, onStatus: (ListFilter) -> Unit) {
    val rows = ListFilter.entries.map { f -> Triple(f.label(type), entries.count { it.status == f.malStatus(type) }, statusStyle(f.malStatus(type)).second) }
    BarList(rows, onClick = { i -> onStatus(ListFilter.entries[i]) })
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

/** How often you give each score, 1 to 10, as small columns. */
@Composable
private fun ScoreSpread(counts: Map<Int, Int>) {
    val max = counts.values.maxOrNull()?.coerceAtLeast(1) ?: 1
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Dimens.screen, vertical = Dimens.gapS).height(132.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        (1..10).forEach { s ->
            val n = counts[s] ?: 0
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                if (n > 0) Text("$n", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                Box(
                    Modifier.padding(top = 4.dp).fillMaxWidth().fillMaxHeight((n.toFloat() / max * 0.72f).coerceAtLeast(0.02f))
                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                        .background(c.onSurface.copy(alpha = if (n > 0) 0.55f else 0.08f)),
                )
                Text("$s", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

