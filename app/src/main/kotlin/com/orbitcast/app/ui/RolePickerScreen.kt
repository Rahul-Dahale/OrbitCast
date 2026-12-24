package com.orbitcast.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.orbitcast.app.ui.art.ClientArt
import com.orbitcast.app.ui.art.HostArt
import com.orbitcast.app.ui.theme.OrbitColors

@Composable
fun RolePickerScreen(onHost: () -> Unit, onClient: () -> Unit, onAbout: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("OrbitCast", style = MaterialTheme.typography.headlineLarge, color = OrbitColors.TextPrimary)
        Text(
            "Stream and share files over Wi-Fi or a hotspot. No internet needed.",
            style = MaterialTheme.typography.bodyLarge,
            color = OrbitColors.TextMuted,
        )

        androidx.compose.material3.TextButton(onClick = onAbout) { Text("ⓘ About and how to use") }

        RoleCard(
            title = "Host",
            subtitle = "Share videos, music, photos and documents from this device.",
            onClick = onHost,
        ) { HostArt(Modifier.fillMaxWidth().height(130.dp)) }

        RoleCard(
            title = "Client",
            subtitle = "Find a nearby Host and stream or download its files.",
            onClick = onClient,
        ) { ClientArt(Modifier.fillMaxWidth().height(130.dp)) }
    }
}

@Composable
private fun RoleCard(title: String, subtitle: String, onClick: () -> Unit, art: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(OrbitColors.Indigo.copy(alpha = 0.32f), OrbitColors.Glass)))
            .clickable(onClick = onClick)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        art()
        Text(title, style = MaterialTheme.typography.titleLarge, color = OrbitColors.TextPrimary)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = OrbitColors.TextMuted)
    }
}
