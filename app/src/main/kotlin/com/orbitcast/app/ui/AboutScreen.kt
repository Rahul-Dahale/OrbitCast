package com.orbitcast.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.orbitcast.app.ui.client.LocationSettings
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.orbitcast.app.BuildConfig
import com.orbitcast.app.ui.art.OrbitIcons
import com.orbitcast.app.ui.components.BrandGradient
import com.orbitcast.app.ui.components.GlassCard
import com.orbitcast.app.ui.components.IconTile
import com.orbitcast.app.ui.components.LocalBottomBarSpace
import com.orbitcast.app.ui.components.PrimaryButton
import com.orbitcast.app.ui.components.ScreenHeader
import com.orbitcast.app.ui.theme.LocalThemeStore
import com.orbitcast.app.ui.theme.OrbitTheme
import com.orbitcast.app.ui.theme.ThemeMode

private const val SOURCE = "https://github.com/Rahul-Dahale/OrbitCast"

@Composable
fun AboutScreen() {
    val uri = LocalUriHandler.current
    val colors = OrbitTheme.colors
    val theme = LocalThemeStore.current
    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenHeader("Settings", subtitle = "OrbitCast ${BuildConfig.VERSION_NAME}")

        GlassCard {
            Text("Appearance", style = MaterialTheme.typography.titleMedium, color = colors.ink)
            Row(Modifier.fillMaxWidth().clip(CircleShape).background(colors.accent.copy(alpha = 0.10f)).padding(4.dp)) {
                ThemeMode.entries.forEach { mode ->
                    val selected = theme.mode == mode
                    Box(
                        Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(if (selected) BrandGradient else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)))
                            .selectable(selected = selected, role = Role.RadioButton) { theme.select(mode) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(mode.label, style = MaterialTheme.typography.labelLarge, color = if (selected) Color.White else colors.ink)
                    }
                }
            }
        }

        GlassCard {
            Text("Download location", style = MaterialTheme.typography.titleMedium, color = colors.ink)
            LocationSettings { text, onClick -> TextButton(onClick = onClick) { Text(text) } }
        }

        Guide(OrbitIcons.Host, "Host", "1. Add a folder or files\n2. Start sharing\n3. Show the PIN or QR code")
        Guide(OrbitIcons.Client, "Client", "1. Join the same network\n2. Pick the Host or scan its QR code\n3. Tap a file to open or download it")

        PrimaryButton("View source on GitHub", { runCatching { uri.openUri(SOURCE) } }, Modifier.fillMaxWidth())
        Text(
            "Free software under the GNU GPL, version 3 or later.",
            style = MaterialTheme.typography.bodySmall, color = colors.muted,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Spacer(Modifier.height(LocalBottomBarSpace.current))
    }
}

@Composable
private fun Guide(icon: ImageVector, title: String, steps: String) {
    val colors = OrbitTheme.colors
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconTile(icon, colors.accent)
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.ink)
        }
        Text(steps, style = MaterialTheme.typography.bodyMedium, color = colors.muted)
    }
}
