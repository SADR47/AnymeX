package com.anymex.app.ui.screens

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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.anymex.app.data.social.FriendWatching
import com.anymex.app.data.social.Person
import com.anymex.app.ui.Cover
import com.anymex.app.ui.HeaderBand
import com.anymex.app.ui.SectionLabel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val avatarColors = listOf(
    Color(0xFF7E57C2), Color(0xFF26A69A), Color(0xFFEF6C00),
    Color(0xFF42A5F5), Color(0xFFEC407A), Color(0xFF66BB6A),
)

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

@Composable
fun FriendsScreen(app: AnymeXApp, onOpen: (MediaType, Long) -> Unit) {
    val social = app.social
    val watching by remember { social.watching() }.collectAsStateWithLifecycle(emptyList())
    val activity by remember { social.activity() }.collectAsStateWithLifecycle(emptyList())
    val requested by social.requested.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(emptyList<Person>()) }
    LaunchedEffect(query) {
        delay(200)
        results = social.searchPeople(query)
    }

    // Sample data has no covers; fetch them once from MAL.
    val covers = remember { mutableStateMapOf<Long, String>() }
    LaunchedEffect(watching) {
        watching.filter { it.cover == null && it.malId !in covers }.forEach { w ->
            runCatching { app.library.details(w.type, w.malId).cover }.getOrNull()?.let { covers[w.malId] = it }
        }
    }

    Column(Modifier.fillMaxSize()) {
        HeaderBand {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                Text("Friends", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Find people to add") },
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
                if (results.isEmpty()) {
                    item {
                        Text(
                            "No one found",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp),
                        )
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
            item { Column(Modifier.padding(horizontal = 20.dp)) { SectionLabel("Friends are watching") } }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(watching, key = { it.friend.id + it.malId }) { w ->
                        FriendPoster(w, w.cover ?: covers[w.malId]) { onOpen(w.type, w.malId) }
                    }
                }
            }
            item { Column(Modifier.padding(horizontal = 20.dp)) { SectionLabel("Activity") } }
            items(activity, key = { it.friend.id + it.text }) { a -> ActivityRow(a) }
            item { CaughtUp() }
        }
    }
}

@Composable
private fun FriendPoster(w: FriendWatching, cover: String?, onClick: () -> Unit) {
    Column(Modifier.width(112.dp).clickable(onClick = onClick)) {
        Box {
            Cover(cover, Modifier.fillMaxWidth().height(160.dp))
            Avatar(
                w.friend, 26.dp,
                Modifier.align(Alignment.BottomStart).offset(x = 6.dp, y = (-6).dp)
                    .border(2.dp, MaterialTheme.colorScheme.background, CircleShape),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(w.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            "${w.friend.name} · ${w.progress}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ActivityRow(a: Activity) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(a.friend, 36.dp)
        Spacer(Modifier.width(14.dp))
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(a.friend.name) }
                append(" ")
                append(a.text)
            },
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(a.ago, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CaughtUp() {
    Column(
        Modifier.fillMaxWidth().padding(top = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Filled.CheckCircle, contentDescription = null,
            tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp),
        )
        Spacer(Modifier.height(6.dp))
        Text("You're caught up", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
