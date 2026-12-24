package com.orbitcast.app

import android.app.UiModeManager
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.orbitcast.app.ui.AppNav
import com.orbitcast.app.ui.art.OrbitBackdrop
import com.orbitcast.app.ui.theme.OrbitCastTheme
import com.orbitcast.app.ui.tv.TvNav
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val isTv = getSystemService(UiModeManager::class.java).currentModeType == Configuration.UI_MODE_TYPE_TELEVISION

        setContent {
            OrbitCastTheme {
                Box(Modifier.fillMaxSize()) {
                    // One shared backdrop behind every screen (phone and TV); screens draw on top of it.
                    OrbitBackdrop(Modifier.fillMaxSize())
                    if (isTv) TvNav() else AppNav()
                }
            }
        }
    }
}
