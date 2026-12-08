package io.github.dipu69_star.kairox.data.offline

import android.app.Notification
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadNotificationHelper
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.scheduler.Scheduler
import io.github.dipu69_star.kairox.R

/**
 * Foreground service that runs Media3 episode downloads while the app is in
 * the background. All state lives in the shared [DownloadUtil] singletons, so
 * the UI and this service always observe the same DownloadManager and cache.
 */
@OptIn(UnstableApi::class)
class KairoxDownloadService : DownloadService(
    FOREGROUND_NOTIFICATION_ID,
    DEFAULT_FOREGROUND_NOTIFICATION_UPDATE_INTERVAL,
    CHANNEL_ID,
    R.string.download_channel_name,
    0
) {

    override fun getDownloadManager(): DownloadManager =
        DownloadUtil.getDownloadManager(this)

    override fun getScheduler(): Scheduler? = null

    override fun getForegroundNotification(
        downloads: MutableList<Download>,
        notMetRequirements: Int
    ): Notification {
        return DownloadNotificationHelper(this, CHANNEL_ID)
            .buildProgressNotification(
                this,
                R.drawable.ic_notification,
                null,
                getString(R.string.download_channel_name),
                downloads,
                notMetRequirements
            )
    }

    companion object {
        const val CHANNEL_ID = "kairox_downloads"
        private const val FOREGROUND_NOTIFICATION_ID = 1001
    }
}
