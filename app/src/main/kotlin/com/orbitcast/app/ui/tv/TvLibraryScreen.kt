package com.orbitcast.app.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbitcast.app.ui.art.EmptyArt
import com.orbitcast.app.ui.client.LibraryTab
import com.orbitcast.app.ui.client.LibraryViewModel
import com.orbitcast.app.ui.client.Viewer
import com.orbitcast.app.ui.components.categoryIcon
import com.orbitcast.app.ui.theme.OrbitColors
import com.orbitcast.app.ui.util.formatBytes
import com.orbitcast.core.model.SharedFile

/** TV library: category menu on the left (focus selects), large file cards on the right. */
@Composable
fun TvLibraryScreen(
    onOpenPlayer: () -> Unit,
    onOpenImage: () -> Unit,
    onDisconnect: () -> Unit,
    onDownloads: () -> Unit,
    onSettings: () -> Unit,
    vm: LibraryViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var message by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val downloads by vm.downloads.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val permission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { ok -> saving = ok }
    fun toggleSaving() {
        val needed = android.os.Build.VERSION.SDK_INT < 29 && vm.usesDefaultFolder && context.checkSelfPermission(
            android.Manifest.permission.WRITE_EXTERNAL_STORAGE,
        ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        if (needed) permission.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) else saving = !saving
    }

    Row(
        Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(40.dp),
    ) {
        Column(Modifier.width(250.dp).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                ui.serverName.ifBlank { "Host" }, style = MaterialTheme.typography.headlineSmall,
                color = OrbitColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            LibraryTab.entries.forEach { tab ->
                TvSurface(
                    onClick = { vm.select(tab) },
                    onFocused = { vm.select(tab) },
                    selected = tab == ui.tab,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(tab.label, color = OrbitColors.TextPrimary, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            listOf("Downloads" to onDownloads, "Settings" to onSettings).forEach { (label, open) ->
                TvSurface(onClick = open, modifier = Modifier.fillMaxWidth()) {
                    Text(label, color = OrbitColors.TextPrimary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
                }
            }
            TvSurface(onClick = { toggleSaving() }, selected = saving, modifier = Modifier.fillMaxWidth()) {
                Text(if (saving) "Download mode: on" else "Download to TV", color = OrbitColors.TextPrimary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
            }
            TvSurface(onClick = vm::refresh, modifier = Modifier.fillMaxWidth()) {
                Text("Refresh", color = OrbitColors.TextPrimary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
            }
            TvSurface(onClick = { vm.disconnect(); onDisconnect() }, modifier = Modifier.fillMaxWidth()) {
                Text("Disconnect", color = OrbitColors.TextPrimary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
            }
        }

        Box(Modifier.weight(1f).fillMaxHeight()) {
            val visible = ui.visible
            when {
                ui.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = OrbitColors.Cyan)
                ui.error != null -> Text(ui.error.orEmpty(), color = OrbitColors.TextMuted, modifier = Modifier.align(Alignment.Center))
                visible.isEmpty() -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyArt(Modifier.size(180.dp))
                    Text("Nothing shared here yet", color = OrbitColors.TextMuted, style = MaterialTheme.typography.titleMedium)
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(230.dp),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    items(visible, key = { it.id }) { file ->
                        TvFileCard(file) {
                            if (saving) {
                                vm.download(file)
                                message = null
                            } else when (vm.open(file)) {
                                Viewer.PLAYER -> onOpenPlayer()
                                Viewer.IMAGE -> onOpenImage()
                                Viewer.DOCUMENT, Viewer.NONE -> message = "${file.name} can't be opened on TV yet."
                            }
                        }
                    }
                }
            }
            val status = downloads.lastOrNull()?.let { d ->
                "${d.name}: ${d.status.name.lowercase()} ${(d.fraction * 100).toInt()}%"
            }
            (message ?: status)?.let {
                Text(
                    it, color = OrbitColors.Cyan,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun TvFileCard(file: SharedFile, onClick: () -> Unit) {
    TvSurface(onClick = onClick, modifier = Modifier.fillMaxWidth().height(150.dp)) {
        Column(
            Modifier.fillMaxSize()
                .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(OrbitColors.Indigo.copy(alpha = 0.28f), androidx.compose.ui.graphics.Color.Transparent)))
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Icon(categoryIcon(file.category), contentDescription = null, tint = OrbitColors.Indigo, modifier = Modifier.size(40.dp))
            Column {
                Text(
                    file.name, color = OrbitColors.TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(file.name.substringAfterLast('.', "file").uppercase() + "  |  " + formatBytes(file.size), color = OrbitColors.TextMuted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
