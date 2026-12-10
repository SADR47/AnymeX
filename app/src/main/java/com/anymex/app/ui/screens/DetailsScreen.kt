package com.anymex.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.anymex.app.data.LibraryRepository
import com.anymex.app.data.ListFilter
import com.anymex.app.data.MediaType
import com.anymex.app.data.local.EntryEntity
import com.anymex.app.data.malStatuses
import com.anymex.app.data.remote.Details
import java.io.IOException
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailsScreen(library: LibraryRepository, type: MediaType, id: Long, onBack: () -> Unit) {
    val entry by remember(type, id) { library.entry(type, id) }.collectAsStateWithLifecycle(null)
    var details by remember { mutableStateOf<Details?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(type, id) {
        try {
            details = library.details(type, id)
        } catch (_: IOException) {
            error = "Couldn't load details"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        val d = details
        val e = entry
        val title = d?.title ?: e?.title.orEmpty()
        val cover = d?.picture?.large ?: d?.picture?.medium ?: e?.cover
        val total = d?.total(type)?.takeIf { it > 0 } ?: e?.total ?: 0
        val unit = if (type == MediaType.Anime) "episodes" else "chapters"

        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Row {
                AsyncImage(
                    model = cover,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(width = 110.dp, height = 156.dp).clip(RoundedCornerShape(8.dp)),
                )
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (total > 0) "$total $unit" else "? $unit",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            error?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = MaterialTheme.colorScheme.error)
            }

            d?.synopsis?.takeIf { it.isNotBlank() }?.let { Synopsis(it) }

            Spacer(Modifier.height(24.dp))
            if (e == null) {
                Button(
                    onClick = { library.add(type, id, title, cover, total) },
                    enabled = title.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Add to list") }
            } else {
                Editor(library, type, e, unit)
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun Synopsis(text: String) {
    var expanded by remember { mutableStateOf(false) }
    Spacer(Modifier.height(16.dp))
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        maxLines = if (expanded) Int.MAX_VALUE else 5,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.clickable { expanded = !expanded },
    )
}

@Composable
private fun Editor(library: LibraryRepository, type: MediaType, e: EntryEntity, unit: String) {
    val id = e.malId

    Label("Status")
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ListFilter.entries.forEach { f ->
            FilterChip(
                selected = e.status in f.malStatuses(type),
                onClick = { library.setStatus(type, id, f) },
                label = { Text(f.label(type)) },
            )
        }
    }

    Label("Progress")
    var text by remember { mutableStateOf(e.progress.toString()) }
    LaunchedEffect(e.progress) { text = e.progress.toString() }
    Row(verticalAlignment = Alignment.CenterVertically) {
        FilledTonalButton(onClick = { library.setProgress(type, id, e.progress - 1) }, enabled = e.progress > 0) {
            Text("−")
        }
        Spacer(Modifier.width(12.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { v ->
                val digits = v.filter(Char::isDigit).take(5)
                text = digits
                digits.toIntOrNull()?.let { library.setProgress(type, id, it) }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center),
            modifier = Modifier.width(96.dp),
        )
        Spacer(Modifier.width(12.dp))
        FilledTonalButton(
            onClick = { library.setProgress(type, id, e.progress + 1) },
            enabled = e.total == 0 || e.progress < e.total,
        ) { Text("+1") }
        Spacer(Modifier.width(12.dp))
        Text(
            "/ ${if (e.total > 0) e.total else "?"} $unit",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    Label("Score")
    var score by remember { mutableFloatStateOf(e.score.toFloat()) }
    LaunchedEffect(e.score) { score = e.score.toFloat() }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Slider(
            value = score,
            onValueChange = { score = it },
            onValueChangeFinished = { library.setScore(type, id, score.roundToInt()) },
            valueRange = 0f..10f,
            steps = 9,
            modifier = Modifier.weight(1f),
        )
        Text(
            if (score.roundToInt() == 0) "–" else score.roundToInt().toString(),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.End,
            modifier = Modifier.width(40.dp),
        )
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
    )
}
