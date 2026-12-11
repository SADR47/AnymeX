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
        preferMaxRefreshRate()
        com.anymex.app.ui.StatusBar.attach(window, window.decorView)
        com.anymex.app.ui.StatusBar.hide()
        if (savedInstanceState == null) handleAuthRedirect(intent)
        setContent {
            val mode by app.settings.theme.collectAsStateWithLifecycle(initialValue = ThemeMode.Dark)
            val dark = mode.isDark(isSystemInDarkTheme())
            val hapticsOn by app.settings.haptics.collectAsStateWithLifecycle(initialValue = true)
            androidx.compose.runtime.SideEffect { com.anymex.app.ui.Haptics.enabled = hapticsOn }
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

    // Full screen: hide the status bar again whenever the app comes back to the front.
    // Remember where the finger last landed, so a title page can grow out of the card that was tapped.
    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        if (ev.actionMasked == android.view.MotionEvent.ACTION_DOWN) {
            val d = resources.displayMetrics
            com.anymex.app.ui.TapOrigin.set(ev.rawX / d.widthPixels, ev.rawY / d.heightPixels)
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) com.anymex.app.ui.StatusBar.hide()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleAuthRedirect(intent)
    }

    private fun handleAuthRedirect(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme != MalAuth.REDIRECT_SCHEME) return
        app.scope.launch { if (app.auth.handleRedirect(uri)) app.library.sync() }
    }

    /** Ask for the screen's fastest mode (e.g. 120Hz); some phones hold unlisted apps at 60Hz otherwise. */
    private fun preferMaxRefreshRate() {
        val d = (if (android.os.Build.VERSION.SDK_INT >= 30) display else @Suppress("DEPRECATION") windowManager.defaultDisplay) ?: return
        val cur = d.mode
        val best = d.supportedModes
            .filter { it.physicalWidth == cur.physicalWidth && it.physicalHeight == cur.physicalHeight }
            .maxByOrNull { it.refreshRate } ?: return
        window.attributes = window.attributes.also { it.preferredDisplayModeId = best.modeId }
    }
}
