package com.anymex.app.ui.screens

import com.anymex.app.ui.AnimatedCount
import com.anymex.app.ui.LocalBarPadding
import com.anymex.app.ui.glass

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anymex.app.AnymeXApp
import com.anymex.app.data.MediaType
import com.anymex.app.data.Progress
import com.anymex.app.data.remote.Me
import com.anymex.app.ui.Cover
import com.anymex.app.ui.HeaderBand
import java.util.Locale
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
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

@Composable
fun YouScreen(app: AnymeXApp, onOpen: (MediaType, Long) -> Unit, onSettings: () -> Unit) {
    val library = app.library
    var me by remember { mutableStateOf<Me?>(library.cachedProfile()) }
    LaunchedEffect(Unit) { runCatching { library.profile() }.getOrNull()?.let { me = it } }
    val all by remember { library.all() }.collectAsStateWithLifecycle(emptyList())

    val topRated = remember(all) { all.filter { it.status == "completed" && it.score > 0 }.sortedByDescending { it.score }.take(12) }
    val finishedYear = remember(all) { Progress.finishedThisYear(all) }
    val inProgress = all.count { it.status == "watching" || it.status == "reading" }
    val stats = me?.stats

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            "You",
            actions = { IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, contentDescription = "Settings") } },
        ) {
            ProfileBlock(me?.name ?: "You", me?.picture, me?.joinedAt?.take(4)?.let { "On MyAnimeList since $it" })
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBarPadding.current + Dimens.section)) {
            item {
                Row(
                    Modifier.padding(start = Dimens.screen, end = Dimens.screen, top = Dimens.gapL),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.gapS),
                ) {
                    StatTile(stats?.episodes?.toFloat(), { "${it.toInt()}" }, "episodes", Modifier.weight(1f))
                    StatTile(stats?.days?.toFloat(), { String.format(Locale.US, "%.1f", it) }, "days", Modifier.weight(1f))
                    StatTile(stats?.meanScore?.toFloat()?.takeIf { it > 0 }, { String.format(Locale.US, "%.2f", it) }, "mean score", Modifier.weight(1f))
                }
            }
            item {
                Column {
                    SectionHeader("This year")
                    Row(Modifier.padding(horizontal = Dimens.screen), horizontalArrangement = Arrangement.spacedBy(Dimens.gapS)) {
                        StatTile(finishedYear.toFloat(), { "${it.toInt()}" }, "finished", Modifier.weight(1f))
                        StatTile(inProgress.toFloat(), { "${it.toInt()}" }, "in progress", Modifier.weight(1f))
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
