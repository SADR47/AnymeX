package com.anymex.app.ui.screens

import com.anymex.app.ui.LocalBarPadding

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anymex.app.AnymeXApp
import com.anymex.app.data.MediaType
import com.anymex.app.data.social.Activity
import com.anymex.app.data.social.Person
import com.anymex.app.data.social.Shelf
import com.anymex.app.data.social.ShelfItem
import com.anymex.app.data.social.isMalUsername
import com.anymex.app.ui.Cover
import com.anymex.app.ui.HeaderBand
import kotlinx.coroutines.delay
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
import com.anymex.app.ui.Dimens

private const val INVITE_TEXT =
    "Track anime with me on AnymeX: https://github.com/SADR47/AnymeX/releases/latest"

@Composable
fun PersonAvatar(person: Person, size: Dp, modifier: Modifier = Modifier) =
    Avatar(person.name, person.avatarUrl, size, modifier)

/** Sample data has no covers; fetch missing ones once from MAL. */
@Composable
private fun rememberCovers(app: AnymeXApp, wanted: List<Pair<MediaType, Long>>): SnapshotStateMap<Long, String> {
    val covers = remember { mutableStateMapOf<Long, String>() }
    LaunchedEffect(wanted) {
        wanted.filter { it.second !in covers }.forEach { (type, id) ->
            runCatching { app.library.details(type, id).cover }.getOrNull()?.let { covers[id] = it }
        }
    }
    return covers
}

