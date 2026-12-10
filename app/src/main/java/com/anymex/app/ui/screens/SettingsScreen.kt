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
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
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

private enum class Sheet { Theme, StartOn }

private fun ThemeMode.label() = when (this) {
    ThemeMode.System -> "Match phone"
    ThemeMode.Light -> "Light"
    ThemeMode.Amoled -> "AMOLED black"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(app: AnymeXApp, onBack: () -> Unit) {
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
        ScreenHeader("Settings", onBack = onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Dimens.screen)) {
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

            Spacer(Modifier.height(Dimens.section))
            Row(
                Modifier.fillMaxWidth().card().clickable { confirmLogout = true }.padding(Dimens.gapL),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, null, modifier = Modifier.size(18.dp))
                Text("  Log out", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(Dimens.section))
        }
    }

    if (sheet != null) {
        ModalBottomSheet(
            onDismissRequest = { sheet = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = Dimens.screen).navigationBarsPadding().padding(bottom = Dimens.gapL)) {
                when (sheet) {
                    Sheet.Theme -> {
                        Text("Theme", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = Dimens.gapS))
                        ThemeMode.entries.forEach { m ->
                            ChoiceRow(m.label(), m == theme) {
                                scope.launch { settings.setTheme(m) }
                                sheet = null
                            }
                        }
                    }
                    Sheet.StartOn -> {
                        Text("Open the app on", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = Dimens.gapS))
                        MediaType.entries.forEach { t ->
                            ChoiceRow(t.name, t == tab) {
                                scope.launch { settings.setDefaultTab(t) }
                                sheet = null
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
                TextButton(onClick = {
                    confirmLogout = false
                    app.scope.launch { app.logout() }
                }) { Text("Log out") }
            },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Cancel") } },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    SectionHeader(title, inset = false)
    Column(Modifier.fillMaxWidth().card()) { content() }
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, value: String?, onClick: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = Dimens.gapL, vertical = Dimens.gapM),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(Dimens.avatarS).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, modifier = Modifier.size(18.dp)) }
        Column(Modifier.weight(1f).padding(start = Dimens.gapM)) {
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

@Composable
private fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Dimens.cardRadius)).clickable(onClick = onClick)
            .padding(horizontal = Dimens.gapS, vertical = Dimens.gapL),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (selected) Icon(Icons.Filled.Check, "Selected")
    }
}
