package com.anymex.app.ui.screens

import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

import com.anymex.app.ui.glass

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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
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
import androidx.compose.ui.draw.clip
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
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)),
    ) {
        ScreenHeader(
            "Edit",
            onBack = onClose,
            backIcon = Icons.Rounded.Close,
            actions = {
                TextButton(onClick = {
                    library.save(type, id, status, progress, score)
                    onClose()
                }) { Text("Save", style = MaterialTheme.typography.labelLarge) }
            },
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dimens.screen),
        ) {
            Text(e.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = Dimens.gapS))

            SectionHeader(
                "Status",
                trailing = if (e.airing) (if (type == MediaType.Anime) "Airing" else "Publishing") else null,
                inset = false,
            )
            ListFilter.entries.chunked(3).forEach { rowItems ->
                Row(
                    Modifier.fillMaxWidth().padding(bottom = Dimens.gapS),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.gapS),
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

            SectionHeader("Progress", trailing = "${if (e.total > 0) e.total else "?"} ${if (type == MediaType.Anime) "Episodes" else "Chapters"}", inset = false)
            val max = if (e.total > 0) e.total else maxOf(progress + 200, 500)
            HorizontalPicker(
                values = (0..max).toList(),
                selectedIndex = progress.coerceIn(0, max),
                onSelected = { progress = it },
                label = { it.toString() },
            )

            SectionHeader("Score", trailing = if (score == 0) scoreNames[0] else "$score · ${scoreNames[score]}", inset = false)
            HorizontalPicker(
                values = scoreValues,
                selectedIndex = scoreValues.indexOf(score).coerceAtLeast(0),
                onSelected = { score = scoreValues[it] },
                label = { if (it == 0) "–" else it.toString() },
            )
            Spacer(Modifier.height(Dimens.section))
        }
        TextButton(
            onClick = { confirmRemove = true },
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
            modifier = Modifier.padding(Dimens.gapS),
        ) {
            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(Dimens.glyph))
            Spacer(Modifier.width(Dimens.gapS))
            Text("Remove from list", style = MaterialTheme.typography.labelLarge)
        }
    }

    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Remove ${e.title}?") },
            text = { Text("It will be removed from your MyAnimeList list.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemove = false
                    library.remove(type, id)
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancel") } },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        )
    }
}

@Composable
private fun StatusButton(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    val bg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f),
        Motion.spec(200), label = "bg",
    )
    Box(
        modifier.height(Dimens.button).glass(RoundedCornerShape(50), selected = selected)
            .clickable(role = Role.RadioButton) {
                if (!selected) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}