@Composable
fun FriendsScreen(app: AnymeXApp, onBack: () -> Unit, onOpen: (MediaType, Long) -> Unit, onFriend: (String) -> Unit) {
    val social = app.social
    val context = LocalContext.current
    val friends by remember { social.friends() }.collectAsStateWithLifecycle(emptyList())
    val watching by remember { social.watching() }.collectAsStateWithLifecycle(emptyList())
    val activity by remember { social.activity() }.collectAsStateWithLifecycle(emptyList())
    val requested by social.requested.collectAsStateWithLifecycle()
    val hearted by social.hearted.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(emptyList<Person>()) }
    var followError by remember { mutableStateOf<String?>(null) }
    var following by remember { mutableStateOf(false) }
    LaunchedEffect(query) {
        followError = null
        delay(200)
        results = social.searchPeople(query)
    }
    val covers = rememberCovers(app, watching.filter { it.cover == null }.map { it.type to it.malId })

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            "Friends",
            onBack = onBack,
            actions = {
                IconButton(onClick = {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, INVITE_TEXT)
                    context.startActivity(Intent.createChooser(send, "Invite friends"))
                }) { Icon(Icons.Rounded.PersonAdd, contentDescription = "Invite friends", modifier = Modifier.size(Dimens.glyph)) }
            },
        ) {
            SearchField(query, { query = it }, "Follow a MyAnimeList username")
        }

        if (query.isNotBlank()) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = Dimens.gapS, bottom = LocalBarPadding.current + Dimens.gapS)) {
                if (isMalUsername(query)) {
                    item {
                        val name = query.trim()
                        PersonRow(
                            Person("mal:$name", name),
                            line = followError ?: "Follow on MyAnimeList",
                            lineIsError = followError != null,
                        ) {
                            val already = friends.any { it.malName.equals(name, ignoreCase = true) }
                            if (already) {
                                PillButton("Following", onClick = {}, filled = false, enabled = false)
                            } else {
                                PillButton("Follow", enabled = !following, onClick = {
                                    following = true
                                    scope.launch {
                                        try {
                                            val p = social.followMal(query)
                                            query = ""
                                            onFriend(p.id)
                                        } catch (_: Exception) {
                                            followError = "No public MAL list found"
                                        } finally {
                                            following = false
                                        }
                                    }
                                })
                            }
                        }
                    }
                }
                items(results, key = { it.id }) { p ->
                    PersonRow(p) {
                        if (p.id in requested) {
                            PillButton("Requested", onClick = {}, filled = false, enabled = false)
                        } else {
                            PillButton("Add", onClick = { scope.launch { social.requestFriend(p) } })
                        }
                    }
                }
            }
        } else if (friends.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().padding(top = 96.dp, start = 32.dp, end = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Dimens.gapS),
            ) {
                Text("No friends yet", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Type a friend's MyAnimeList username above to follow their list.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBarPadding.current + Dimens.section)) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(start = Dimens.screen, end = Dimens.screen, top = Dimens.gapL),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.gapL),
                ) {
                    items(friends, key = { it.id }) { p ->
                        Column(
                            Modifier.width(56.dp).clickable { onFriend(p.id) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            PersonAvatar(p, Dimens.avatarL)
                            Spacer(Modifier.height(Dimens.gapS))
                            Text(p.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            if (watching.isNotEmpty()) item { SectionHeader("Friends are watching") }
            if (watching.isNotEmpty()) item {
                PosterRow {
                    items(watching, key = { it.friend.id + it.malId }) { w ->
                        Poster(
                            w.cover ?: covers[w.malId], w.title, "${w.friend.name} · ${w.progress}",
                            onClick = { onOpen(w.type, w.malId) },
                        ) {
                            PersonAvatar(
                                w.friend, 24.dp,
                                Modifier.align(Alignment.BottomStart).offset(x = 6.dp, y = (-6).dp)
                                    .border(2.dp, MaterialTheme.colorScheme.background, CircleShape),
                            )
                        }
                    }
                }
            }
            if (activity.isNotEmpty()) {
                item { SectionHeader("Activity") }
                items(activity, key = { it.id }) { a -> ActivityRow(a, onFriend = { onFriend(a.friend.id) }) }
                item { CaughtUp() }
            }
        }
    }
}

@Composable
private fun PersonRow(
    p: Person,
    line: String? = null,
    lineIsError: Boolean = false,
    trailing: @Composable () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Dimens.screen, vertical = Dimens.gapS),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PersonAvatar(p, Dimens.avatarS)
        Column(Modifier.weight(1f).padding(start = Dimens.gapM)) {
            Text(p.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (line != null) {
                Text(
                    line, style = MaterialTheme.typography.bodySmall,
                    color = if (lineIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        trailing()
    }
}

@Composable
private fun ActivityRow(a: Activity, onFriend: () -> Unit) {
    val mine = a.friend.id == "me"
    Row(
        Modifier.fillMaxWidth().padding(start = Dimens.screen, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PersonAvatar(a.friend, Dimens.avatarS, if (mine) Modifier else Modifier.clickable(onClick = onFriend))
        Column(Modifier.weight(1f).padding(start = Dimens.gapM)) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(a.friend.name) }
                    append(" ")
                    append(a.text)
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(a.ago, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CaughtUp() {
    Column(Modifier.fillMaxWidth().padding(top = Dimens.section), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(Dimens.glyph))
        Spacer(Modifier.height(Dimens.gapS))
        Text("You're caught up", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A friend's page: what they watch, their top rated, recent activity. */
@Composable
fun FriendScreen(app: AnymeXApp, id: String, onBack: () -> Unit, onOpen: (MediaType, Long) -> Unit) {
    val social = app.social
    val friends by remember { social.friends() }.collectAsStateWithLifecycle(emptyList())
    val person = friends.firstOrNull { it.id == id }
    var shelf by remember { mutableStateOf<Shelf?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(person?.id) {
        val p = person ?: return@LaunchedEffect
        try {
            shelf = social.shelf(p)
        } catch (_: Exception) {
            error = "Couldn't load ${p.name}'s list."
        }
    }
    val s = shelf
    val covers = rememberCovers(
        app,
        (s?.watching.orEmpty() + s?.topRated.orEmpty()).filter { it.cover == null }.map { it.type to it.malId },
    )

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            "Friend",
            onBack = onBack,
            actions = {
                if (person != null && person.malName != null) {
                    TextButton(onClick = { social.unfollow(person); onBack() }) { Text("Unfollow") }
                }
            },
        ) {
            if (person != null) {
                ProfileBlock(
                    person.name, person.avatarUrl,
                    if (person.malName != null) "Followed on MyAnimeList" else "Friend",
                )
            }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBarPadding.current + Dimens.section)) {
            when {
                error != null -> item {
                    Text(error!!, Modifier.padding(Dimens.screen), color = MaterialTheme.colorScheme.error)
                }
                s == null -> item {
                    Text("Loading…", Modifier.padding(Dimens.screen), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> {
                    item { SectionHeader("Watching") }
                    item { ShelfRow(s.watching, covers, "Not watching anything right now.", onOpen) }
                    item { SectionHeader("Top rated") }
                    item { ShelfRow(s.topRated, covers, "No scores yet.", onOpen) }
                    if (s.recent.isNotEmpty()) {
                        item { SectionHeader("Recently") }
                        items(s.recent) { line ->
                            Text(line, style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = Dimens.screen, vertical = 6.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShelfRow(items: List<ShelfItem>, covers: Map<Long, String>, empty: String, onOpen: (MediaType, Long) -> Unit) {
    if (items.isEmpty()) {
        Text(empty, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Dimens.screen))
        return
    }
    PosterRow {
        items(items, key = { it.malId }) { i ->
            Poster(i.cover ?: covers[i.malId], i.title, i.line, onClick = { onOpen(i.type, i.malId) })
        }
    }
}

/** Pick a friend to recommend [title] to. */
@Composable
fun RecommendDialog(app: AnymeXApp, title: String, onDismiss: () -> Unit) {
    val social = app.social
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val friends by remember { social.friends() }.collectAsStateWithLifecycle(emptyList())
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        title = { Text("Recommend to…") },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        text = {
            LazyColumn {
                items(friends, key = { it.id }) { p ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(Dimens.cardRadius)).clickable {
                            scope.launch {
                                social.recommend(p, title)
                                Toast.makeText(context, "Recommended to ${p.name}", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            }
                        }.padding(vertical = Dimens.gapS, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PersonAvatar(p, Dimens.avatarS)
                        Spacer(Modifier.width(Dimens.gapM))
                        Text(p.name, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
    )
}
