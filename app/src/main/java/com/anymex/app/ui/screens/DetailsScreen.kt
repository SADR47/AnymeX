package com.anymex.app.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anymex.app.AnymeXApp
import com.anymex.app.data.MediaType
import com.anymex.app.data.remote.Node
import com.anymex.app.data.unit
import com.anymex.app.ui.Cover
import com.anymex.app.ui.Dimens
import com.anymex.app.ui.Motion
import com.anymex.app.ui.sharedCover
import kotlinx.coroutines.delay
import java.io.IOException
import java.util.Locale

@Composable
fun DetailsScreen(app: AnymeXApp, type: MediaType, id: Long, onBack: () -> Unit, onEdit: () -> Unit) {
    val library = app.library
    val entry by remember(type, id) { library.entry(type, id) }.collectAsStateWithLifecycle(null)
    var node by remember { mutableStateOf<Node?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(type, id) {
        try {
            node = library.details(type, id)
        } catch (_: IOException) {
            error = "Couldn't load details. Check your connection."
        }
    }

    val n = node
    val e = entry
    val title = n?.title ?: e?.title.orEmpty()
    // Fly the same small picture the list used, then swap to the sharp one once the page has landed.
    var landed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(Motion.MS + 80L); landed = true }
    val small = e?.cover ?: n?.cover
    val cover = if (landed) n?.picture?.large ?: small else small

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Box {
                // Lighter band behind the top half of the cover, like MAL.
                Box(Modifier.fillMaxWidth().height(200.dp).background(MaterialTheme.colorScheme.surfaceContainer))
                Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
                    Row(Modifier.fillMaxWidth().height(Dimens.header).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = Dimens.screen)) {
                        Cover(
                            cover,
                            Modifier.width(180.dp).aspectRatio(0.7f).sharedCover(type, id),
                            shape = RoundedCornerShape(12.dp),
                        )
                        Spacer(Modifier.weight(1f))
                        n?.mean?.let { mean ->
                            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(top = 20.dp)) {
                                Text("Score", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Text(" " + String.format(Locale.US, "%.2f", mean), style = MaterialTheme.typography.titleLarge)
                                }
                            }
                        }
                    }
                }
            }

            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Dimens.screen, vertical = 20.dp),
            )

            if (n != null) {
                val total = n.total(type)
                val facts = listOfNotNull(
                    n.meta().takeIf { it.isNotBlank() },
                    n.statusLabel(),
                    if (total > 0) "$total ${type.unit()}" else null,
                )
                if (facts.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        facts.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
                n.synopsis?.takeIf { it.isNotBlank() }?.let { Synopsis(it) }
            }
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(Dimens.screen))
            }
            Spacer(Modifier.height(120.dp))
        }

        val fabModifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp)
        if (e != null) {
            FloatingActionButton(
                onClick = onEdit,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = fabModifier,
            ) { Icon(Icons.Filled.Edit, contentDescription = "Edit") }
        } else if (n != null) {
            ExtendedFloatingActionButton(
                onClick = { library.add(type, n) },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Add to list") },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = fabModifier,
            )
        }
    }
}

@Composable
private fun Synopsis(text: String) {
    var expanded by remember { mutableStateOf(false) }
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, Motion.spec(), label = "arrow")
    Column(
        Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(horizontal = Dimens.screen, vertical = 16.dp)
            .animateContentSize(Motion.spec()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = if (expanded) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            Icons.Filled.KeyboardArrowDown,
            contentDescription = if (expanded) "Show less" else "Show more",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp).size(28.dp).rotate(rotation),
        )
    }
}
