package com.anymex.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.anymex.app.AnymeXApp
import com.anymex.app.BuildConfig
import com.anymex.app.data.MediaType
import com.anymex.app.data.ThemeMode
import com.anymex.app.data.remote.Me
import com.anymex.app.ui.Dimens
import com.anymex.app.ui.HeaderBand
import kotlinx.coroutines.launch
import java.util.Locale

private enum class Sheet { Theme, StartOn }

private fun ThemeMode.label() = when (this) {
    ThemeMode.System -> "Match phone"
    ThemeMode.Light -> "Light"
    ThemeMode.Amoled -> "AMOLED black"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(app: AnymeXApp) {
    val settings = app.settings
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme by settings.theme.collectAsStateWithLifecycle(ThemeMode.System)
    val tab by settings.defaultTab.collectAsStateWithLifecycle(MediaType.Anime)
    val username by app.authStore.username.collectAsStateWithLifecycle(null)
    var profile by remember { mutableStateOf(app.library.cachedProfile()) }
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    var confirmLogout by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { runCatching { app.library.profile() }.onSuccess { profile = it } }

    Column(Modifier.fillMaxSize()) {
        HeaderBand {
            Row(
                Modifier.fillMaxWidth().height(Dimens.header).padding(horizontal = Dimens.screen),
                verticalAlignment = Alignment.CenterVertically,
            ) { Text("Settings", style = MaterialTheme.typography.titleLarge) }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Dimens.screen)) {
            ProfileCard(profile, username)

            Group("Appearance") {
                SettingRow(Icons.Filled.Palette, "Theme", theme.label()) { sheet = Sheet.Theme }
            }
            Group("Library") {
                SettingRow(Icons.Filled.Home, "Open the app on", tab.name) { sheet = Sheet.StartOn }
            }
            Group("About") {
                SettingRow(Icons.Filled.Feedback, "Send feedback", "Includes app version and phone model") {
                    val body = "\n\n\n---\nAnymeX ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n" +
                        "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "AnymeX feedback")
                        putExtra(Intent.EXTRA_TEXT, body)
                    }
                    context.startActivity(Intent.createChooser(send, "Send feedback"))
                }
                val name = profile?.name ?: username
                if (name != null) {
                    SettingRow(Icons.AutoMirrored.Filled.OpenInNew, "My MyAnimeList profile", null) {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://myanimelist.net/profile/${Uri.encode(name)}")))
                    }
                }
                SettingRow(Icons.Filled.Info, "Version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", onClick = null)
            }

            Spacer(Modifier.height(24.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.10f))
                    .clickable { confirmLogout = true }
                    .padding(16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                Text("  Log out", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleSmall)
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    if (sheet != null) {
        ModalBottomSheet(
            onDismissRequest = { sheet = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = Dimens.screen).navigationBarsPadding().padding(bottom = 16.dp)) {
                when (sheet) {
                    Sheet.Theme -> {
                        Text("Theme", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ThemeMode.entries.forEach { m ->
                                ThemeTile(m, selected = m == theme, Modifier.weight(1f)) {
                                    scope.launch { settings.setTheme(m) }
                                    sheet = null
                                }
                            }
                        }
                    }
                    Sheet.StartOn -> {
                        Text("Open the app on", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 8.dp))
                        MediaType.entries.forEach { t ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        scope.launch { settings.setDefaultTab(t) }
                                        sheet = null
                                    }
                                    .padding(horizontal = 8.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(t.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                if (t == tab) Icon(Icons.Filled.Check, "Selected", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    null -> Unit
                }
            }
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
private fun ProfileCard(profile: Me?, username: String?) {
    Column(
        Modifier.fillMaxWidth().padding(top = 16.dp).clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                if (profile?.picture != null) {
                    AsyncImage(profile.picture, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Icon(Icons.Filled.Person, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            Column(Modifier.padding(start = 16.dp)) {
                Text(
                    profile?.name ?: username ?: "MyAnimeList",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                )
                Text("MyAnimeList account", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val s = profile?.stats
        if (s != null) {
            Row(Modifier.fillMaxWidth().padding(top = 20.dp)) {
                Stat("${s.completed}", "completed", Modifier.weight(1f))
                Stat("${s.episodes}", "episodes", Modifier.weight(1f))
                Stat(String.format(Locale.US, "%.1f", s.days), "days", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 24.dp, bottom = 8.dp),
    )
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        content()
    }
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, value: String?, onClick: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp)) }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (value != null) {
                Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (onClick != null) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A tiny mock screen in the theme's colours. */
@Composable
private fun ThemeTile(mode: ThemeMode, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val (bg, card, line) = when (mode) {
        ThemeMode.Light -> Triple(Color(0xFFF7F7FA), Color(0xFFE6E6EE), Color(0xFF4F4CC4))
        ThemeMode.Amoled -> Triple(Color.Black, Color(0xFF1C1C22), Color(0xFF8F8FFF))
        ThemeMode.System -> Triple(Color(0xFF7A7A86), Color(0xFFB8B8C4), Color(0xFF4F4CC4))
    }
    Column(modifier.clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.fillMaxWidth().aspectRatio(0.62f).clip(RoundedCornerShape(14.dp))
                .border(
                    if (selected) 3.dp else 1.dp,
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    RoundedCornerShape(14.dp),
                )
                .background(bg).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(3) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(18.dp).height(26.dp).clip(RoundedCornerShape(4.dp)).background(card))
                    Column(Modifier.padding(start = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)).background(card))
                        Box(Modifier.fillMaxWidth(0.6f).height(5.dp).clip(RoundedCornerShape(50)).background(line))
                    }
                }
            }
        }
        Text(
            mode.label(),
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
