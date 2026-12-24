package com.orbitcast.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.orbitcast.app.MainActivity
import com.orbitcast.app.R
import com.orbitcast.core.discovery.NsdAdvertiser
import com.orbitcast.core.library.SafFileRepository
import com.orbitcast.core.net.NetworkUtils
import com.orbitcast.core.server.ClientTracker
import com.orbitcast.core.server.OrbitServer
import com.orbitcast.core.server.ServerState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Keeps the Ktor server alive in the background. Shows a persistent notification with the
 * server address, live client count and a Stop button, and holds CPU + Wi-Fi locks while running.
 */
@AndroidEntryPoint
class ServerService : Service() {

    @Inject lateinit var server: OrbitServer
    @Inject lateinit var library: SafFileRepository
    @Inject lateinit var tracker: ClientTracker
    @Inject lateinit var advertiser: NsdAdvertiser

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var ticker: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            shutdown()
            return START_NOT_STICKY
        }

        createChannel()
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, buildNotification(),
            if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
        )
        acquireLocks()

        scope.launch {
            try {
                library.rescan()
                server.start()
                (server.state.value as? ServerState.Running)?.let {
                    advertiser.start("OrbitCast ${Build.MODEL}", it.port)
                }
            } catch (e: Exception) {
                shutdown()
                return@launch
            }
            ticker?.cancel()
            ticker = launch {
                while (isActive) {
                    tracker.prune()
                    notificationManager().notify(NOTIFICATION_ID, buildNotification())
                    delay(3_000)
                }
            }
        }
        return START_STICKY
    }

    /** Android 15 caps `dataSync` foreground services at ~6 h per 24 h and then calls this. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        shutdown()
    }

    override fun onDestroy() {
        cleanup()
        scope.cancel()
        super.onDestroy()
    }

    private fun shutdown() {
        cleanup()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun cleanup() {
        ticker?.cancel()
        advertiser.stop()
        server.stop()
        wakeLock?.takeIf { it.isHeld }?.release()
        wifiLock?.takeIf { it.isHeld }?.release()
    }

    private fun acquireLocks() {
        if (wakeLock == null) {
            wakeLock = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "OrbitCast:server")
                .apply { setReferenceCounted(false) }
        }
        if (wakeLock?.isHeld == false) wakeLock?.acquire(MAX_LOCK_MS)

        if (wifiLock == null) {
            val mode = if (Build.VERSION.SDK_INT >= 29) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                @Suppress("DEPRECATION") WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiLock = applicationContext.getSystemService(WifiManager::class.java)
                .createWifiLock(mode, "OrbitCast:wifi")
                .apply { setReferenceCounted(false) }
        }
        if (wifiLock?.isHeld == false) wifiLock?.acquire()
    }

    private fun buildNotification(): Notification {
        val port = (server.state.value as? ServerState.Running)?.port
        val ip = NetworkUtils.localIpv4()
        val address = when {
            ip == null -> "No Wi-Fi / hotspot address"
            port == null -> "Starting… ($ip)"
            else -> NetworkUtils.serverUrl(ip, port)
        }
        val clients = tracker.clients.value.size

        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, ServerService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_orbit)
            .setContentTitle("OrbitCast is sharing")
            .setContentText("$address  ·  $clients ${if (clients == 1) "client" else "clients"}")
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(0, "Stop server", stop)
            .build()
    }

    private fun createChannel() {
        val channel = NotificationChannel(CHANNEL_ID, "OrbitCast server", NotificationManager.IMPORTANCE_LOW)
        notificationManager().createNotificationChannel(channel)
    }

    private fun notificationManager() = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    companion object {
        const val ACTION_STOP = "com.orbitcast.app.action.STOP_SERVER"
        private const val CHANNEL_ID = "orbitcast_server"
        private const val NOTIFICATION_ID = 1
        private const val MAX_LOCK_MS = 8 * 60 * 60 * 1000L

        fun start(context: Context) {
            context.startForegroundService(Intent(context, ServerService::class.java))
        }

        fun stop(context: Context) {
            context.startService(Intent(context, ServerService::class.java).setAction(ACTION_STOP))
        }
    }
}
