package com.anymex.app

import android.app.Application
import com.anymex.app.data.SettingsRepository

class AnymeXApp : Application() {
    val settings: SettingsRepository by lazy { SettingsRepository(this) }
}
