package com.orbitcast.app.ui.viewer

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.orbitcast.app.ui.theme.OrbitColors
import com.orbitcast.app.ui.util.formatBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

private sealed interface DocState {
    data class Loading(val bytes: Long) : DocState
    data class Pdf(val file: File) : DocState
    data class Text(val text: String, val truncated: Boolean) : DocState
    data class Failed(val message: String) : DocState
}

private const val MAX_TEXT_BYTES = 1_000_000

/** Opens one document: PDFs page by page with PdfRenderer, text files as plain text. Cache only. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentViewerScreen(onBack: () -> Unit, vm: ViewerViewModel = hiltViewModel()) {
    val now = vm.now
    if (now == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val file = now.file
    BackHandler(onBack = onBack)

    var attempt by remember { mutableStateOf(0) }
    val state by produceState<DocState>(DocState.Loading(0), file.id, attempt) {
        value = DocState.Loading(0)
        value = try {
            val isPdf = file.mime == "application/pdf" || file.name.endsWith(".pdf", ignoreCase = true)
            val isText = file.mime.startsWith("text/")
            if (!isPdf && !isText) {
                DocState.Failed("This file type can't be previewed. Download it to open it in another app.")
            } else {
                val local = vm.fetchToCache(file) { done -> value = DocState.Loading(done) }
                if (isPdf) {
                    DocState.Pdf(local)
                } else {
                    withContext(Dispatchers.IO) {
                        val bytes = local.inputStream().use { input ->
                            val buffer = ByteArray(MAX_TEXT_BYTES)
                            var filled = 0
                            while (filled < buffer.size) {
                                val n = input.read(buffer, filled, buffer.size - filled)
                                if (n < 0) break
                                filled += n
                            }
                            buffer.copyOf(filled)
                        }
                        DocState.Text(String(bytes, Charsets.UTF_8), truncated = local.length() > MAX_TEXT_BYTES)
                    }
                }
            }
        } catch (e: Exception) {
            DocState.Failed("Couldn't load this file. Check the connection to the Host.")
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = OrbitColors.TextPrimary,
                    navigationIconContentColor = OrbitColors.TextPrimary,
                ),
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (val s = state) {
                is DocState.Loading -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = OrbitColors.Cyan)
                    Text(
                        "${formatBytes(s.bytes)} of ${formatBytes(file.size)}",
                        color = OrbitColors.TextMuted, modifier = Modifier.padding(top = 12.dp),
                    )
                }
                is DocState.Failed -> Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(s.message, color = OrbitColors.TextMuted)
                    TextButton(onClick = { attempt++ }) { Text("Try again") }
                }
                is DocState.Text -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                    Text(s.text, color = OrbitColors.TextPrimary, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium)
                    if (s.truncated) Text("Preview shows the first 1 MB.", color = OrbitColors.TextMuted, modifier = Modifier.padding(top = 12.dp))
                }
                is DocState.Pdf -> PdfPages(s.file)
            }
        }
    }
}

@Composable
private fun PdfPages(file: File) {
    // PdfRenderer allows one open page at a time and isn't thread-safe, so all use goes through a mutex.
    val lock = remember(file) { Mutex() }
    val renderer = remember(file) {
        runCatching {
            PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY))
        }.getOrNull()
    }
    DisposableEffect(renderer) { onDispose { runCatching { renderer?.close() } } }

    if (renderer == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("This PDF can't be displayed (it may be encrypted or damaged).", color = OrbitColors.TextMuted, modifier = Modifier.padding(32.dp))
        }
        return
    }

    val widthPx = with(LocalDensity.current) { (LocalConfiguration.current.screenWidthDp.dp - 24.dp).roundToPx() }.coerceAtLeast(200)
    val listState = rememberLazyListState()
    val pageCount = renderer.pageCount

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items((0 until pageCount).toList(), key = { it }) { index ->
                PdfPage(renderer, lock, index, widthPx)
            }
        }
        Text(
            "${listState.firstVisibleItemIndex + 1} / $pageCount",
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
                .background(Color.Black.copy(alpha = 0.6f), androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun PdfPage(renderer: PdfRenderer, lock: Mutex, index: Int, widthPx: Int) {
    val page by produceState<Pair<Bitmap, Float>?>(null, renderer, index, widthPx) {
        value = withContext(Dispatchers.IO) {
            lock.withLock {
                runCatching {
                    renderer.openPage(index).use { p ->
                        val scale = widthPx.toFloat() / p.width
                        val bitmap = Bitmap.createBitmap(widthPx, (p.height * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(AndroidColor.WHITE) // pages are transparent by default
                        p.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap to (bitmap.width.toFloat() / bitmap.height)
                    }
                }.getOrNull()
            }
        }
    }

    val loaded = page
    if (loaded == null) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.707f).background(Color.White.copy(alpha = 0.08f)), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = OrbitColors.Cyan)
        }
    } else {
        Image(
            bitmap = loaded.first.asImageBitmap(),
            contentDescription = "Page ${index + 1}",
            contentScale = ContentScale.FillWidth,
            modifier = Modifier.fillMaxWidth().aspectRatio(loaded.second),
        )
    }
}
