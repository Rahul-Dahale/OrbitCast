package com.orbitcast.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.orbitcast.app.MainActivity
import com.orbitcast.app.R
import com.orbitcast.app.ui.util.formatBytes
import com.orbitcast.app.ui.util.formatSpeed
import kotlinx.coroutines.Job
import com.orbitcast.core.client.DownloadItem
import com.orbitcast.core.client.DownloadStatus
import com.orbitcast.core.client.Downloader
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Keeps downloads alive while the app is in the background. It runs only while something is
 * downloading, shows overall progress, and stops itself when the queue is idle.
 */
@AndroidEntryPoint
class DownloadService : Service() {

    @Inject lateinit var downloader: Downloader

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onBind(intent: Intent?): IBinder? = null

    private var watcher: Job? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        when (intent?.action) {
            PAUSE -> downloader.pauseAll()
            RESUME -> downloader.resumeAll()
            CANCEL -> downloader.cancelAll()
        }
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, notification(downloader.items.value),
            if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
        )
        watcher?.cancel()
        watcher = scope.launch {
            downloader.items.collectLatest { items ->
                if (items.none { it.status == DownloadStatus.RUNNING }) {
                    ServiceCompat.stopForeground(this@DownloadService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    if (items.any { it.status == DownloadStatus.PAUSED }) {
                        notificationManager().notify(NOTIFICATION_ID, notification(items))
                    }
                    val saved = items.count { it.status == DownloadStatus.DONE }
                    if (saved > 0) notificationManager().notify(DONE_ID, completed(saved))
                    stopSelf()
                } else {
                    notificationManager().notify(NOTIFICATION_ID, notification(items))
                }
            }
        }
        return START_NOT_STICKY
    }

    /** Android 15 limits dataSync services (~6 h per day). Pause so the user can resume later. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        downloader.pauseAll()
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun notification(items: List<DownloadItem>): Notification {
        val running = items.any { it.status == DownloadStatus.RUNNING }
        val active = items.filter { it.status == if (running) DownloadStatus.RUNNING else DownloadStatus.PAUSED }
        val speed = active.sumOf { it.speedBps }
        val total = active.sumOf { it.total }
        val done = active.sumOf { it.done }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_orbit)
            .setContentTitle(
                when (active.size) {
                    0 -> "OrbitCast downloads"
                    1 -> (if (running) "Downloading " else "Paused: ") + active[0].name
                    else -> (if (running) "Downloading " else "Paused: ") + "${active.size} files"
                },
            )
            .setContentText(if (total <= 0) "Starting…" else
                "${done * 100 / total}%  ·  ${formatBytes(done)} of ${formatBytes(total)}" +
                    if (speed > 0) "  ·  ${formatSpeed(speed)}" else "")
            .setContentIntent(open)
            .setOngoing(running)
            .addAction(0, if (running) "Pause" else "Resume", action(if (running) PAUSE else RESUME))
            .addAction(0, "Cancel", action(CANCEL))
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setProgress(100, if (total > 0) (done * 100 / total).toInt() else 0, total <= 0)
            .build()
    }

    private fun action(name: String) = PendingIntent.getForegroundService(
        this, name.hashCode(), Intent(this, DownloadService::class.java).setAction(name),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun completed(count: Int): Notification = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_orbit)
        .setContentTitle("Download complete")
        .setContentText("$count file(s) saved to ${downloader.location.label(downloader.location.value.value)}")
        .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
        .setAutoCancel(true)
        .build()

    private fun createChannel() {
        notificationManager().createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "OrbitCast downloads", NotificationManager.IMPORTANCE_LOW),
        )
    }

    private fun notificationManager() = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    companion object {
        private const val CHANNEL_ID = "orbitcast_downloads"
        private const val NOTIFICATION_ID = 2
        private const val DONE_ID = 3
        private const val PAUSE = "com.orbitcast.app.action.PAUSE"
        private const val RESUME = "com.orbitcast.app.action.RESUME"
        private const val CANCEL = "com.orbitcast.app.action.CANCEL"

        fun start(context: Context) {
            runCatching { context.startForegroundService(Intent(context, DownloadService::class.java)) }
        }
    }
}
