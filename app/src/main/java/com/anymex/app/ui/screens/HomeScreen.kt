package com.anymex.app.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anymex.app.AnymeXApp
import com.anymex.app.data.ListFilter
import com.anymex.app.data.MediaType
import com.anymex.app.data.Progress
import com.anymex.app.data.local.EntryEntity
import com.anymex.app.data.remote.Node
import com.anymex.app.ui.Cover
import com.anymex.app.ui.HeaderBand
import com.anymex.app.ui.ProgressBar
import com.anymex.app.ui.SectionLabel
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val JST: ZoneId = ZoneId.of("Asia/Tokyo")
private val slotTime = DateTimeFormatter.ofPattern("H:mm")
private val clock = DateTimeFormatter.ofPattern("HH:mm")

/** When [broadcast] ("saturday 23:30" JST) airs on local [date], or null. */
private fun airsOn(broadcast: String, date: LocalDate, zone: ZoneId): ZonedDateTime? {
    val parts = broadcast.trim().split(" ")
    if (parts.size < 2) return null
    val day = runCatching { DayOfWeek.valueOf(parts[0].uppercase(Locale.ROOT)) }.getOrNull() ?: return null
    val time = runCatching { LocalTime.parse(parts[1], slotTime) }.getOrNull() ?: return null
    for (offset in -2L..2L) {
        val d = date.plusDays(offset)
        if (d.dayOfWeek != day) continue
        val local = ZonedDateTime.of(d, time, JST).withZoneSameInstant(zone)
        if (local.toLocalDate() == date) return local
    }
    return null
}

private fun until(from: ZonedDateTime, to: ZonedDateTime): String {
    val mins = Duration.between(from, to).toMinutes().coerceAtLeast(1)
    val d = mins / (60 * 24)
    val h = (mins / 60) % 24
    val m = mins % 60
    return when {
        d > 0 -> "in ${d}d ${h}h"
        h > 0 -> "in ${h}h ${m}m"
        else -> "in ${m}m"
    }
}

private data class Airing(val entry: EntryEntity, val at: ZonedDateTime)

private fun EntryEntity.nextEp(): Int = if (total > 0) (progress + 1).coerceAtMost(total) else progress + 1

