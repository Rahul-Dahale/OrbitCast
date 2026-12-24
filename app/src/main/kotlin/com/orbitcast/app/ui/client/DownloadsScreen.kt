package com.orbitcast.app.ui.client

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbitcast.app.ui.art.EmptyArt
import com.orbitcast.app.ui.theme.OrbitColors
import com.orbitcast.app.ui.util.formatBytes
import com.orbitcast.app.ui.util.formatSpeed
import com.orbitcast.core.client.DownloadItem
import com.orbitcast.core.client.DownloadStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(onBack: () -> Unit, vm: DownloadsViewModel = hiltViewModel()) {
    val items by vm.items.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Downloads") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    titleContentColor = OrbitColors.TextPrimary,
                    navigationIconContentColor = OrbitColors.TextPrimary,
                ),
            )
        },
    ) { padding ->
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyArt(Modifier.size(140.dp))
                    Text("No downloads yet", color = OrbitColors.TextMuted)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.padding(padding),
                contentPadding = PaddingValues(16.dp),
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(OrbitColors.Glass)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(item.name, color = OrbitColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)

        if (item.status == DownloadStatus.RUNNING || item.status == DownloadStatus.PAUSED) {
            LinearProgressIndicator(
                progress = { item.fraction },
                modifier = Modifier.fillMaxWidth(),
                color = OrbitColors.Cyan,
                trackColor = OrbitColors.Obsidian,
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                statusLine(item),
                color = if (item.status == DownloadStatus.FAILED) MaterialTheme.colorScheme.error else OrbitColors.TextMuted,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            when (item.status) {
                DownloadStatus.RUNNING -> {
                    IconButton(onClick = onPause) { Icon(Icons.Rounded.Pause, "Pause", tint = OrbitColors.TextPrimary) }
                    IconButton(onClick = onCancel) { Icon(Icons.Rounded.Close, "Cancel", tint = OrbitColors.TextPrimary) }
                }
                DownloadStatus.PAUSED -> {
                    IconButton(onClick = onResume) { Icon(Icons.Rounded.PlayArrow, "Resume", tint = OrbitColors.Cyan) }
                    IconButton(onClick = onCancel) { Icon(Icons.Rounded.Close, "Cancel", tint = OrbitColors.TextPrimary) }
                }
                DownloadStatus.FAILED -> {
                    TextButton(onClick = onResume) { Text("Retry") }
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Remove", tint = OrbitColors.TextPrimary) }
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
    DownloadStatus.DONE -> "Saved to Downloads/OrbitCast  ·  ${formatBytes(item.total)}"
    DownloadStatus.FAILED -> item.error ?: "Transfer failed"
    DownloadStatus.CANCELED -> "Canceled"
}
