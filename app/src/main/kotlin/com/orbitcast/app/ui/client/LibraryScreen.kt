package com.orbitcast.app.ui.client

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbitcast.app.ui.art.EmptyArt
import com.orbitcast.app.ui.theme.OrbitColors
import com.orbitcast.app.ui.util.formatBytes
import com.orbitcast.core.model.Category
import com.orbitcast.core.model.SharedFile
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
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
    val tabs = LibraryTab.entries
    val downloads by hiltViewModel<DownloadsViewModel>().items.collectAsStateWithLifecycle()
    val askNotify = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) {}
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= 33) askNotify.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(ui.serverName.ifBlank { "Host" }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    titleContentColor = OrbitColors.TextPrimary,
                    actionIconContentColor = OrbitColors.TextPrimary,
                ),
                actions = {
                    IconButton(onClick = vm::refresh) { Icon(Icons.Rounded.Refresh, "Refresh") }
                    IconButton(onClick = onDownloads) { Icon(Icons.Rounded.Download, "Downloads") }
                    IconButton(onClick = {
                        vm.disconnect()
                        onDisconnect()
                    }) { Icon(Icons.Rounded.LinkOff, "Disconnect") }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ScrollableTabRow(
                selectedTabIndex = tabs.indexOf(ui.tab),
                containerColor = Color.Transparent,
                contentColor = OrbitColors.Indigo,
                edgePadding = 16.dp,
            ) {
                tabs.forEach { tab ->
                    Tab(
                        selected = tab == ui.tab,
                        onClick = { vm.select(tab) },
                        text = { Text(tab.label) },
                        selectedContentColor = OrbitColors.TextPrimary,
                        unselectedContentColor = OrbitColors.TextMuted,
                    )
                }
            }

            val active = downloads.filter { it.status == com.orbitcast.core.client.DownloadStatus.RUNNING }
            if (active.isNotEmpty()) {
                val total = active.sumOf { it.total }
                val fraction = if (total > 0) active.sumOf { it.done }.toFloat() / total else 0f
                Column(Modifier.fillMaxWidth().clickable(onClick = onDownloads).padding(16.dp)) {
                    Text("Downloading ${active.size} file(s) · ${(fraction * 100).toInt()}%", color = OrbitColors.TextPrimary)
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { fraction }, modifier = Modifier.fillMaxWidth(), color = OrbitColors.Cyan,
                    )
                }
            }

            val visible = ui.visible
            when {
                ui.loading -> CenterBox { CircularProgressIndicator(color = OrbitColors.Cyan) }
                ui.error != null -> CenterBox {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(ui.error.orEmpty(), color = OrbitColors.TextMuted)
                        TextButton(onClick = vm::refresh) { Text("Try again") }
                    }
                }
                visible.isEmpty() -> CenterBox {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        EmptyArt(Modifier.size(140.dp))
                        Text("Nothing shared here yet", color = OrbitColors.TextMuted)
                    }
                }
                else -> LazyColumn(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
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
    }
}

@Composable
private fun CenterBox(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun FileRow(file: SharedFile, onOpen: () -> Unit, onDownload: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(OrbitColors.Glass)
            .clickable(onClick = onOpen)
            .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(iconFor(file.category), contentDescription = null, tint = OrbitColors.Indigo)
        Column(Modifier.weight(1f)) {
            Text(
                file.name, color = OrbitColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(formatBytes(file.size), color = OrbitColors.TextMuted, style = MaterialTheme.typography.bodySmall)
        }
        IconButton(onClick = onDownload) {
            Icon(Icons.Rounded.Download, contentDescription = "Download ${file.name}", tint = OrbitColors.Cyan)
        }
    }
}

private fun iconFor(category: Category): ImageVector = when (category) {
    Category.VIDEO -> Icons.Rounded.PlayCircle
    Category.AUDIO -> Icons.Rounded.MusicNote
    Category.IMAGE -> Icons.Rounded.Image
    Category.DOCUMENT -> Icons.Rounded.Description
    Category.OTHER -> Icons.Rounded.InsertDriveFile
}
