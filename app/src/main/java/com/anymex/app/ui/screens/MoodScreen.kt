package com.anymex.app.ui.screens

import androidx.compose.ui.unit.Dp

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anymex.app.AnymeXApp
import com.anymex.app.data.Length
import com.anymex.app.data.MediaType
import com.anymex.app.data.Mood
import com.anymex.app.data.local.EntryEntity
import com.anymex.app.data.remote.Node
import com.anymex.app.ui.BookmarkButton
import com.anymex.app.ui.Cover
import com.anymex.app.ui.Dimens
import com.anymex.app.ui.LocalBarPadding
import com.anymex.app.ui.PillButton
import com.anymex.app.ui.Poster
import com.anymex.app.ui.PosterRow
import com.anymex.app.ui.SectionHeader
import com.anymex.app.ui.TopInset
import com.anymex.app.ui.contentWidth
import com.anymex.app.ui.glass
import com.anymex.app.ui.squish
import java.util.Locale
import kotlin.random.Random

private val Mood.icon: ImageVector
    get() = when (this) {
        Mood.Hype -> Icons.Rounded.Bolt
        Mood.Chill -> Icons.Rounded.Spa
        Mood.Laugh -> Icons.Rounded.SentimentVerySatisfied
        Mood.Cry -> Icons.Rounded.WaterDrop
        Mood.Love -> Icons.Rounded.Favorite
        Mood.Spooky -> Icons.Rounded.DarkMode
        Mood.MindBending -> Icons.Rounded.Psychology
        Mood.Adventure -> Icons.Rounded.Landscape
    }

private val Mood.glow: Color
    get() = Color(
        when (this) {
            Mood.Hype -> 0xFFFFB454
            Mood.Chill -> 0xFF7FD8B0
            Mood.Laugh -> 0xFFFFD86B
            Mood.Cry -> 0xFF7FB8FF
            Mood.Love -> 0xFFFF8FB1
            Mood.Spooky -> 0xFFB49CFF
            Mood.MindBending -> 0xFF9AA7FF
            Mood.Adventure -> 0xFF8FD7FF
        },
    )

