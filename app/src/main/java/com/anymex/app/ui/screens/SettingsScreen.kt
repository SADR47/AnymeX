package com.anymex.app.ui.screens

import com.anymex.app.ui.contentWidth
import com.anymex.app.ui.pill

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.imageLoader
import com.anymex.app.AnymeXApp
import com.anymex.app.BuildConfig
import com.anymex.app.data.MediaType
import com.anymex.app.data.ThemeMode
import com.anymex.app.ui.Dimens
import com.anymex.app.ui.LiquidPillRow
import com.anymex.app.ui.ScreenHeader
import com.anymex.app.ui.SectionHeader
import com.anymex.app.ui.glass
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Confirm { Logout, ResetGuest, ClearCache }

@OptIn(coil.annotation.ExperimentalCoilApi::class)
@Composable
fun SettingsScreen(app: AnymeXApp, onBack: () -> Unit) {
    val settings = app.settings
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme by settings.theme.collectAsStateWithLifecycle(ThemeMode.Dark)
    val tab by settings.defaultTab.collectAsStateWithLifecycle(MediaType.Anime)
    val hapticsOn by settings.haptics.collectAsStateWithLifecycle(true)
    val ahead by settings.downloadAhead.collectAsStateWithLifecycle(com.anymex.app.data.DownloadAhead.WifiOnly)
    // Space used by saved covers and title info, refreshed after clearing.
    var cacheTick by remember { mutableStateOf(0) }
    val cacheSize by produceState<Long?>(null, cacheTick) {
        value = withContext(Dispatchers.IO) { (context.imageLoader.diskCache?.size ?: 0L) + app.library.cacheBytes() }
    }
    val guest by app.authStore.isGuest.collectAsStateWithLifecycle(false)
    val guestName by app.authStore.guestName.collectAsStateWithLifecycle("You")
    val username by app.authStore.username.collectAsStateWithLifecycle(null)
    var profile by remember { mutableStateOf(app.library.cachedProfile()) }
    var confirm by remember { mutableStateOf<Confirm?>(null) }
    var renaming by remember { mutableStateOf(false) }

    LaunchedEffect(guest) { if (!guest) runCatching { app.library.profile() }.onSuccess { profile = it } }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = runCatching {
                val text = app.library.exportBackup()
                withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)!!.use { it.write(text.toByteArray()) } }
            }.isSuccess
            toast(if (ok) "Backup saved" else "Couldn't save the backup")
        }
    }
    val pickPicture = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch { app.authStore.savePicture(uri)?.let { app.authStore.setGuestPicture(it) } }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val n = runCatching {
                val text = withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }
                app.library.importBackup(text)
            }.getOrNull()
            toast(if (n != null) "Restored $n titles" else "That file isn't an AnymeX backup")
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Settings", onBack = onBack)
        Column(
            Modifier.contentWidth().fillMaxHeight().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(horizontal = Dimens.screen),
        ) {
            Group("Appearance") {
                ChoiceRow(Icons.Rounded.Palette, "Theme") {
                    LiquidPillRow(
                        listOf("Light", "Dark"), if (theme == ThemeMode.Light) 0 else 1,
                        onSelect = { scope.launch { settings.setTheme(if (it == 0) ThemeMode.Light else ThemeMode.Dark) } },
                        scrollable = false, framed = true, height = 30.dp,
                    )
                }
                ChoiceRow(Icons.Rounded.Home, "Start on") {
                    LiquidPillRow(
                        MediaType.entries.map { it.name }, MediaType.entries.indexOf(tab),
                        onSelect = { scope.launch { settings.setDefaultTab(MediaType.entries[it]) } },
                        scrollable = false, framed = true, height = 30.dp,
                    )
                }
                ChoiceRow(Icons.Rounded.Vibration, "Haptics") {
                    LiquidPillRow(
                        listOf("Off", "On"), if (hapticsOn) 1 else 0,
                        onSelect = { scope.launch { settings.setHaptics(it == 1) } },
                        scrollable = false, framed = true, height = 30.dp,
                    )
                }
            }

            Group("Account") {
                if (guest) {
                    SettingRow(Icons.Rounded.Person, "Name", guestName) { renaming = true }
                    SettingRow(Icons.Rounded.AddAPhoto, "Picture", "Choose a photo") {
                        pickPicture.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    SettingRow(Icons.Rounded.Link, "Link MyAnimeList", "Uploads your list and keeps it in sync") {
                        scope.launch { CustomTabsIntent.Builder().build().launchUrl(context, app.auth.loginUri()) }
                    }
                } else {
                    val name = profile?.name ?: username
                    if (name != null) {
                        SettingRow(Icons.AutoMirrored.Rounded.OpenInNew, "MyAnimeList profile", name) {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://myanimelist.net/profile/${Uri.encode(name)}")))
                        }
                    }
                }
            }
            if (guest) {
                Text(
                    "Your list is only on this phone. Back it up, or link MyAnimeList.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Dimens.gapS, start = 4.dp),
                )
            }

            Group("Data") {
                ChoiceRow(Icons.Rounded.CloudDownload, "Download ahead") {
                    LiquidPillRow(
                        com.anymex.app.data.DownloadAhead.entries.map { it.label }, ahead.ordinal,
                        onSelect = { scope.launch { settings.setDownloadAhead(com.anymex.app.data.DownloadAhead.entries[it]) } },
                        scrollable = false, framed = true, height = 30.dp,
                    )
                }
                Text(
                    "Saves covers and title info for your whole list, so pages open instantly. Wi-Fi only keeps your mobile data for what you open.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Dimens.gapL, vertical = 4.dp),
                )
                SettingRow(Icons.Rounded.Upload, "Back up", "Save your list to a file") {
                    backup.launch("anymex-backup-${LocalDate.now()}.json")
                }
                SettingRow(Icons.Rounded.Download, "Restore", "Bring a list back from a backup file") {
                    restore.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                }
                SettingRow(
                    Icons.Rounded.CleaningServices, "Clear cache",
                    (cacheSize?.let { "${android.text.format.Formatter.formatShortFileSize(context, it)} used · " } ?: "") + "Covers and saved title info. Your list stays.",
                ) {
                    confirm = Confirm.ClearCache
                }
            }

            Group("About") {
                SettingRow(Icons.Rounded.Feedback, "Send feedback", "Includes app version and phone model") {
                    val body = "\n\n\n---\nAnymeX ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n" +
                        "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "AnymeX feedback")
                        putExtra(Intent.EXTRA_TEXT, body)
                    }
                    context.startActivity(Intent.createChooser(send, "Send feedback"))
                }
                SettingRow(Icons.Rounded.Info, "Version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", onClick = null)
            }

            Spacer(Modifier.height(Dimens.section))
            Row(
                Modifier.fillMaxWidth().height(Dimens.button).pill()
                    .clickable { confirm = if (guest) Confirm.ResetGuest else Confirm.Logout },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, null, modifier = Modifier.size(Dimens.glyph))
                Text(if (guest) "  Start over" else "  Log out", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(Dimens.section))
        }
    }

    confirm?.let { c ->
        val (title, text, action) = when (c) {
            Confirm.Logout -> Triple("Log out?", "Your list stays on MyAnimeList. Changes not yet synced will be lost.", "Log out")
            Confirm.ResetGuest -> Triple("Start over?", "This deletes the list on this phone. Back it up first if you want to keep it.", "Delete")
            Confirm.ClearCache -> Triple("Clear cache?", "Covers and title info download again when you need them.", "Clear")
        }
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(title) },
            text = { Text(text) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    when (c) {
                        Confirm.ClearCache -> scope.launch {
                            withContext(Dispatchers.IO) {
                                context.imageLoader.memoryCache?.clear()
                                context.imageLoader.diskCache?.clear()
                                app.library.clearCache()
                            }
                            cacheTick++
                            toast("Cache cleared")
                        }
                        else -> app.scope.launch { app.logout() }
                    }
                }) { Text(action) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        )
    }

    if (renaming) {
        var value by remember { mutableStateOf(guestName) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Your name") },
            text = { OutlinedTextField(value, { value = it.take(32) }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    renaming = false
                    scope.launch { app.authStore.setGuestName(value) }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancel") } },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        )
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    SectionHeader(title, inset = false)
    Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(Dimens.cardRadius))) { content() }
}

@Composable
private fun IconBubble(icon: ImageVector) {
    Box(Modifier.size(36.dp).glass(CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(Dimens.glyph))
    }
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, value: String?, onClick: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = Dimens.gapL, vertical = Dimens.gapM),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBubble(icon)
        Column(Modifier.weight(1f).padding(start = Dimens.gapM)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (value != null) {
                Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (onClick != null) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(Dimens.glyph))
        }
    }
}

/** A setting whose choice sits right in the row (a liquid pill switch), no extra sheet. */
@Composable
private fun ChoiceRow(icon: ImageVector, title: String, control: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Dimens.gapL, vertical = Dimens.gapM),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBubble(icon)
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(start = Dimens.gapM))
        control()
    }
}
