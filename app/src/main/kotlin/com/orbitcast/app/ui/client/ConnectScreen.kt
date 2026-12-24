package com.orbitcast.app.ui.client

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.orbitcast.app.ui.art.RadarScan
import com.orbitcast.app.ui.theme.OrbitColors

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "Find a host", style = MaterialTheme.typography.headlineMedium,
            color = OrbitColors.TextPrimary, modifier = Modifier.fillMaxWidth(),
        )
        RadarScan(Modifier.size(200.dp))
        Text(
            if (servers.isEmpty()) "Searching nearby…" else "Hosts on this network",
            color = OrbitColors.TextMuted,
        )

        servers.forEach { server ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(OrbitColors.Glass)
                    .clickable(enabled = !ui.connecting) { vm.connectTo(server, onConnected) }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Rounded.Wifi, contentDescription = null, tint = OrbitColors.Cyan)
                Column {
                    Text(server.name, color = OrbitColors.TextPrimary, style = MaterialTheme.typography.titleMedium)
                    Text("${server.host}:${server.port}", color = OrbitColors.TextMuted)
                }
            }
        }

        if (servers.isEmpty()) {
            Text(
                "On a hotspot nothing may show up here. Type the Host's address or scan its QR code.",
                color = OrbitColors.TextMuted, style = MaterialTheme.typography.bodySmall,
            )
        }

        OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            label = { Text("Host address") },
            placeholder = { Text("192.168.43.1") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth(),
        )
        ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

        Button(
            onClick = { vm.connectToText(address, onConnected) },
            enabled = !ui.connecting && address.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (ui.connecting) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = OrbitColors.TextPrimary)
            } else {
                Text("Connect")
            }
        }
        OutlinedButton(
            onClick = {
                scanner.launch(
                    ScanOptions()
                        .setPrompt("Scan the Host's QR code")
                        .setBeepEnabled(false)
                        .setOrientationLocked(false),
                )
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("  Scan QR code")
        }
    }
}