/** Pick how you feel; matching anime show at once, from the pool kept on the phone (works offline). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoodScreen(app: AnymeXApp, onOpen: (MediaType, Long) -> Unit) {
    val pool = app.mood
    LaunchedEffect(Unit) { pool.start() }
    val items by pool.pool.collectAsStateWithLifecycle()
    val mood by pool.lastMood.collectAsStateWithLifecycle()
    val length by pool.lastLength.collectAsStateWithLifecycle()
    val mine by remember { app.library.idsInList(MediaType.Anime) }.collectAsStateWithLifecycle(emptySet())
    val allOrNull by app.library.allState.collectAsStateWithLifecycle()
    val planned = remember(allOrNull) { allOrNull.orEmpty().filter { it.type == MediaType.Anime.name && it.status == "plan_to_watch" } }
    var seed by remember { mutableIntStateOf(Random.nextInt()) }
    var lengthMenu by remember { mutableStateOf(false) }
    var surprise by remember { mutableStateOf<Node?>(null) }

    val suggestions = remember(items, mood, length, mine, seed) {
        mood?.let { pool.suggest(it, length, mine, seed) }.orEmpty()
    }
    val fromPlanned = remember(items, mood, length, planned) {
        mood?.let { m -> pool.fromPlanned(m, length, planned) { id -> app.library.cachedDetails(MediaType.Anime, id) } }.orEmpty()
    }

    surprise?.let { n ->
        SurpriseSheet(
            n,
            added = n.id in mine,
            onAdd = { app.library.add(MediaType.Anime, n) },
            onAnother = {
                val pick = (suggestions - n).randomOrNull()
                surprise = pick
            },
            onOpen = {
                surprise = null
                onOpen(MediaType.Anime, n.id)
            },
            onDismiss = { surprise = null },
        )
    }

    LazyColumn(
        Modifier.fillMaxSize().contentWidth(),
        contentPadding = PaddingValues(bottom = LocalBarPadding.current + Dimens.section),
    ) {
        item { TopInset() }
        item {
            Text(
                "What are you in the mood for?",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = Dimens.screen, vertical = Dimens.gapM),
            )
        }
        item {
            Column(Modifier.padding(horizontal = Dimens.screen), verticalArrangement = Arrangement.spacedBy(Dimens.gapS)) {
                Mood.entries.chunked(4).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gapS)) {
                        row.forEach { m ->
                            MoodTile(m, selected = m == mood, Modifier.weight(1f)) {
                                pool.lastMood.value = m
                                seed = Random.nextInt()
                            }
                        }
                    }
                }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Dimens.screen).padding(top = Dimens.gapL),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    PillButton(length.label, onClick = { lengthMenu = true }, filled = false, icon = Icons.Rounded.Schedule)
                    DropdownMenu(
                        expanded = lengthMenu,
                        onDismissRequest = { lengthMenu = false },
                        shape = RoundedCornerShape(Dimens.cardRadius),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Length.entries.forEach { l ->
                            DropdownMenuItem(
                                text = { Text(l.label) },
                                onClick = {
                                    pool.lastLength.value = l
                                    lengthMenu = false
                                },
                                trailingIcon = { if (l == length) Icon(Icons.Rounded.Check, null, modifier = Modifier.size(Dimens.glyph)) },
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                PillButton(
                    "Surprise me",
                    onClick = { surprise = suggestions.randomOrNull() },
                    enabled = suggestions.isNotEmpty(),
                    accent = true,
                    icon = Icons.Rounded.Casino,
                )
            }
        }

        val m = mood
        when {
            m == null -> item {
                Text(
                    "Pick a mood and we'll find something to watch.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 48.dp, start = 32.dp, end = 32.dp),
                )
            }
            items.isEmpty() -> item {
                Text(
                    "Getting suggestions ready. Connect to the internet once and they'll stay on your phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 48.dp, start = 32.dp, end = 32.dp),
                )
            }
            else -> {
                if (fromPlanned.isNotEmpty()) {
                    item { SectionHeader("From your Planned", trailing = "${fromPlanned.size}") }
                    item {
                        PosterRow {
                            items(fromPlanned, key = { "p" + it.malId }) { e: EntryEntity ->
                                Poster(e.cover, e.title, "Planned", onClick = { onOpen(MediaType.Anime, e.malId) })
                            }
                        }
                    }
                }
                item { SectionHeader("New for you", trailing = if (suggestions.isEmpty()) null else "${suggestions.size}") }
                if (suggestions.isEmpty()) {
                    item {
                        Text(
                            "Nothing new for ${m.label.lowercase(Locale.US)} at this length. Try another length.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = Dimens.screen),
                        )
                    }
                }
                items(suggestions.chunked(3), key = { row -> "s" + row.first().id }) { row ->
                    Row(
                        Modifier.padding(horizontal = Dimens.screen).padding(bottom = Dimens.gapL),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.gapM),
                    ) {
                        row.forEach { n ->
                            Poster(
                                n.cover, n.title, n.mean?.let { "★ " + String.format(Locale.US, "%.2f", it) },
                                onClick = { onOpen(MediaType.Anime, n.id) },
                                modifier = Modifier.weight(1f),
                                width = Dp.Unspecified,
                            ) {
                                BookmarkButton(
                                    n.id in mine, "Add ${n.title} to Planned",
                                    { app.library.add(MediaType.Anime, n) },
                                    Modifier.align(Alignment.BottomEnd).padding(6.dp),
                                )
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoodTile(mood: Mood, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier.height(76.dp).squish(interaction).glass(RoundedCornerShape(Dimens.cardRadius), selected = selected)
            .clickable(interaction, indication = null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(mood.icon, contentDescription = null, tint = mood.glow, modifier = Modifier.size(Dimens.glyphL))
        Text(
            mood.label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp),
        )
    }
}

/** One pick, shown big: add it, open it, or roll again. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SurpriseSheet(
    n: Node,
    added: Boolean,
    onAdd: () -> Unit,
    onAnother: () -> Unit,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Dimens.screen).navigationBarsPadding().padding(bottom = Dimens.gapL),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Cover(
                n.picture?.large ?: n.cover,
                Modifier.width(180.dp).aspectRatio(0.7f).clickable(onClick = onOpen),
                RoundedCornerShape(18.dp),
            )
            Text(
                n.title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center,
                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = Dimens.gapL),
            )
            val facts = listOfNotNull(
                n.meta().ifBlank { null },
                n.numEpisodes?.takeIf { it > 0 }?.let { "$it Episodes" },
                n.mean?.let { "★ " + String.format(Locale.US, "%.2f", it) },
            ).joinToString(" · ")
            if (facts.isNotEmpty()) {
                Text(facts, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            }
            Row(Modifier.fillMaxWidth().padding(top = Dimens.section), horizontalArrangement = Arrangement.spacedBy(Dimens.gapS)) {
                PillButton("Another one", onClick = onAnother, filled = false, modifier = Modifier.weight(1f))
                PillButton(
                    if (added) "In your list" else "Add to Planned",
                    onClick = onAdd,
                    enabled = !added,
                    accent = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
