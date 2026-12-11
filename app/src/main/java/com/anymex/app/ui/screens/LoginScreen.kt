package com.anymex.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import com.anymex.app.ui.glass

import com.anymex.app.ui.appBackground

import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anymex.app.data.auth.MalAuth
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(app: com.anymex.app.AnymeXApp) {
    val auth = app.auth
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val error by auth.error.collectAsStateWithLifecycle()
    var guestSetup by rememberSaveable { mutableStateOf(false) }
    if (guestSetup) {
        GuestSetup(app, onBack = { guestSetup = false })
        return
    }

    Surface(Modifier.fillMaxSize().appBackground(), color = androidx.compose.ui.graphics.Color.Transparent) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("AnymeX", style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.height(8.dp))
            Text(
                "Your anime and manga list, synced with MyAnimeList.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(32.dp))
            com.anymex.app.ui.PillButton(
                "Log in with MyAnimeList",
                onClick = {
                    scope.launch { CustomTabsIntent.Builder().build().launchUrl(context, auth.loginUri()) }
                },
                enabled = auth.isConfigured,
                accent = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(12.dp))
            com.anymex.app.ui.PillButton(
                "Continue without account",
                onClick = { guestSetup = true },
                modifier = Modifier.fillMaxWidth(),
                filled = false,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Your list stays on this phone. You can link MyAnimeList later in Settings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            val message = if (!auth.isConfigured) "This build has no MAL Client ID." else error
            if (message != null) {
                Spacer(Modifier.height(16.dp))
                Text(message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
            }
        }
    }
}

/** Guest start: a name (needed) and a picture (optional), so You never shows an empty profile. */
@Composable
private fun GuestSetup(app: com.anymex.app.AnymeXApp, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf("") }
    var picture by rememberSaveable { mutableStateOf<String?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { picture = app.authStore.savePicture(uri) ?: picture }
    }
    BackHandler(onBack = onBack)
    Surface(Modifier.fillMaxSize().appBackground(), color = androidx.compose.ui.graphics.Color.Transparent) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("What should we call you?", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            Box(
                Modifier.size(96.dp).clip(CircleShape).clickable {
                    pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                contentAlignment = Alignment.Center,
            ) {
                if (picture != null) {
                    com.anymex.app.ui.Avatar(name.ifBlank { "?" }, picture, 96.dp)
                } else {
                    Box(Modifier.fillMaxSize().glass(CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.AddAPhoto, contentDescription = "Add a picture", modifier = Modifier.size(com.anymex.app.ui.Dimens.glyphL))
                    }
                }
            }
            Text(
                if (picture == null) "Add a picture (optional)" else "Change picture",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            Spacer(Modifier.height(24.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(32) },
                placeholder = { Text("Your name") },
                singleLine = true,
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(24.dp))
            com.anymex.app.ui.PillButton(
                "Start",
                onClick = {
                    app.scope.launch {
                        app.authStore.setGuestPicture(picture)
                        app.authStore.startGuest(name.trim())
                    }
                },
                enabled = name.isNotBlank(),
                accent = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            com.anymex.app.ui.PillButton("Back", onClick = onBack, filled = false, modifier = Modifier.fillMaxWidth())
        }
    }
}
