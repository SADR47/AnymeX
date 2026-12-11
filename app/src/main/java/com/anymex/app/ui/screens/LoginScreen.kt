package com.anymex.app.ui.screens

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
                onClick = { app.scope.launch { app.authStore.startGuest() } },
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
