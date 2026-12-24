package com.orbitcast.app.ui.host

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbitcast.app.ui.theme.OrbitColors
import com.orbitcast.core.qr.QrGenerator

/** Host dashboard: pick what to share, start the server, see the address, PIN, QR and clients. */
@Composable
fun HostScreen(vm: HostViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let(vm::addFolder)
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        vm.addFiles(uris)
    }
    // The foreground notification is hidden on Android 13+ without this, but the server still runs.
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.start()
    }

    fun startServer() {
        val needsPermission = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsPermission) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) else vm.start()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("OrbitCast", style = MaterialTheme.typography.headlineLarge, color = OrbitColors.TextPrimary)
        Text("Host mode", style = MaterialTheme.typography.titleMedium, color = OrbitColors.TextMuted)

        Card {
            Text(
                if (ui.running) "Sharing is live" else "Server stopped",
                style = MaterialTheme.typography.titleMedium,
                color = if (ui.running) OrbitColors.Cyan else OrbitColors.TextMuted,
            )
            Text("${ui.fileCount} shared files", color = OrbitColors.TextPrimary)
            Text("${ui.clients.size} connected clients", color = OrbitColors.TextPrimary)
            ui.url?.let { Text(it, style = MaterialTheme.typography.titleLarge, color = OrbitColors.TextPrimary) }
        }

        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Require PIN", style = MaterialTheme.typography.titleMedium, color = OrbitColors.TextPrimary)
                    Text(
                        if (ui.pinEnabled) "Only people with the PIN can browse or stream."
                        else "Anyone on this network can browse and stream.",
                        color = OrbitColors.TextMuted, style = MaterialTheme.typography.bodySmall,
                    )
                }
                Switch(checked = ui.pinEnabled, onCheckedChange = vm::setPinEnabled)
            }
            if (ui.pinEnabled) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        ui.pin.chunked(3).joinToString(" "),
                        style = MaterialTheme.typography.headlineMedium,
                        color = OrbitColors.Cyan,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = vm::newPin) { Text("New PIN") }
                }
            }
        }

        ui.qrPayload?.let { payload ->
            val qr = remember(payload) { QrGenerator.bitmap(payload).asImageBitmap() }
            Card {
                Image(
                    bitmap = qr,
                    contentDescription = "QR code to join this host",
                    modifier = Modifier
                        .size(220.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
                Text(
                    if (ui.pinEnabled) "Scan from the Client app to join (includes the PIN)" else "Scan from the Client app to join",
                    color = OrbitColors.TextMuted,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { folderPicker.launch(null) }) { Text("Add folder") }
            OutlinedButton(onClick = { filePicker.launch(arrayOf("*/*")) }) { Text("Add files") }
        }

        if (ui.running) {
            Button(
                onClick = vm::stop,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = OrbitColors.Surface),
            ) { Text("Stop server") }
        } else {
            Button(onClick = ::startServer, modifier = Modifier.fillMaxWidth()) { Text("Start server") }
        }
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(OrbitColors.Glass)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.Start,
    ) { content() }
}
