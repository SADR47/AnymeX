package com.anymex.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anymex.app.AnymeXApp
import com.anymex.app.BuildConfig
import androidx.compose.material3.TextButton
import com.anymex.app.data.MediaType
import com.anymex.app.data.ThemeMode
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(app: AnymeXApp) {
    val settings = app.settings
    val username by app.authStore.username.collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    val theme by settings.theme.collectAsStateWithLifecycle(ThemeMode.System)
    val tab by settings.defaultTab.collectAsStateWithLifecycle(MediaType.Anime)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Section("Theme")
        Choice(ThemeMode.entries, theme, { if (it == ThemeMode.Amoled) "AMOLED" else it.name }) {
            scope.launch { settings.setTheme(it) }
        }
        Section("Default tab")
        Choice(MediaType.entries, tab, { it.name }) {
            scope.launch { settings.setDefaultTab(it) }
        }
        Section("MyAnimeList account")
        ListItem(
            headlineContent = { Text(username ?: "Logged in") },
            trailingContent = {
                TextButton(onClick = { app.scope.launch { app.logout() } }) { Text("Log out") }
            },
        )
        ListItem(
            headlineContent = { Text("Version") },
            supportingContent = { Text(BuildConfig.VERSION_NAME) },
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}

@Composable
private fun Section(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
    )
}

@Composable
private fun <T> Choice(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        options.forEachIndexed { i, o ->
            SegmentedButton(
                selected = o == selected,
                onClick = { onSelect(o) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
            ) { Text(label(o), maxLines = 1) }
        }
    }
}
