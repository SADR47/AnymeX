package com.anymex.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anymex.app.data.ThemeMode
import com.anymex.app.data.auth.MalAuth
import com.anymex.app.ui.AnymeXRoot
import com.anymex.app.ui.theme.AnymeXTheme
import com.anymex.app.ui.theme.isDark
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val app get() = application as AnymeXApp

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleAuthRedirect(intent)
        setContent {
            val mode by app.settings.theme.collectAsStateWithLifecycle(initialValue = ThemeMode.System)
            val dark = mode.isDark(isSystemInDarkTheme())
            DisposableEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            AnymeXTheme(mode) {
                // Surface sets the default text colour for every screen.
                Surface(color = MaterialTheme.colorScheme.background) { AnymeXRoot(app) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleAuthRedirect(intent)
    }

    private fun handleAuthRedirect(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme != MalAuth.REDIRECT_SCHEME) return
        app.scope.launch { app.auth.handleRedirect(uri) }
    }
}