@Composable
fun HomeScreen(app: AnymeXApp, onOpen: (MediaType, Long) -> Unit) {
    val library = app.library
    val watching by remember { library.entries(MediaType.Anime, ListFilter.Watching) }.collectAsStateWithLifecycle(emptyList())
    val planned by remember { library.entries(MediaType.Anime, ListFilter.Planned) }.collectAsStateWithLifecycle(emptyList())
    val all by remember { library.all() }.collectAsStateWithLifecycle(emptyList())
    val log by remember { library.log }.collectAsStateWithLifecycle(emptyList())
    val inList by remember { library.idsInList(MediaType.Anime) }.collectAsStateWithLifecycle(emptySet())

    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = ZonedDateTime.now()
        }
    }
    var season by remember { mutableStateOf<List<Node>>(emptyList()) }
    LaunchedEffect(Unit) { season = runCatching { library.seasonal() }.getOrDefault(emptyList()) }

    val prefs = LocalContext.current.getSharedPreferences("home", Context.MODE_PRIVATE)
    val weekKey = Progress.mondayKey()
    var recapDismissed by remember { mutableStateOf(prefs.getString("recap_dismissed", null) == weekKey) }
    val recap = remember(log, all) { Progress.lastWeek(log, all) }

    val airingShows = watching.filter { it.airing && it.broadcast.isNotBlank() }
    val today = now.toLocalDate()
    val todayList = airingShows.mapNotNull { e -> airsOn(e.broadcast, today, now.zone)?.let { Airing(e, it) } }.sortedBy { it.at }
    val monday = today.with(DayOfWeek.MONDAY)
    val week = (0L..6L).map { i ->
        val d = monday.plusDays(i)
        d to airingShows.count { airsOn(it.broadcast, d, now.zone) != null }
    }
    val next = (0L..7L).asSequence().flatMap { i ->
        airingShows.mapNotNull { e -> airsOn(e.broadcast, today.plusDays(i), now.zone)?.let { Airing(e, it) } }.asSequence()
    }.filter { it.at.isAfter(now) }.minByOrNull { it.at }

    val weekday = now.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
    val summary = when (todayList.size) {
        0 -> "No new episodes today"
        1 -> "1 new episode today"
        else -> "${todayList.size} new episodes today"
    }

    Column(Modifier.fillMaxSize()) {
        HeaderBand {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                Text(weekday, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (recap != null && !recapDismissed) {
                item {
                    RecapCard(recap) {
                        recapDismissed = true
                        prefs.edit().putString("recap_dismissed", weekKey).apply()
                    }
                }
            }

            if (todayList.isNotEmpty()) {
                item { Pad { SectionLabel("Today") } }
                items(todayList, key = { "t" + it.entry.malId }) { t ->
                    TodayRow(t, now) { onOpen(MediaType.Anime, t.entry.malId) }
                }
            }

            item { Pad { SectionLabel("This week") } }
            item { WeekStrip(week, today) }
            item {
                Pad {
                    Text(
                        if (next != null) "Next: ${next.entry.title} · ${next.at.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())} ${next.at.format(clock)} · ${until(now, next.at)}"
                        else "Nothing you watch is airing this week.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 10.dp)
                            .then(if (next != null) Modifier.clickable { onOpen(MediaType.Anime, next.entry.malId) } else Modifier),
                    )
                }
            }

            if (watching.isNotEmpty()) {
                item { Pad { SectionLabel("Up next") } }
                item {
                    PosterRow(watching.sortedByDescending { it.updatedAt ?: "" }) { e ->
                        Poster(e.cover, e.title, if (e.total > 0) "Ep ${e.progress}/${e.total}" else "Ep ${e.progress}",
                            progress = if (e.total > 0) e.progress / e.total.toFloat() else 0f) { onOpen(MediaType.Anime, e.malId) }
                    }
                }
            } else if (planned.isNotEmpty()) {
                item { Pad { SectionLabel("From your plan list") } }
                item {
                    PosterRow(planned.take(8)) { e ->
                        Poster(e.cover, e.title, if (e.total > 0) "${e.total} eps" else e.meta) { onOpen(MediaType.Anime, e.malId) }
                    }
                }
            }

            if (season.isNotEmpty()) {
                item { Pad { SectionLabel("This season") } }
                item {
                    PosterRow(season) { n ->
                        Box {
                            Poster(n.cover, n.title, n.meta()) { onOpen(MediaType.Anime, n.id) }
                            val added = n.id in inList
                            Box(
                                Modifier.align(Alignment.TopEnd).offset(x = (-6).dp, y = 6.dp).size(30.dp).clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                                    .clickable(enabled = !added) { library.add(MediaType.Anime, n) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    if (added) Icons.Filled.Check else Icons.Filled.Add,
                                    contentDescription = if (added) "In your list" else "Add to plan to watch",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Pad(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) { content() }
}

@Composable
private fun <T> PosterRow(items: List<T>, content: @Composable (T) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(items) { content(it) }
    }
}

@Composable
private fun Poster(cover: String?, title: String, line: String, progress: Float? = null, onClick: () -> Unit) {
    Column(Modifier.width(112.dp).clickable(onClick = onClick)) {
        Cover(cover, Modifier.fillMaxWidth().height(160.dp))
        Spacer(Modifier.height(8.dp))
        if (progress != null) {
            ProgressBar(progress)
            Spacer(Modifier.height(6.dp))
        }
        Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun WeekStrip(days: List<Pair<LocalDate, Int>>, today: LocalDate) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        days.forEach { (d, count) ->
            val isToday = d == today
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(40.dp)) {
                Text(
                    d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier.size(34.dp).clip(CircleShape).background(
                        if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        d.dayOfMonth.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(Modifier.height(5.dp))
                Box(
                    Modifier.size(6.dp).clip(CircleShape).background(
                        if (count > 0) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
                    ),
                )
            }
        }
    }
}

@Composable
private fun RecapCard(r: Progress.Recap, onDismiss: () -> Unit) {
    Row(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp).fillMaxWidth()
            .clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Last week", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
            Spacer(Modifier.height(4.dp))
            val parts = buildList {
                if (r.episodes > 0) add("${r.episodes} episode${if (r.episodes == 1) "" else "s"}")
                if (r.finished.isNotEmpty()) add("finished ${r.finished.take(2).joinToString(", ")}" +
                    if (r.finished.size > 2) " +${r.finished.size - 2}" else "")
                if (isEmpty()) add("${r.titles} title${if (r.titles == 1) "" else "s"} updated")
            }
            Text(
                parts.joinToString(" · "),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        IconButton(onClick = onDismiss) {
            Icon(Icons.Filled.Close, contentDescription = "Dismiss", tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}

@Composable
private fun TodayRow(t: Airing, now: ZonedDateTime, onClick: () -> Unit) {
    val out = !t.at.isAfter(now)
    val label = "Ep ${t.entry.nextEp()} · " + if (out) "out now" else until(now, t.at)
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(t.entry.cover, Modifier.size(width = 46.dp, height = 64.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(t.entry.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = if (out) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(t.at.format(clock), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
