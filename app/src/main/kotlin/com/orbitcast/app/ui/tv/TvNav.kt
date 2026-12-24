package com.orbitcast.app.ui.tv

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.orbitcast.app.ui.viewer.ImageViewerScreen

private object TvRoute {
    const val CONNECT = "tv_connect"
    const val LIBRARY = "tv_library"
    const val PLAYER = "tv_player"
    const val IMAGE = "tv_image"
}

/** The TV app is a Client: find a host, browse, play. (Hosting is done from a phone or tablet.) */
@Composable
fun TvNav() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = TvRoute.CONNECT) {
        composable(TvRoute.CONNECT) {
            TvConnectScreen(onConnected = {
                nav.navigate(TvRoute.LIBRARY) { popUpTo(TvRoute.CONNECT) { inclusive = true } }
            })
        }
        composable(TvRoute.LIBRARY) {
            TvLibraryScreen(
                onOpenPlayer = { nav.navigate(TvRoute.PLAYER) },
                onOpenImage = { nav.navigate(TvRoute.IMAGE) },
                onDisconnect = {
                    nav.navigate(TvRoute.CONNECT) { popUpTo(TvRoute.LIBRARY) { inclusive = true } }
                },
            )
        }
        composable(TvRoute.PLAYER) { TvPlayerScreen(onBack = { nav.popBackStack() }) }
        composable(TvRoute.IMAGE) { ImageViewerScreen(onBack = { nav.popBackStack() }) }
    }
}
