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
import java.util.Locale

/** Who you are and what you're up to, at a glance. Tap the card for all your stats. */
@Composable
fun YouScreen(
    app: AnymeXApp,
    onOpen: (MediaType, Long) -> Unit,
    onSettings: () -> Unit,
    onFriends: () -> Unit,
    onFriend: (String) -> Unit,
    onProfile: () -> Unit,
) {
    val library = app.library
    val you = rememberYou(app)
    val allOrNull by library.allState.collectAsStateWithLifecycle()
    val all = allOrNull.orEmpty().filter { it.status != STATUS_REMOVED }
    val friends by remember { app.social.friends() }.collectAsStateWithLifecycle(emptyList())
    val recent = remember(all) { all.filter { it.updatedAt != null }.sortedByDescending { it.updatedAt }.take(12) }
    val topRated = remember(all) { all.filter { it.status == "completed" && it.score > 0 }.sortedByDescending { it.score }.take(12) }
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberHaptics()

    LazyColumn(
        Modifier.fillMaxSize().contentWidth().nestedScroll(rememberAutoHideStatusBar()),
        contentPadding = PaddingValues(bottom = LocalBarPadding.current + Dimens.section),
    ) {
        item {
            HeaderBand {
                Column(
                    Modifier.padding(horizontal = Dimens.screen, vertical = Dimens.gapS).fillMaxWidth()
                        .squish(interaction, 0.97f)
                        .sharedContainer("profile", 24.dp)
                        .glass(RoundedCornerShape(24.dp))
                        .clickable(interaction, indication = null) {
                            haptics.tap()
                            onProfile()
                        }
                        .padding(Dimens.gapL),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(you.name, you.picture, Dimens.avatarL)
                        Column(Modifier.weight(1f).padding(horizontal = Dimens.gapM)) {
                            Text(you.name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Badge(you)
                        }
                        RoundIconButton(Icons.Rounded.Settings, "Settings", onSettings)
                    }
                    Row(Modifier.padding(top = Dimens.gapL)) {
                        MiniStat(all.size.toFloat(), { "${it.toInt()}" }, "Titles", "you-titles", Modifier.weight(1f))
                        MiniStat(you.episodes.toFloat(), { "${it.toInt()}" }, "Episodes", "you-episodes", Modifier.weight(1f))
                        MiniStat(you.mean.toFloat(), { if (it > 0f) String.format(Locale.US, "%.2f", it) else "–" }, "Mean score", "you-mean", Modifier.weight(1f))
                    }
                    Text(
                        "See all stats",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(top = Dimens.gapM).align(Alignment.End),
                    )
                }
            }
        }
        item {
            SectionHeader("Friends", action = if (friends.isEmpty()) null else "See all", onAction = onFriends)
            LazyRow(
                contentPadding = PaddingValues(horizontal = Dimens.screen),
                horizontalArrangement = Arrangement.spacedBy(Dimens.gapM),
            ) {
                item {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(64.dp).clip(RoundedCornerShape(12.dp)).clickable {
                            haptics.tap()
                            onFriends()
                        },
                    ) {
                        Box(Modifier.size(Dimens.avatarL).glass(CircleShape), contentAlignment = Alignment.Center) {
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
        if (recent.isNotEmpty()) {
            item { SectionHeader("Recently updated") }
            item {
                PosterRow {
                    items(recent, key = { "r" + it.type + it.malId }) { e ->
                        val type = MediaType.valueOf(e.type)
                        val line = if (e.progress > 0) "${if (type == MediaType.Anime) "Ep" else "Ch"} ${e.progress}" else statusStyle(e.status).first
                        Poster(e.cover, e.title, line, onClick = { onOpen(type, e.malId) })
                    }
                }
            }
        }
        if (topRated.isNotEmpty()) {
            item { SectionHeader("Your top rated") }
            item {
                PosterRow {
                    items(topRated, key = { "t" + it.type + it.malId }) { e ->
                        Poster(e.cover, e.title, "★ ${e.score}", onClick = { onOpen(MediaType.valueOf(e.type), e.malId) })
                    }
                }
            }
        }
    }
}

/** Everything about you: the You card grows into this page. */
@Composable
fun ProfileScreen(app: AnymeXApp, onBack: () -> Unit, onOpen: (MediaType, Long) -> Unit) {
    val library = app.library
    val you = rememberYou(app)
    val allOrNull by library.allState.collectAsStateWithLifecycle()
    val all = allOrNull.orEmpty().filter { it.status != STATUS_REMOVED }
    val typeOrNull by app.currentType.collectAsStateWithLifecycle()
    var type by remember { mutableStateOf(typeOrNull ?: MediaType.Anime) }
    val mine = remember(all, type) { all.filter { it.type == type.name } }
    val finishedYear = remember(all) { Progress.finishedThisYear(all) }
    val inProgress = all.count { it.status == "watching" || it.status == "reading" }

    Box(Modifier.fillMaxSize().sharedContainer("profile", 24.dp).appBackground()) {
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
                SectionHeader("Overall")
                Row(Modifier.padding(horizontal = Dimens.screen), horizontalArrangement = Arrangement.spacedBy(Dimens.gapS)) {
                    StatTile(you.episodes.toFloat(), { "${it.toInt()}" }, "Episodes", "p-episodes", Modifier.weight(1f))
                    StatTile(you.days.toFloat(), { String.format(Locale.US, "%.1f", it) }, "Days", "p-days", Modifier.weight(1f))
                    StatTile(you.mean.toFloat(), { if (it > 0f) String.format(Locale.US, "%.2f", it) else "–" }, "Mean score", "p-mean", Modifier.weight(1f))
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = Dimens.screen).padding(top = Dimens.section, bottom = Dimens.gapM),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Your list", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    TypeToggle(type, { type = it })
                }
                StatusBar(mine, type) { f ->
                    app.currentType.value = type
                    app.libraryFilter.value = f
                    onBack()
                }
            }
            item {
                SectionHeader("This year")
                Row(Modifier.padding(horizontal = Dimens.screen), horizontalArrangement = Arrangement.spacedBy(Dimens.gapS)) {
                    StatTile(finishedYear.toFloat(), { "${it.toInt()}" }, "Finished", "p-year", Modifier.weight(1f))
                    StatTile(inProgress.toFloat(), { "${it.toInt()}" }, "In progress", "p-progress", Modifier.weight(1f))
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
)

@Composable
private fun rememberYou(app: AnymeXApp): You {
    val library = app.library
    val guest by app.authStore.isGuest.collectAsStateWithLifecycle(false)
    val guestName by app.authStore.guestName.collectAsStateWithLifecycle("You")
    var me by remember { mutableStateOf<Me?>(library.cachedProfile()) }
    LaunchedEffect(guest) { if (!guest) runCatching { library.profile() }.getOrNull()?.let { me = it } }
    val allOrNull by library.allState.collectAsStateWithLifecycle()
    val all = allOrNull.orEmpty().filter { it.status != STATUS_REMOVED }
    val localEpisodes = all.filter { it.type == MediaType.Anime.name }.sumOf { it.progress }
    val scored = all.filter { it.score > 0 }
    val stats = me?.stats.takeIf { !guest }
    return You(
        name = if (guest) guestName else me?.name ?: "You",
        picture = me?.picture.takeIf { !guest },
        guest = guest,
        since = me?.joinedAt?.take(4)?.takeIf { !guest },
        episodes = stats?.episodes ?: localEpisodes,
        days = stats?.days ?: (localEpisodes * 24 / 1440.0),
        mean = stats?.meanScore ?: (if (scored.isEmpty()) 0.0 else scored.map { it.score }.average()),
    )
}

@Composable
private fun Badge(you: You) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        Text(
            if (you.guest) "Guest" else "MyAnimeList",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.glass(RoundedCornerShape(50), selected = true).padding(horizontal = 8.dp, vertical = 3.dp),
        )
        if (you.since != null) {
            Text("  Since ${you.since}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MiniStat(value: Float, format: (Float) -> String, label: String, key: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedCount(value, format, MaterialTheme.typography.titleMedium, key = key)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StatTile(value: Float, format: (Float) -> String, label: String, key: String, modifier: Modifier) {
    Column(
        modifier.glass(RoundedCornerShape(Dimens.cardRadius)).padding(vertical = Dimens.gapL, horizontal = Dimens.gapS),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedCount(value, format, MaterialTheme.typography.headlineSmall, key = key)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The status bar grows in only the first time per app run. */
private var grown = false

/** One liquid bar split by status. Tap a status to open it in Library. */
@Composable
private fun StatusBar(entries: List<EntryEntity>, type: MediaType, onOpen: (ListFilter) -> Unit) {
    val counts = ListFilter.entries.map { f -> f to entries.count { it.status == f.malStatus(type) } }
    val total = counts.sumOf { it.second }.coerceAtLeast(1)
    val grow = remember { Animatable(if (grown) 1f else 0f) }
    val haptics = rememberHaptics()
    LaunchedEffect(Unit) {
        grow.animateTo(1f, tween(900, easing = Motion.easing))
        grown = true
    }
    Column(Modifier.padding(horizontal = Dimens.screen).glass(RoundedCornerShape(Dimens.cardRadius)).padding(Dimens.gapL)) {
        Row(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))) {
            counts.forEach { (f, n) ->
                if (n > 0) {
                    val color = statusStyle(f.malStatus(type)).second
                    Box(Modifier.weight(n.toFloat() / total * grow.value + 0.0001f).fillMaxHeight().background(color.copy(alpha = 0.8f)))
                }
            }
            if (grow.value < 1f) Spacer(Modifier.weight(1f - grow.value + 0.0001f))
        }
        Spacer(Modifier.height(Dimens.gapM))
        counts.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { (f, n) ->
                    val color = statusStyle(f.malStatus(type)).second
                    Row(
                        Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable {
                            haptics.tick()
                            onOpen(f)
                        }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                        Text("  ${f.label(type)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(" $n", style = MaterialTheme.typography.labelMedium)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
