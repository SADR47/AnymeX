package com.anymex.app.ui.screens

import android.content.Intent
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anymex.app.AnymeXApp
import com.anymex.app.BuildConfig
import com.anymex.app.data.MediaType
import com.anymex.app.data.ThemeMode
import com.anymex.app.ui.Dimens
import com.anymex.app.ui.Divider
import com.anymex.app.ui.HeaderBand
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(app: AnymeXApp) {
    val settings = app.settings
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme by settings.theme.collectAsStateWithLifecycle(ThemeMode.System)
    val tab by settings.defaultTab.collectAsStateWithLifecycle(MediaType.Anime)
    val username by app.authStore.username.collectAsStateWithLifecycle(null)
    var confirmLogout by remember { mutableStateOf(false) }
    val itemColors = ListItemDefaults.colors(containerColor = Color.Transparent)

    Column(Modifier.fillMaxSize()) {
        HeaderBand {
            Row(
                Modifier.fillMaxWidth().height(Dimens.header).padding(horizontal = Dimens.screen),
                verticalAlignment = Alignment.CenterVertically,
            ) { Text("Settings", style = MaterialTheme.typography.titleLarge) }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Section("Theme")
            Choice(ThemeMode.entries, theme, { if (it == ThemeMode.Amoled) "AMOLED" else it.name }) {
                scope.launch { settings.setTheme(it) }
            }
            Section("Open the app on")
            Choice(MediaType.entries, tab, { it.name }) { scope.launch { settings.setDefaultTab(it) } }

            Section("MyAnimeList account")
            ListItem(
                headlineContent = { Text(username ?: "Logged in") },
                trailingContent = {
                    TextButton(
                        onClick = { confirmLogout = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) { Text("Log out") }
                },
                colors = itemColors,
            )
            Divider()

            Section("About")
            ListItem(
                headlineContent = { Text("Send feedback") },
                supportingContent = { Text("Includes the app version and your phone model") },
                modifier = Modifier.clickable {
                    val body = "\n\n\n---\nAnymeX ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n" +
                        "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "AnymeX feedback")
                        putExtra(Intent.EXTRA_TEXT, body)
                    }
                    context.startActivity(Intent.createChooser(send, "Send feedback"))
                },
                colors = itemColors,
            )
            ListItem(
                headlineContent = { Text("Version") },
                supportingContent = { Text("${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})") },
                colors = itemColors,
            )
        }
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Log out?") },
            text = { Text("Your list stays on MyAnimeList. Changes not yet synced will be lost.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmLogout = false
                        app.scope.launch { app.logout() }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Log out") }
            },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Cancel") } },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }
}

@Composable
private fun Section(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = Dimens.screen, end = Dimens.screen, top = 24.dp, bottom = 8.dp),
    )
}

@Composable
private fun <T> Choice(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = Dimens.screen)) {
        options.forEachIndexed { i, o ->
            SegmentedButton(
                selected = o == selected,
                onClick = { onSelect(o) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
            ) { Text(label(o), maxLines = 1) }
        }
    }
}
