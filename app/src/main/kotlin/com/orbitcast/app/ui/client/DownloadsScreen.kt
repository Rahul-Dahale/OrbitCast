package com.orbitcast.app.ui.client

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbitcast.app.ui.art.EmptyArt
import com.orbitcast.app.ui.art.OrbitIcons
import com.orbitcast.app.ui.components.GlassCard
import com.orbitcast.app.ui.components.IconTile
import com.orbitcast.app.ui.components.LocalBottomBarSpace
import com.orbitcast.app.ui.components.ScreenHeader
import com.orbitcast.app.ui.theme.OrbitTheme
import com.orbitcast.app.ui.util.formatBytes
import com.orbitcast.app.ui.util.formatSpeed
import com.orbitcast.core.client.DownloadItem
import com.orbitcast.core.client.DownloadStatus

@Composable
fun DownloadsScreen(vm: DownloadsViewModel = hiltViewModel()) {
    val items by vm.items.collectAsStateWithLifecycle()
    val colors = OrbitTheme.colors
    val barSpace = LocalBottomBarSpace.current

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader("Downloads", Modifier.padding(horizontal = 20.dp, vertical = 12.dp), subtitle = "Saved to Downloads/OrbitCast")
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(bottom = barSpace), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyArt(Modifier.size(160.dp))
                    Text("No downloads yet", color = colors.ink, style = MaterialTheme.typography.titleMedium)
                    Text("Tap the download icon next to a file.", color = colors.muted)
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = barSpace),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(items, key = { it.id }) { item ->
                    DownloadRow(
                        item = item,
                        onPause = { vm.pause(item.id) },
                        onResume = { vm.resume(item.id) },
                        onCancel = { vm.cancel(item.id) },
                        onDismiss = { vm.dismiss(item.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadRow(
    item: DownloadItem,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = OrbitTheme.colors
    val failed = item.status == DownloadStatus.FAILED
    GlassCard(padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconTile(OrbitIcons.Download, if (failed) MaterialTheme.colorScheme.error else colors.signal)
            Column(Modifier.weight(1f)) {
                Text(item.name, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    statusLine(item),
                    color = if (failed) MaterialTheme.colorScheme.error else colors.muted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        if (item.status == DownloadStatus.RUNNING || item.status == DownloadStatus.PAUSED) {
            LinearProgressIndicator(
                progress = { item.fraction },
                modifier = Modifier.fillMaxWidth(),
                color = colors.signal,
                trackColor = colors.border,
            )
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            when (item.status) {
                DownloadStatus.RUNNING -> {
                    IconButton(onClick = onPause) { Icon(OrbitIcons.Pause, "Pause", tint = colors.ink) }
                    IconButton(onClick = onCancel) { Icon(OrbitIcons.Close, "Cancel", tint = colors.ink) }
                }
                DownloadStatus.PAUSED -> {
                    IconButton(onClick = onResume) { Icon(OrbitIcons.Play, "Resume", tint = colors.signal) }
                    IconButton(onClick = onCancel) { Icon(OrbitIcons.Close, "Cancel", tint = colors.ink) }
                }
                DownloadStatus.FAILED -> {
                    TextButton(onClick = onResume) { Text("Retry") }
                    IconButton(onClick = onDismiss) { Icon(OrbitIcons.Close, "Remove", tint = colors.ink) }
                }
                DownloadStatus.DONE, DownloadStatus.CANCELED ->
                    TextButton(onClick = onDismiss) { Text("Clear") }
            }
        }
    }
}

private fun statusLine(item: DownloadItem): String = when (item.status) {
    DownloadStatus.RUNNING ->
        "${formatBytes(item.done)} of ${formatBytes(item.total)}  ·  ${formatSpeed(item.speedBps)}"
    DownloadStatus.PAUSED -> "Paused  ·  ${formatBytes(item.done)} of ${formatBytes(item.total)}"
    DownloadStatus.DONE -> "Done  ·  ${formatBytes(item.total)}"
    DownloadStatus.FAILED -> item.error ?: "Transfer failed"
    DownloadStatus.CANCELED -> "Canceled"
}
