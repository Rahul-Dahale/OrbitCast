package com.orbitcast.app.ui.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import com.orbitcast.app.ui.art.RadarScan
import com.orbitcast.app.ui.client.ConnectViewModel
import com.orbitcast.app.ui.client.PinDialog
import com.orbitcast.app.ui.theme.OrbitColors

/** TV: radar on the left; found hosts and a manual address field on the right. All D-pad reachable. */
@Composable
fun TvConnectScreen(onConnected: () -> Unit, vm: ConnectViewModel = hiltViewModel()) {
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

    Row(
        Modifier.fillMaxSize().padding(horizontal = 64.dp, vertical = 40.dp),
        horizontalArrangement = Arrangement.spacedBy(64.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(320.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Text("OrbitCast", style = MaterialTheme.typography.displaySmall, color = OrbitColors.TextPrimary)
            RadarScan(Modifier.size(260.dp))
            Text(
                if (servers.isEmpty()) "Searching nearby…" else "Choose a host",
                color = OrbitColors.TextMuted, style = MaterialTheme.typography.titleMedium,
            )
        }

        Column(
            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            servers.forEach { server ->
                TvSurface(onClick = { if (!ui.connecting) vm.connectTo(server, onConnected) }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(24.dp)) {
                        Text(server.name, style = MaterialTheme.typography.titleLarge, color = OrbitColors.TextPrimary)
                        Text("${server.host}:${server.port}", color = OrbitColors.TextMuted)
                    }
                }
            }
            if (servers.isEmpty()) {
                Text(
                    "No host found yet. Make sure the Host app is sharing on the same Wi-Fi or hotspot, or type its address below.",
                    color = OrbitColors.TextMuted, style = MaterialTheme.typography.bodyLarge,
                )
            }

            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Host address, e.g. 192.168.43.1") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            TvSurface(
                onClick = { vm.connectToText(address, onConnected) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    if (ui.connecting) "Connecting…" else "Connect",
                    style = MaterialTheme.typography.titleMedium, color = OrbitColors.TextPrimary,
                    modifier = Modifier.padding(20.dp),
                )
            }
        }
    }
}
