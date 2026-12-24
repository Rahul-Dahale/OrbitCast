package com.orbitcast.app.ui

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.orbitcast.app.ui.client.ConnectScreen
import com.orbitcast.app.ui.client.DownloadsScreen
import com.orbitcast.app.ui.client.LibraryScreen
import com.orbitcast.app.ui.host.HostScreen
import com.orbitcast.app.ui.player.PlayerScreen
import com.orbitcast.app.ui.viewer.DocumentViewerScreen
import com.orbitcast.app.ui.viewer.ImageViewerScreen

private object Route {
    const val ROLE = "role"
    const val ABOUT = "about"
    const val HOST = "host"
    const val CONNECT = "connect"
    const val LIBRARY = "library"
    const val DOWNLOADS = "downloads"
    const val PLAYER = "player"
    const val IMAGE = "image"
    const val DOCUMENT = "document"
}

@Composable
fun AppNav() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = Route.ROLE) {
        composable(Route.ROLE) {
            RolePickerScreen(
                onHost = { nav.navigate(Route.HOST) },
                onClient = { nav.navigate(Route.CONNECT) },
                onAbout = { nav.navigate(Route.ABOUT) },
            )
        }
        composable(Route.ABOUT) { AboutScreen(onBack = { nav.popBackStack() }) }
        composable(Route.HOST) { HostScreen() }
        composable(Route.CONNECT) {
            ConnectScreen(onConnected = {
                // Replace the connect screen so Back from the library returns to the role picker.
                nav.navigate(Route.LIBRARY) { popUpTo(Route.ROLE) }
            })
        }
        composable(Route.LIBRARY) {
            LibraryScreen(
                onDownloads = { nav.navigate(Route.DOWNLOADS) },
                onDisconnect = { nav.popBackStack(Route.ROLE, inclusive = false) },
                onOpenPlayer = { nav.navigate(Route.PLAYER) },
                onOpenImage = { nav.navigate(Route.IMAGE) },
                onOpenDocument = { nav.navigate(Route.DOCUMENT) },
            )
        }
        composable(Route.PLAYER) { PlayerScreen(onBack = { nav.popBackStack() }) }
        composable(Route.IMAGE) { ImageViewerScreen(onBack = { nav.popBackStack() }) }
        composable(Route.DOCUMENT) { DocumentViewerScreen(onBack = { nav.popBackStack() }) }
        composable(Route.DOWNLOADS) { DownloadsScreen(onBack = { nav.popBackStack() }) }
    }
}
