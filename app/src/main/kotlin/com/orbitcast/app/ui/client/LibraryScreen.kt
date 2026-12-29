package com.orbitcast.app.ui.client

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbitcast.app.ui.art.EmptyArt
import com.orbitcast.app.ui.art.OrbitIcons
import com.orbitcast.app.ui.components.BrandGradient
import com.orbitcast.app.ui.components.CircleButton
import com.orbitcast.app.ui.components.GlassCard
import com.orbitcast.app.ui.components.IconTile
import com.orbitcast.app.ui.components.LocalBottomBarSpace
import com.orbitcast.app.ui.components.ScreenHeader
import com.orbitcast.app.ui.components.categoryColor
import com.orbitcast.app.ui.components.categoryIcon
import com.orbitcast.app.ui.theme.OrbitTheme
import com.orbitcast.app.ui.util.formatBytes
import com.orbitcast.core.client.DownloadStatus
import com.orbitcast.core.model.SharedFile
import kotlinx.coroutines.launch

@Composable
fun LibraryScreen(
    onDownloads: () -> Unit,
    onDisconnect: () -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenImage: () -> Unit,
    onOpenDocument: () -> Unit,
    vm: LibraryViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val downloads by hiltViewModel<DownloadsViewModel>().items.collectAsStateWithLifecycle()
    // Android 13+ hides download notifications until this is allowed.
    val notify = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) {}
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= 33) notify.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= 33) askNotify.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }
    val colors = OrbitTheme.colors
    val barSpace = LocalBottomBarSpace.current

    Box(Modifier.fillMaxSize().statusBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(
                ui.serverName.ifBlank { "Host" },
                Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                subtitle = if (ui.loading) "Loading files…" else "${ui.files.size} shared ${if (ui.files.size == 1) "file" else "files"}",
            ) {
                CircleButton(OrbitIcons.Refresh, "Refresh", vm::refresh)
                CircleButton(OrbitIcons.Disconnect, "Disconnect", {
                    vm.disconnect()
                    onDisconnect()
                })
            }

            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // "All Files" is the default, so it leads the row where it is visible without scrolling.
                LibraryTab.entries.sortedByDescending { it == LibraryTab.ALL }.forEach { tab ->
                    Chip(tab.label, selected = tab == ui.tab) { vm.select(tab) }
                }
            }

            val active = downloads.filter { it.status == DownloadStatus.RUNNING }
            if (active.isNotEmpty()) {
                val total = active.sumOf { it.total }
                val fraction = if (total > 0) active.sumOf { it.done }.toFloat() / total else 0f
                GlassCard(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp), onClick = onDownloads, padding = 14.dp) {
                    Text(
                        "Downloading ${active.size} ${if (active.size == 1) "file" else "files"}, ${(fraction * 100).toInt()}%",
                        color = colors.ink, style = MaterialTheme.typography.bodyMedium,
                    )
                    LinearProgressIndicator(
                        progress = { fraction }, modifier = Modifier.fillMaxWidth(),
                        color = colors.signal, trackColor = colors.border,
                    )
                }
            }

            val visible = ui.visible
            when {
                ui.loading -> CenterBox { CircularProgressIndicator(color = colors.signal) }
                ui.error != null -> CenterBox {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(ui.error.orEmpty(), color = colors.muted)
                        TextButton(onClick = vm::refresh) { Text("Try again") }
                    }
                }
                visible.isEmpty() -> CenterBox {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        EmptyArt(Modifier.height(140.dp).fillMaxWidth())
                        Text("Nothing shared here yet", color = colors.muted)
                    }
                }
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = barSpace),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(visible, key = { it.id }) { file ->
                        FileRow(
                            file = file,
                            onOpen = {
                                when (vm.open(file)) {
                                    Viewer.PLAYER -> onOpenPlayer()
                                    Viewer.IMAGE -> onOpenImage()
                                    Viewer.DOCUMENT -> onOpenDocument()
                                    Viewer.NONE -> scope.launch {
                                        snackbar.showSnackbar("Download this file to open it in another app.")
                                    }
                                }
                            },
                            onDownload = {
                                vm.download(file)
                                scope.launch { snackbar.showSnackbar("Downloading ${file.name}") }
                            },
                        )
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = barSpace))
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = OrbitTheme.colors
    val base = Modifier.clip(CircleShape)
    Box(
        (if (selected) base.background(BrandGradient) else base.background(colors.card).border(1.dp, colors.border, CircleShape))
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .height(38.dp)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) Color.White else colors.ink)
    }
}

@Composable
private fun CenterBox(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(bottom = LocalBottomBarSpace.current), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun FileRow(file: SharedFile, onOpen: () -> Unit, onDownload: () -> Unit) {
    val colors = OrbitTheme.colors
    GlassCard(onClick = onOpen, padding = 10.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconTile(categoryIcon(file.category), categoryColor(file.category))
            Column(Modifier.weight(1f)) {
                Text(
                    file.name, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(formatBytes(file.size), color = colors.muted, style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = onDownload) {
                Icon(OrbitIcons.Download, contentDescription = "Download ${file.name}", tint = colors.signal)
            }
        }
    }
}
