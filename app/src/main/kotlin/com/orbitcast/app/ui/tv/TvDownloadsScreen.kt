package com.orbitcast.app.ui.tv

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbitcast.app.ui.client.DownloadsViewModel
import com.orbitcast.app.ui.client.LocationSettings
import com.orbitcast.app.ui.components.DownloadProgress
import com.orbitcast.app.ui.theme.OrbitColors
import com.orbitcast.app.ui.util.formatBytes
import com.orbitcast.app.ui.util.formatSpeed
import com.orbitcast.core.client.DownloadStatus

@Composable
private fun TvPage(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 96.dp, vertical = 40.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(title, color = OrbitColors.TextPrimary, style = MaterialTheme.typography.headlineMedium)
        content()
    }
}

@Composable
private fun TvButton(text: String, onClick: () -> Unit) = TvSurface(onClick = onClick) {
    Text(text, color = OrbitColors.TextPrimary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp))
}

@Composable
fun TvDownloadsScreen(onBack: () -> Unit, vm: DownloadsViewModel = hiltViewModel()) {
    val items by vm.items.collectAsStateWithLifecycle()
    TvPage("Downloads") {
        TvButton("Back", onBack)
        if (items.isEmpty()) Text("No downloads yet", color = OrbitColors.TextMuted)
        items.forEach { item ->
            Text(item.name, color = OrbitColors.TextPrimary, style = MaterialTheme.typography.titleMedium)
            Text(
                item.error ?: "${formatBytes(item.done)} of ${formatBytes(item.total)}  ·  ${formatSpeed(item.speedBps)}",
                color = OrbitColors.TextMuted,
            )
            DownloadProgress(item, OrbitColors.TextPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                when (item.status) {
                    DownloadStatus.RUNNING -> TvButton("Pause") { vm.pause(item.id) }
                    DownloadStatus.PAUSED -> TvButton("Resume") { vm.resume(item.id) }
                    DownloadStatus.FAILED -> TvButton("Retry") { vm.resume(item.id) }
                    else -> TvButton("Clear") { vm.dismiss(item.id) }
                }
                if (item.status == DownloadStatus.RUNNING || item.status == DownloadStatus.PAUSED) {
                    TvButton("Cancel") { vm.cancel(item.id) }
                }
            }
        }
    }
}

@Composable
fun TvSettingsScreen(onBack: () -> Unit) {
    TvPage("Download location") {
        TvButton("Back", onBack)
        LocationSettings { text, onClick -> TvButton(text, onClick) }
    }
}
