package com.orbitcast.app.ui.client

import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** The download folder choices, shared by phone and TV; [option] draws one button. */
@Composable
fun LocationSettings(vm: DownloadsViewModel = hiltViewModel(), option: @Composable (String, () -> Unit) -> Unit) {
    val current by vm.location.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let(vm::setFolder)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    fun mark(selected: Boolean, text: String) = if (selected) "✓  $text" else text

    option(mark(current == null, "Downloads/OrbitCast (default)")) {
        if (Build.VERSION.SDK_INT < 29 &&
            context.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) permission.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
        vm.setLocation(null)
    }
    vm.drives.forEach { dir -> option(mark(current == dir, vm.label(dir))) { vm.setLocation(dir) } }
    val picked = current?.takeIf { it.startsWith("content:") }
    // Many TVs have no folder picker, so a failed launch is ignored and the choices above still work.
    option(if (picked != null) mark(true, vm.label(picked)) else "Choose another folder…") {
        runCatching { picker.launch(null) }
    }
}
