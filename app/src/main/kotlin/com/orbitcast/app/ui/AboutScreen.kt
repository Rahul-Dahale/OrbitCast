package com.orbitcast.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.orbitcast.app.BuildConfig
import com.orbitcast.app.ui.theme.OrbitColors

private const val SOURCE = "https://github.com/Rahul-Dahale/OrbitCast"

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val uri = LocalUriHandler.current
    Column(
        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TextButton(onClick = onBack) { Text("‹ Back") }
        Text("About OrbitCast", style = MaterialTheme.typography.headlineMedium, color = OrbitColors.TextPrimary)
        Text("Version ${BuildConfig.VERSION_NAME}", color = OrbitColors.Cyan)
        InfoCard("What it does", "Streams and shares files over Wi-Fi or a hotspot, without internet.")
        InfoCard("Host", "1. Add a folder or files\n2. Start the server\n3. Share the PIN or QR code")
        InfoCard("Client", "1. Join the same network\n2. Pick the Host or scan its QR\n3. Tap to open, or download")
        Button(onClick = { runCatching { uri.openUri(SOURCE) } }, Modifier.fillMaxWidth()) { Text("View source on GitHub") }
        Text(SOURCE, color = OrbitColors.TextMuted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(OrbitColors.Glass).padding(18.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = OrbitColors.TextPrimary)
        Text(body, color = OrbitColors.TextMuted)
    }
}
