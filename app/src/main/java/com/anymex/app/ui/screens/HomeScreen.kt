package com.anymex.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anymex.app.AnymeXApp
import com.anymex.app.data.ListFilter
import com.anymex.app.data.MediaType
import com.anymex.app.data.local.EntryEntity
import com.anymex.app.ui.Cover
import com.anymex.app.ui.HeaderBand
import com.anymex.app.ui.ProgressBar
import com.anymex.app.ui.SectionLabel
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val JST: ZoneId = ZoneId.of("Asia/Tokyo")
private val slotTime = DateTimeFormatter.ofPattern("H:mm")
private val clock = DateTimeFormatter.ofPattern("HH:mm")

/** When [broadcast] ("saturday 23:30" JST) airs on the user's local today, or null. */
private fun airsToday(broadcast: String, now: ZonedDateTime): ZonedDateTime? {
    val parts = broadcast.trim().split(" ")
    if (parts.size < 2) return null
    val day = runCatching { DayOfWeek.valueOf(parts[0].uppercase(Locale.ROOT)) }.getOrNull() ?: return null
    val time = runCatching { LocalTime.parse(parts[1], slotTime) }.getOrNull() ?: return null
    val jstToday = now.withZoneSameInstant(JST).toLocalDate()
    for (offset in -2L..2L) {
        val d = jstToday.plusDays(offset)
        if (d.dayOfWeek != day) continue
        val local = ZonedDateTime.of(d, time, JST).withZoneSameInstant(now.zone)
        if (local.toLocalDate() == now.toLocalDate()) return local
    }
    return null
}

private fun countdown(from: ZonedDateTime, to: ZonedDateTime): String {
    val mins = Duration.between(from, to).toMinutes().coerceAtLeast(1)
    val h = mins / 60
    val m = mins % 60
    return if (h > 0) "in ${h}h ${m}m" else "in ${m}m"
}

private data class TodayItem(val entry: EntryEntity, val at: ZonedDateTime)

private fun EntryEntity.nextEp(): Int = if (total > 0) (progress + 1).coerceAtMost(total) else progress + 1

@Composable
fun HomeScreen(app: AnymeXApp, onOpen: (MediaType, Long) -> Unit) {
    val watching by app.library.entries(MediaType.Anime, ListFilter.Watching)
        .collectAsStateWithLifecycle(emptyList())
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = ZonedDateTime.now()
        }
    }

    val today = watching
        .filter { it.airing && it.broadcast.isNotBlank() }
        .mapNotNull { e -> airsToday(e.broadcast, now)?.let { TodayItem(e, it) } }
        .sortedBy { it.at }
    val upNext = watching.sortedByDescending { it.updatedAt ?: "" }

    val weekday = now.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
    val summary = when (today.size) {
        0 -> "No new episodes today"
        1 -> "1 new episode today"
        else -> "${today.size} new episodes today"
    }

    Column(Modifier.fillMaxSize()) {
        HeaderBand {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                Text(weekday, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item { Box20 { SectionLabel("Today") } }
            if (today.isEmpty()) {
                item {
                    Box20 {
                        Text(
                            "Nothing you're watching airs today.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(today, key = { "t" + it.entry.malId }) { t ->
                    TodayRow(t, now) { onOpen(MediaType.Anime, t.entry.malId) }
                }
            }

            item { Box20 { SectionLabel("Up next") } }
            if (upNext.isEmpty()) {
                item {
                    Box20 {
                        Text(
                            "Nothing in progress. Find something in Discover.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(upNext, key = { it.malId }) { e ->
                            UpNextPoster(e) { onOpen(MediaType.Anime, e.malId) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Box20(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) { content() }
}

@Composable
private fun TodayRow(t: TodayItem, now: ZonedDateTime, onClick: () -> Unit) {
    val out = !t.at.isAfter(now)
    val label = "Ep ${t.entry.nextEp()} · " + if (out) "out now" else countdown(now, t.at)
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(t.entry.cover, Modifier.size(width = 46.dp, height = 64.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                t.entry.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = if (out) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            t.at.format(clock),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun UpNextPoster(e: EntryEntity, onClick: () -> Unit) {
    Column(Modifier.width(112.dp).clickable(onClick = onClick)) {
        Cover(e.cover, Modifier.fillMaxWidth().height(160.dp))
        Spacer(Modifier.height(8.dp))
        ProgressBar(if (e.total > 0) e.progress / e.total.toFloat() else 0f)
        Spacer(Modifier.height(6.dp))
        Text(
            e.title,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            if (e.total > 0) "Ep ${e.progress}/${e.total}" else "Ep ${e.progress}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
