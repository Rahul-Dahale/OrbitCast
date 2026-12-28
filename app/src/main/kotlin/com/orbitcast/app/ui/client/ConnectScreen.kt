package com.orbitcast.app.ui.client

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.orbitcast.app.ui.art.RadarScan
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.text.style.TextAlign
import com.orbitcast.app.ui.art.OrbitIcons
import com.orbitcast.app.ui.components.GlassCard
import com.orbitcast.app.ui.components.IconTile
import com.orbitcast.app.ui.components.LocalBottomBarSpace
import com.orbitcast.app.ui.components.PrimaryButton
import com.orbitcast.app.ui.components.ScreenHeader
import com.orbitcast.app.ui.components.SecondaryButton
import com.orbitcast.app.ui.theme.OrbitTheme

@Composable
fun ConnectScreen(onConnected: () -> Unit, vm: ConnectViewModel = hiltViewModel()) {
    val servers by vm.servers.collectAsStateWithLifecycle()
    val ui by vm.ui.collectAsStateWithLifecycle()
    var address by remember { mutableStateOf("") }

    if (ui.pinPromptFor != null) {
        PinDialog(
            error = ui.error,
            connecting = ui.connecting,
            onSubmit = { vm.submitPin(it, onConnected) },
            onDismiss = vm::dismissPin,
        )
    }

    val scanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        result.contents?.let { vm.connectToText(it, onConnected) }
    }

    val colors = OrbitTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ScreenHeader(
            "Find a Host",
            subtitle = if (servers.isEmpty()) "Searching nearby…" else "Hosts on this network",
        )
        RadarScan(Modifier.size(180.dp))

        servers.forEach { server ->
            GlassCard(
                onClick = { if (!ui.connecting) vm.connectTo(server, onConnected) },
                padding = 14.dp,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconTile(OrbitIcons.Wifi, colors.signal)
                    Column {
                        Text(server.name, color = colors.ink, style = MaterialTheme.typography.titleMedium)
                        Text("${server.host}:${server.port}", color = colors.muted, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        if (servers.isEmpty()) {
            Text(
                "On a hotspot nothing may show up here. Type the Host's address or scan its QR code.",
                color = colors.muted, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
            )
        }

        GlassCard {
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Host address") },
                placeholder = { Text("192.168.43.1") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

            PrimaryButton(
                if (ui.connecting) "Connecting…" else "Connect",
                { vm.connectToText(address, onConnected) },
                Modifier.fillMaxWidth(),
                enabled = !ui.connecting && address.isNotBlank(),
            )
            SecondaryButton(
                "Scan QR code",
                {
                    scanner.launch(
                        ScanOptions()
                            .setPrompt("Scan the Host's QR code")
                            .setBeepEnabled(false)
                            .setOrientationLocked(false),
                    )
                },
                Modifier.fillMaxWidth(),
                OrbitIcons.Qr,
            )
        }
        Spacer(Modifier.height(LocalBottomBarSpace.current))
    }
}
