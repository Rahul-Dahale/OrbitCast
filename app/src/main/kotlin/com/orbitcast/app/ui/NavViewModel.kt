package com.orbitcast.app.ui

import androidx.lifecycle.ViewModel
import com.orbitcast.app.client.ClientSession
import com.orbitcast.core.client.Downloader
import com.orbitcast.core.server.OrbitServer
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** What the navigation bar needs to know: where the Client tab leads and which badges to show. */
@HiltViewModel
class NavViewModel @Inject constructor(
    session: ClientSession,
    downloader: Downloader,
    server: OrbitServer,
) : ViewModel() {
    val host = session.info
    val downloads = downloader.items
    val serverState = server.state
}
