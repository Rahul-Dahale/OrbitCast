package com.orbitcast.app

import android.app.UiModeManager
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import com.orbitcast.app.ui.AppNav
import com.orbitcast.app.ui.art.OrbitBackdrop
import com.orbitcast.app.ui.theme.LocalThemeStore
import com.orbitcast.app.ui.theme.OrbitCastTheme
import com.orbitcast.app.ui.theme.ThemeMode
import com.orbitcast.app.ui.theme.ThemeStore
import com.orbitcast.app.ui.tv.TvNav
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val isTv = getSystemService(UiModeManager::class.java).currentModeType == Configuration.UI_MODE_TYPE_TELEVISION

        val themeStore = ThemeStore(this)
        setContent {
            // TV stays dark (it is watched across a room); phones and tablets follow the person's choice.
            val dark = isTv || when (themeStore.mode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            OrbitCastTheme(dark) {
                CompositionLocalProvider(LocalThemeStore provides themeStore) {
                    if (isTv) {
                        Box(Modifier.fillMaxSize()) {
                            OrbitBackdrop(Modifier.fillMaxSize())
                            TvNav()
                        }
                    } else {
                        AppNav()
                    }
                }
                com.orbitcast.app.ui.art.LoadingOverlay()
            }
        }
    }
}
