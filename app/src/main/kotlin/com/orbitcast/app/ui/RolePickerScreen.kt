package com.orbitcast.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.orbitcast.app.R
import com.orbitcast.app.ui.art.ClientArt
import com.orbitcast.app.ui.art.HostArt
import com.orbitcast.app.ui.art.OrbitHero
import com.orbitcast.app.ui.art.OrbitIcons
import com.orbitcast.app.ui.components.BrandGradient
import com.orbitcast.app.ui.components.CircleButton
import com.orbitcast.app.ui.components.LocalBottomBarSpace
import com.orbitcast.app.ui.theme.LocalThemeStore
import com.orbitcast.app.ui.theme.OrbitTheme
import com.orbitcast.app.ui.theme.ThemeMode

@Composable
fun RolePickerScreen(onHost: () -> Unit, onClient: () -> Unit) {
    val colors = OrbitTheme.colors
    val theme = LocalThemeStore.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.ic_orbit_logo), contentDescription = null, modifier = Modifier.size(44.dp))
            Text(
                "OrbitCast", style = MaterialTheme.typography.titleLarge, color = colors.ink,
                modifier = Modifier.padding(start = 6.dp).weight(1f),
            )
            CircleButton(
                icon = if (colors.isDark) OrbitIcons.Sun else OrbitIcons.Moon,
                description = if (colors.isDark) "Switch to light mode" else "Switch to dark mode",
                onClick = { theme.select(if (colors.isDark) ThemeMode.LIGHT else ThemeMode.DARK) },
            )
        }

        OrbitHero(Modifier.fillMaxWidth().height(230.dp))

        Text("Share with devices nearby", style = MaterialTheme.typography.headlineMedium, color = colors.ink)
        Text(
            "Stream and send files over Wi-Fi or a hotspot. No internet needed.",
            style = MaterialTheme.typography.bodyLarge, color = colors.muted,
            modifier = Modifier.padding(top = 6.dp),
        )
        Spacer(Modifier.height(18.dp))

        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RoleCard("Host", "Share files from this device", onHost, Modifier.weight(1f), primary = true) {
                HostArt(Modifier.size(84.dp))
            }
            RoleCard("Client", "Open files from a Host", onClient, Modifier.weight(1f), primary = false) {
                ClientArt(Modifier.size(84.dp))
            }
        }
        Spacer(Modifier.height(LocalBottomBarSpace.current))
    }
}

@Composable
private fun RoleCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier,
    primary: Boolean,
    art: @Composable () -> Unit,
) {
    val colors = OrbitTheme.colors
    val shape = RoundedCornerShape(28.dp)
    val fill = if (primary) BrandGradient else Brush.linearGradient(listOf(colors.card, colors.card))
    Column(
        modifier
            .fillMaxHeight()
            .clip(shape)
            .background(fill)
            .border(1.dp, if (primary) Color.White.copy(alpha = 0.18f) else colors.border, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        art()
        Text(title, style = MaterialTheme.typography.titleLarge, color = if (primary) Color.White else colors.ink)
        Text(
            subtitle, style = MaterialTheme.typography.bodySmall,
            color = if (primary) Color.White.copy(alpha = 0.85f) else colors.muted,
        )
    }
}
