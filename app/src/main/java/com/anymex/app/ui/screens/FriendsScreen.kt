package com.anymex.app.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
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
import com.anymex.app.ui.SectionLabel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val avatarColors = listOf(
    Color(0xFF7E57C2), Color(0xFF26A69A), Color(0xFFEF6C00),
    Color(0xFF42A5F5), Color(0xFFEC407A), Color(0xFF66BB6A),
)

private const val INVITE_TEXT =
    "Track anime with me on AnymeX: https://github.com/SADR47/AnymeX/releases/latest"

@Composable
fun Avatar(person: Person, size: Dp, modifier: Modifier = Modifier) {
    val bg = avatarColors[(person.id.hashCode() and 0x7fffffff) % avatarColors.size]
    Box(modifier.size(size).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        if (person.avatarUrl != null) {
            Cover(person.avatarUrl, Modifier.fillMaxSize(), CircleShape)
        } else {
            Text(
                person.name.take(1).uppercase(),
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = (size.value * 0.45f).sp,
            )
        }
    }
}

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
fun FriendsScreen(app: AnymeXApp, onOpen: (MediaType, Long) -> Unit, onFriend: (String) -> Unit) {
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
        HeaderBand {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Friends", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f))
                    IconButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, INVITE_TEXT)
                        context.startActivity(Intent.createChooser(send, "Invite friends"))
                    }) { Icon(Icons.Filled.PersonAdd, contentDescription = "Invite friends") }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Find people or a MAL username") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, contentDescription = "Clear") }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(50),
                )
            }
        }

        if (query.isNotBlank()) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
                if (isMalUsername(query)) {
                    item {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Avatar(Person("mal:${query.trim()}", query.trim()), 40.dp)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(query.trim(), style = MaterialTheme.typography.titleSmall)
                                Text(followError ?: "Follow on MyAnimeList", style = MaterialTheme.typography.bodySmall,
                                    color = if (followError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            val already = friends.any { it.malName.equals(query.trim(), ignoreCase = true) }
                            if (already) {
                                OutlinedButton(onClick = {}, enabled = false) { Text("Following") }
                            } else {
                                FilledTonalButton(enabled = !following, onClick = {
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
                                }) { Text("Follow") }
                            }
                        }
                    }
                }
                items(results, key = { it.id }) { p ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(p, 40.dp)
                        Spacer(Modifier.width(14.dp))
                        Text(p.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        if (p.id in requested) {
                            OutlinedButton(onClick = {}, enabled = false) { Text("Requested") }
                        } else {
                            FilledTonalButton(onClick = { scope.launch { social.requestFriend(p) } }) { Text("Add") }
                        }
                    }
                }
            }
        } else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(friends, key = { it.id }) { p ->
                        Column(
                            Modifier.width(60.dp).clickable { onFriend(p.id) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Avatar(p, 52.dp)
                            Spacer(Modifier.height(6.dp))
                            Text(p.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            item { Column(Modifier.padding(horizontal = 20.dp)) { SectionLabel("Friends are watching") } }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(watching, key = { it.friend.id + it.malId }) { w ->
                        Column(Modifier.width(112.dp).clickable { onOpen(w.type, w.malId) }) {
                            Box {
                                Cover(w.cover ?: covers[w.malId], Modifier.fillMaxWidth().height(160.dp))
                                Avatar(
                                    w.friend, 26.dp,
                                    Modifier.align(Alignment.BottomStart).offset(x = 6.dp, y = (-6).dp)
                                        .border(2.dp, MaterialTheme.colorScheme.background, CircleShape),
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(w.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${w.friend.name} · ${w.progress}", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            item { Column(Modifier.padding(horizontal = 20.dp)) { SectionLabel("Activity") } }
            items(activity, key = { it.id }) { a ->
                ActivityRow(a, a.id in hearted, onHeart = { social.toggleHeart(a.id) }, onFriend = { onFriend(a.friend.id) })
            }
            item { CaughtUp() }
        }
    }
}

@Composable
private fun ActivityRow(a: Activity, hearted: Boolean, onHeart: () -> Unit, onFriend: () -> Unit) {
    val mine = a.friend.id == "me"
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(a.friend, 36.dp, if (mine) Modifier else Modifier.clickable(onClick = onFriend))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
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
        if (!mine) {
            IconButton(onClick = onHeart) {
                Icon(
                    if (hearted) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = if (hearted) "Remove heart" else "Heart",
                    tint = if (hearted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun CaughtUp() {
    Column(Modifier.fillMaxWidth().padding(top = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(6.dp))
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
        HeaderBand {
            Row(Modifier.padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                if (person != null) {
                    Avatar(person, 48.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(person.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (person.malName != null) "Followed on MyAnimeList" else "Friend · sample",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (person.malName != null) {
                        TextButton(onClick = { social.unfollow(person); onBack() }) { Text("Unfollow") }
                    }
                }
            }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            when {
                error != null -> item { Text(error!!, Modifier.padding(20.dp), color = MaterialTheme.colorScheme.error) }
                s == null -> item {
                    Text("Loading…", Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> {
                    item { Column(Modifier.padding(horizontal = 20.dp)) { SectionLabel("Watching") } }
                    item { ShelfRow(s.watching, covers, "Not watching anything right now.", onOpen) }
                    item { Column(Modifier.padding(horizontal = 20.dp)) { SectionLabel("Top rated") } }
                    item { ShelfRow(s.topRated, covers, "No scores yet.", onOpen) }
                    if (s.recent.isNotEmpty()) {
                        item { Column(Modifier.padding(horizontal = 20.dp)) { SectionLabel("Recently") } }
                        items(s.recent) { line ->
                            Text(line, style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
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
            modifier = Modifier.padding(horizontal = 20.dp))
        return
    }
    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(items, key = { it.malId }) { i ->
            Column(Modifier.width(104.dp).clickable { onOpen(i.type, i.malId) }) {
                Cover(i.cover ?: covers[i.malId], Modifier.fillMaxWidth().height(148.dp))
                Spacer(Modifier.height(6.dp))
                Text(i.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(i.line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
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
        text = {
            LazyColumn {
                items(friends, key = { it.id }) { p ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                            scope.launch {
                                social.recommend(p, title)
                                Toast.makeText(context, "Recommended to ${p.name}", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            }
                        }.padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(p, 36.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(p.name, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
    )
}
