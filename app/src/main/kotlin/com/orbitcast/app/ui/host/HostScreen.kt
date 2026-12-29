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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import com.orbitcast.app.ui.art.HostArt
import com.orbitcast.app.ui.art.OrbitIcons
import com.orbitcast.app.ui.components.BrandGradient
import com.orbitcast.app.ui.components.GlassCard
import com.orbitcast.app.ui.components.LocalBottomBarSpace
import com.orbitcast.app.ui.components.ScreenHeader
import com.orbitcast.app.ui.components.SecondaryButton
import com.orbitcast.app.ui.theme.OrbitTheme
import com.orbitcast.core.qr.QrGenerator

/** Host dashboard: pick what to share, start the server, see the address, PIN, QR and clients. */
@Composable
fun HostScreen(vm: HostViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val files by vm.files.collectAsStateWithLifecycle()
    var shown by remember { mutableStateOf(20) }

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

    val colors = OrbitTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenHeader("Host", subtitle = "Share from this device")

        // Status and the main action sit together on the brand card.
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(BrandGradient).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (ui.running) "Sharing is live" else "Sharing is off",
                        style = MaterialTheme.typography.headlineSmall, color = Color.White,
                    )
                    Text(
                        ui.url ?: if (ui.running) "Waiting for a network" else "Start sharing to get an address",
                        style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f),
                    )
                }
                HostArt(Modifier.size(84.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Stat(ui.fileCount, if (ui.fileCount == 1) "file shared" else "files shared", Modifier.weight(1f))
                Stat(ui.clients.size, if (ui.clients.size == 1) "device connected" else "devices connected", Modifier.weight(1f))
            }
            Box(
                Modifier.fillMaxWidth().clip(CircleShape).background(Color.White)
                    .clickable(role = Role.Button) { if (ui.running) vm.stop() else startServer() }
                    .height(52.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (ui.running) "Stop sharing" else "Start sharing",
                    style = MaterialTheme.typography.labelLarge, color = Color(0xFF3F2FB8),
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Add folder", { folderPicker.launch(null) }, Modifier.weight(1f), OrbitIcons.FolderPlus)
            SecondaryButton("Add files", { filePicker.launch(arrayOf("*/*")) }, Modifier.weight(1f), OrbitIcons.FilePlus)
        }

        if (files.isNotEmpty()) GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Shared files (${files.size})", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = colors.ink)
                TextButton(onClick = vm::removeAll) { Text("Remove all") }
            }
            files.take(shown).forEach { file ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(file.name, Modifier.weight(1f), color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    IconButton(onClick = { vm.remove(file.id) }) { Icon(OrbitIcons.Close, "Stop sharing ${file.name}", tint = colors.muted) }
                }
            }
            if (files.size > shown) TextButton(onClick = { shown += 50 }) { Text("Show more") }
        }

        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Require PIN", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                    Text(
                        if (ui.pinEnabled) "Only people with the PIN can browse or stream."
                        else "Anyone on this network can browse and stream.",
                        color = colors.muted, style = MaterialTheme.typography.bodySmall,
                    )
                }
                Switch(checked = ui.pinEnabled, onCheckedChange = vm::setPinEnabled)
            }
            if (ui.pinEnabled) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ui.pin.forEach { digit ->
                        Box(
                            Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp))
                                .background(colors.accent.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(digit.toString(), style = MaterialTheme.typography.headlineSmall, color = colors.accent)
                        }
                    }
                }
                TextButton(onClick = vm::newPin) { Text("New PIN") }
            }
        }

        ui.qrPayload?.let { payload ->
            val qr = remember(payload) { QrGenerator.bitmap(payload).asImageBitmap() }
            GlassCard {
                Image(
                    bitmap = qr,
                    contentDescription = "QR code to join this host",
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White)
                        .padding(8.dp)
                        .size(208.dp),
                )
                Text(
                    if (ui.pinEnabled) "Scan from the Client app to join (includes the PIN)" else "Scan from the Client app to join",
                    color = colors.muted, style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Spacer(Modifier.height(LocalBottomBarSpace.current))
    }
}

@Composable
private fun Stat(value: Int, label: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.14f)).padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(value.toString(), style = MaterialTheme.typography.headlineSmall, color = Color.White)
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f), maxLines = 1)
    }
}
