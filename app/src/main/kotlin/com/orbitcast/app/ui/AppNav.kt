package com.orbitcast.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.orbitcast.app.ui.art.OrbitBackdrop
import com.orbitcast.app.ui.art.OrbitIcons
import com.orbitcast.app.ui.client.ConnectScreen
import com.orbitcast.app.ui.client.DownloadsScreen
import com.orbitcast.app.ui.client.LibraryScreen
import com.orbitcast.app.ui.components.GlassNavBar
import com.orbitcast.app.ui.components.LocalBottomBarSpace
import com.orbitcast.app.ui.components.NavItem
import com.orbitcast.app.ui.components.captureBackdrop
import com.orbitcast.app.ui.host.HostScreen
import com.orbitcast.app.ui.player.PlayerScreen
import com.orbitcast.app.ui.player.findActivity
import com.orbitcast.app.ui.theme.OrbitTheme
import com.orbitcast.app.ui.viewer.DocumentViewerScreen
import com.orbitcast.app.ui.viewer.ImageViewerScreen
import com.orbitcast.core.client.DownloadStatus
import com.orbitcast.core.server.ServerState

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

/** Screens that show the navigation bar. The players and viewers are full screen. */
private val tabRoutes = setOf(Route.ROLE, Route.HOST, Route.CONNECT, Route.LIBRARY, Route.DOWNLOADS, Route.ABOUT)

@Composable
fun AppNav(vm: NavViewModel = hiltViewModel()) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: Route.ROLE
    val showBar = route in tabRoutes

    val connected by vm.host.collectAsStateWithLifecycle()
    val downloads by vm.downloads.collectAsStateWithLifecycle()
    val server by vm.serverState.collectAsStateWithLifecycle()

    SystemBarIcons(darkIcons = !OrbitTheme.colors.isDark && route != Route.PLAYER && route != Route.IMAGE)

    // Tab switching: keep each tab's state so, for example, the library stays connected.
    fun openTab(target: String) = nav.navigate(target) {
        popUpTo(Route.ROLE) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    val items = listOf(
        NavItem("Home", OrbitIcons.Home, route == Route.ROLE) { openTab(Route.ROLE) },
        NavItem("Host", OrbitIcons.Host, route == Route.HOST, badge = server is ServerState.Running) {
            openTab(Route.HOST)
        },
        NavItem("Client", OrbitIcons.Client, route == Route.CONNECT || route == Route.LIBRARY) {
            openTab(if (connected != null) Route.LIBRARY else Route.CONNECT)
        },
        NavItem(
            "Downloads", OrbitIcons.Download, route == Route.DOWNLOADS,
            badge = downloads.any { it.status == DownloadStatus.RUNNING },
        ) { openTab(Route.DOWNLOADS) },
        NavItem("Settings", OrbitIcons.Info, route == Route.ABOUT) { openTab(Route.ABOUT) },
    )

    val backdrop = rememberGraphicsLayer()
    val barSpace = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 90.dp

    Box(Modifier.fillMaxSize()) {
        // Video surfaces must not be captured into a layer, so only tab screens are recorded.
        Box(Modifier.fillMaxSize().then(if (showBar) Modifier.captureBackdrop(backdrop) else Modifier)) {
            OrbitBackdrop(Modifier.fillMaxSize())
            CompositionLocalProvider(LocalBottomBarSpace provides barSpace) {
                NavHost(navController = nav, startDestination = Route.ROLE) {
                    composable(Route.ROLE) {
                        RolePickerScreen(
                            onHost = { openTab(Route.HOST) },
                            onClient = { openTab(if (connected != null) Route.LIBRARY else Route.CONNECT) },
                        )
                    }
                    composable(Route.ABOUT) { AboutScreen() }
                    composable(Route.HOST) { HostScreen() }
                    composable(Route.CONNECT) {
                        ConnectScreen(onConnected = {
                            nav.clearBackStack(Route.LIBRARY) // drop the previous Host's file list
                            // Replace the connect screen so Back from the library returns home.
                            nav.navigate(Route.LIBRARY) { popUpTo(Route.ROLE) }
                        })
                    }
                    composable(Route.LIBRARY) {
                        LibraryScreen(
                            onDownloads = { openTab(Route.DOWNLOADS) },
                            onDisconnect = {
                                nav.popBackStack(Route.ROLE, inclusive = false)
                                nav.clearBackStack(Route.LIBRARY)
                            },
                            onOpenPlayer = { nav.navigate(Route.PLAYER) },
                            onOpenImage = { nav.navigate(Route.IMAGE) },
                            onOpenDocument = { nav.navigate(Route.DOCUMENT) },
                        )
                    }
                    composable(Route.PLAYER) { PlayerScreen(onBack = { nav.popBackStack() }) }
                    composable(Route.IMAGE) { ImageViewerScreen(onBack = { nav.popBackStack() }) }
                    composable(Route.DOCUMENT) { DocumentViewerScreen(onBack = { nav.popBackStack() }) }
                    composable(Route.DOWNLOADS) { DownloadsScreen() }
                }
            }
        }
        if (showBar) {
            GlassNavBar(
                items, backdrop,
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
            )
        }
    }
}

/** Status and navigation bar icons must contrast with whatever is behind them. */
@Composable
private fun SystemBarIcons(darkIcons: Boolean) {
    val view = LocalView.current
    val window = LocalContext.current.findActivity()?.window ?: return
    SideEffect {
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = darkIcons
            isAppearanceLightNavigationBars = darkIcons
        }
    }
}
