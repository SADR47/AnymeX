package com.anymex.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anymex.app.AnymeXApp
import com.anymex.app.data.ListFilter
import com.anymex.app.data.MediaType
import com.anymex.app.data.label
import com.anymex.app.data.malStatus
import com.anymex.app.data.unit
import com.anymex.app.ui.Dimens
import com.anymex.app.ui.Divider
import com.anymex.app.ui.HorizontalPicker
import com.anymex.app.ui.Motion
import com.anymex.app.ui.SectionLabel

private val scoreNames = listOf(
    "Not yet scored", "Appalling", "Horrible", "Very bad", "Bad", "Average",
    "Fine", "Good", "Very good", "Great", "Masterpiece",
)

/** MAL's order: "-", 10, 9 … 1. MAL only accepts whole scores. */
private val scoreValues = listOf(0, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1)

@Composable
fun EditorScreen(app: AnymeXApp, type: MediaType, id: Long, onClose: () -> Unit) {
    val library = app.library
    val entry by remember(type, id) { library.entry(type, id) }.collectAsStateWithLifecycle(null)
    var seen by remember { mutableStateOf(false) }
    val e = entry
    LaunchedEffect(e == null) {
        if (e != null) seen = true else if (seen) onClose()
    }
    if (e == null) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        return
    }

    var status by rememberSaveable { mutableStateOf(e.status) }
    var progress by rememberSaveable { mutableIntStateOf(e.progress) }
    var score by rememberSaveable { mutableIntStateOf(e.score) }
    var confirmRemove by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(
            Modifier.fillMaxWidth().height(Dimens.header).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Close without saving") }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = {
                library.save(type, id, status, progress, score)
                onClose()
            }) { Text("Save", style = MaterialTheme.typography.titleMedium) }
        }
        Divider()
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        ) {
            Text(e.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 20.dp))

            SectionLabel("Status", trailing = if (e.airing) (if (type == MediaType.Anime) "Airing" else "Publishing") else null)
            ListFilter.entries.chunked(3).forEach { rowItems ->
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowItems.forEach { f ->
                        StatusButton(
                            label = if (f == ListFilter.Planned) {
                                if (type == MediaType.Anime) "Plan to watch" else "Plan to read"
                            } else f.label(type),
                            selected = status == f.malStatus(type),
                            onClick = {
                                status = f.malStatus(type)
                                if (f == ListFilter.Completed && e.total > 0) progress = e.total
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                }
            }

            SectionLabel("Progress", trailing = "${if (e.total > 0) e.total else "??"} ${type.unit()}")
            val max = if (e.total > 0) e.total else maxOf(progress + 200, 500)
            HorizontalPicker(
                values = (0..max).toList(),
                selectedIndex = progress.coerceIn(0, max),
                onSelected = { progress = it },
                label = { it.toString() },
            )

            SectionLabel("Score")
            Text(
                if (score == 0) scoreNames[0] else "$score · ${scoreNames[score]}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.CenterHorizontally)
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(2.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
            Spacer(Modifier.height(8.dp))
            HorizontalPicker(
                values = scoreValues,
                selectedIndex = scoreValues.indexOf(score).coerceAtLeast(0),
                onSelected = { score = scoreValues[it] },
                label = { if (it == 0) "–" else it.toString() },
            )
            Spacer(Modifier.height(32.dp))
        }
        Divider()
        TextButton(
            onClick = { confirmRemove = true },
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
        ) {
            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Remove from list", style = MaterialTheme.typography.labelLarge)
        }
    }

    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Remove ${e.title}?") },
            text = { Text("It will be removed from your MyAnimeList list.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmRemove = false
                        library.remove(type, id)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancel") } },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }
}

@Composable
private fun StatusButton(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val bg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.background,
        Motion.spec(200), label = "bg",
    )
    val border by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.outline,
        Motion.spec(200), label = "border",
    )
    val shape = RoundedCornerShape(Dimens.corner)
    Box(
        modifier.height(48.dp).background(bg, shape).border(1.dp, border, shape)
            .clickable(role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}
