package com.anymex.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anymex.app.AnymeXApp
import com.anymex.app.data.ListFilter
import com.anymex.app.data.MediaType
import com.anymex.app.data.Progress
import com.anymex.app.data.label
import com.anymex.app.data.local.EntryEntity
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
import com.anymex.app.ui.SectionHeader
import com.anymex.app.ui.glass
import com.anymex.app.ui.statusStyle
import java.util.Locale

/** Profile, stats, how your list splits, formats you watch, this year, friends and your top rated. */
@Composable
fun YouScreen(
    app: AnymeXApp,
    onOpen: (MediaType, Long) -> Unit,
    onSettings: () -> Unit,
    onFriends: () -> Unit,
    onFriend: (String) -> Unit,
) {
    val library = app.library
    val guest by app.authStore.isGuest.collectAsStateWithLifecycle(false)
    val guestName by app.authStore.guestName.collectAsStateWithLifecycle("You")
    var me by remember { mutableStateOf<Me?>(library.cachedProfile()) }
    LaunchedEffect(guest) { if (!guest) runCatching { library.profile() }.getOrNull()?.let { me = it } }
    val allOrNull by library.allState.collectAsStateWithLifecycle()
    val all = allOrNull.orEmpty()
    val typeOrNull by app.currentType.collectAsStateWithLifecycle()
    val type = typeOrNull ?: MediaType.Anime
    val friends by remember { app.social.friends() }.collectAsStateWithLifecycle(emptyList())

    val mine = remember(all, type) { all.filter { it.type == type.name } }
    val anime = remember(all) { all.filter { it.type == MediaType.Anime.name } }
    val topRated = remember(all) { all.filter { it.status == "completed" && it.score > 0 }.sortedByDescending { it.score }.take(12) }
    val finishedYear = remember(all) { Progress.finishedThisYear(all) }
    val inProgress = all.count { it.status == "watching" || it.status == "reading" }
    // MAL's own numbers when signed in; worked out from the list on the phone for guests.
    val localEpisodes = anime.sumOf { it.progress }
    val scored = all.filter { it.score > 0 }
    val stats = me?.stats.takeIf { !guest }
    val episodes = stats?.episodes ?: localEpisodes
    val days = stats?.days ?: (localEpisodes * 24 / 1440.0)
    val mean = stats?.meanScore ?: (if (scored.isEmpty()) 0.0 else scored.map { it.score }.average())

    val name = if (guest) guestName else me?.name ?: "You"
    val since = me?.joinedAt?.take(4)?.takeIf { !guest }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBarPadding.current + Dimens.section)) {
        item {
            HeaderBand {
                Row(
                    Modifier.padding(horizontal = Dimens.screen, vertical = Dimens.gapS).fillMaxWidth()
                        .glass(RoundedCornerShape(24.dp)).padding(Dimens.gapL),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(name, me?.picture.takeIf { !guest }, Dimens.avatarL)
                    Column(Modifier.weight(1f).padding(horizontal = Dimens.gapM)) {
                        Text(name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                            Text(
                                if (guest) "Guest" else "MyAnimeList",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.glass(RoundedCornerShape(50), selected = true).padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                            if (since != null) {
                                Text("  since $since", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    RoundIconButton(Icons.Filled.Settings, "Settings", onSettings)
                }
            }
        }
        item {
            Row(Modifier.padding(horizontal = Dimens.screen, vertical = Dimens.gapS), horizontalArrangement = Arrangement.spacedBy(Dimens.gapS)) {
                StatTile(episodes.toFloat(), { "${it.toInt()}" }, "episodes", Modifier.weight(1f))
                StatTile(days.toFloat(), { String.format(Locale.US, "%.1f", it) }, "days", Modifier.weight(1f))
                StatTile(mean.toFloat().takeIf { it > 0 }, { String.format(Locale.US, "%.2f", it) }, "mean score", Modifier.weight(1f))
            }
        }
        item {
            SectionHeader("Your ${type.name.lowercase()} list", trailing = "${mine.count { it.status != "removed" }} titles")
            StatusBar(mine, type) { f ->
                app.libraryFilter.value = f
            }
        }
        item {
            SectionHeader("Formats")
            FormatRing(mine)
        }
        item {
            SectionHeader("This year")
            Row(Modifier.padding(horizontal = Dimens.screen), horizontalArrangement = Arrangement.spacedBy(Dimens.gapS)) {
                StatTile(finishedYear.toFloat(), { "${it.toInt()}" }, "finished", Modifier.weight(1f))
                StatTile(inProgress.toFloat(), { "${it.toInt()}" }, "in progress", Modifier.weight(1f))
            }
        }
        item {
            SectionHeader("Friends", action = if (friends.isEmpty()) null else "See all", onAction = onFriends)
            LazyRow(
                contentPadding = PaddingValues(horizontal = Dimens.screen),
                horizontalArrangement = Arrangement.spacedBy(Dimens.gapM),
            ) {
                item {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(64.dp).clickable(onClick = onFriends)) {
                        Box(Modifier.size(Dimens.avatarL).glass(CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.PersonAdd, "Follow someone", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
                        }
                        Text("Follow", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 6.dp))
                    }
                }
                items(friends, key = { it.id }) { p ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(64.dp).clickable { onFriend(p.id) }) {
                        Avatar(p.name, p.avatarUrl, Dimens.avatarL)
                        Text(p.name, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }
        if (topRated.isNotEmpty()) {
            item { SectionHeader("Your top rated") }
            item {
                PosterRow {
                    items(topRated, key = { it.type + it.malId }) { e ->
                        Poster(e.cover, e.title, "★ ${e.score}", onClick = { onOpen(MediaType.valueOf(e.type), e.malId) })
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(value: Float?, format: (Float) -> String, label: String, modifier: Modifier) {
    Column(
        modifier.glass(RoundedCornerShape(Dimens.cardRadius)).padding(vertical = Dimens.gapL, horizontal = Dimens.gapS),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val style = MaterialTheme.typography.headlineSmall
        if (value == null) Text("–", style = style) else AnimatedCount(value, format, style)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** One liquid bar split by status; segments grow in. Tap a status to open it in Library. */
@Composable
private fun StatusBar(entries: List<EntryEntity>, type: MediaType, onOpen: (ListFilter) -> Unit) {
    val counts = ListFilter.entries.map { f -> f to entries.count { it.status == f.malStatus(type) } }
    val total = counts.sumOf { it.second }.coerceAtLeast(1)
    val grow = remember { Animatable(0f) }
    LaunchedEffect(total) { grow.animateTo(1f, tween(900, easing = Motion.easing)) }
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
                        Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable { onOpen(f) }.padding(vertical = 6.dp),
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

/** Liquid ring of the formats you watch (TV, Movie, OVA...); draws itself in. */
@Composable
private fun FormatRing(entries: List<EntryEntity>) {
    val formats = remember(entries) {
        entries.mapNotNull { it.meta.substringBefore(" · ").trim().ifBlank { null } }
            .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }
            .let { list -> list.take(4).map { it.key to it.value } + listOfNotNull(list.drop(4).sumOf { it.value }.takeIf { it > 0 }?.let { "Other" to it }) }
    }
    if (formats.isEmpty()) {
        Text(
            "Add titles to see what you watch most.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Dimens.screen),
        )
        return
    }
    val c = MaterialTheme.colorScheme
    val palette = listOf(c.primary, c.onPrimaryContainer, c.tertiary, Color(0xFF7FC8FF), c.onSurfaceVariant)
    val total = formats.sumOf { it.second }.toFloat()
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(total) { sweep.animateTo(1f, tween(1100, easing = Motion.easing)) }
    Row(
        Modifier.padding(horizontal = Dimens.screen).fillMaxWidth().glass(RoundedCornerShape(Dimens.cardRadius)).padding(Dimens.gapL),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(110.dp)) {
            val stroke = 14.dp.toPx()
            val inset = stroke / 2
            val arc = Size(size.width - stroke, size.height - stroke)
            drawArc(Color.White.copy(alpha = 0.06f), 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
            var start = -90f
            formats.forEachIndexed { i, (_, n) ->
                val angle = 360f * n / total * sweep.value
                drawArc(
                    palette[i % palette.size].copy(alpha = 0.85f), start, (angle - 3f).coerceAtLeast(0.5f), false,
                    Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round),
                )
                start += angle
            }
        }
        Column(Modifier.padding(start = Dimens.gapL), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            formats.forEachIndexed { i, (f, n) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(palette[i % palette.size]))
                    Text("  $f", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("  $n", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
