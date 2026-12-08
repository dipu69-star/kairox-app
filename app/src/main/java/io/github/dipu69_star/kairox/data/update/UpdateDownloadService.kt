package io.github.dipu69_star.kairox.data.update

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
import androidx.core.content.ContextCompat
import io.github.dipu69_star.kairox.MainActivity
import io.github.dipu69_star.kairox.R
import io.github.dipu69_star.kairox.data.model.AppUpdateInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Properties

/** Lifecycle phases of the in-app update download. */
enum class UpdatePhase {
    IDLE, PROBING, DOWNLOADING, PAUSED, COMPLETED, FAILED
}

/** Immutable snapshot of the update download, shared by service, manager and UI. */
data class UpdateDownloadStatus(
    val phase: UpdatePhase = UpdatePhase.IDLE,
    val versionName: String = "",
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val errorMessage: String? = null,
    val resumable: Boolean = false
)

/**
 * Owns the update download job (application-scoped, so it survives UI
 * navigation) and its persisted bookkeeping:
 *
 *  - the APK lands in filesDir/updates/KaiRox-update.apk,
 *  - the [SegmentedDownloader] sidecar state sits next to it,
 *  - a small info file remembers which update is in flight (so a
 *    notification Resume action still works after the process was killed),
 *  - a completion marker remembers a downloaded-but-not-yet-installed
 *    update across launches.
 *
 * [UpdateDownloadService] is only the foreground shell: it renders this
 * manager's [status] as a notification and forwards its actions back here.
 */
object UpdateDownloadManager {

    private const val APK_NAME = "KaiRox-update.apk"
    private const val STATE_NAME = "KaiRox-update.state"
    private const val INFO_NAME = "KaiRox-update-info.properties"
    private const val MARKER_NAME = "KaiRox-update-complete.properties"

    private val _status = MutableStateFlow(UpdateDownloadStatus())
    val status: StateFlow<UpdateDownloadStatus> = _status.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var job: Job? = null

    @Volatile
    private var downloader: SegmentedDownloader? = null

    @Volatile
    private var activeInfo: AppUpdateInfo? = null

    // -------------------------------------------------------------- locations

    private fun updateDir(context: Context): File =
        File(context.filesDir, "updates").apply { mkdirs() }

    fun apkFile(context: Context): File = File(updateDir(context), APK_NAME)

    private fun stateFile(context: Context): File = File(updateDir(context), STATE_NAME)

    private fun infoFile(context: Context): File = File(updateDir(context), INFO_NAME)

    private fun markerFile(context: Context): File = File(updateDir(context), MARKER_NAME)

    fun isRunning(): Boolean = job?.isActive == true

    // -------------------------------------------------------------- inspection

    /** (downloaded, total) of an interrupted download for [info], or null. */
    fun partialProgress(context: Context, info: AppUpdateInfo): Pair<Long, Long>? =
        SegmentedDownloader.peekProgress(stateFile(context), apkFile(context), info.updateApkUrl)

    /** The in-flight / last attempted update, reconstructed from disk if needed. */
    fun activeOrPersistedInfo(context: Context): AppUpdateInfo? =
        activeInfo ?: loadPersistedInfo(context)?.also { activeInfo = it }

    /** Version code of a fully downloaded update awaiting install, or null. */
    fun completedVersionCode(context: Context): Long? {
        val file = markerFile(context)
        if (!file.isFile || !apkFile(context).isFile) return null
        val props = loadProperties(file) ?: return null
        return props.getProperty("versionCode")?.toLongOrNull()
    }

    // ---------------------------------------------------------------- control

    fun start(context: Context, info: AppUpdateInfo) {
        if (job?.isActive == true) return
        val appContext = context.applicationContext
        activeInfo = info
        persistInfo(appContext, info)
        _status.value = UpdateDownloadStatus(
            phase = UpdatePhase.PROBING,
            versionName = info.latestVersionName
        )
        UpdateDownloadService.start(appContext)
        job = scope.launch {
            val dl = SegmentedDownloader(
                url = info.updateApkUrl,
                targetFile = apkFile(appContext),
                stateFile = stateFile(appContext),
                expectedSizeBytes = info.expectedSizeBytes,
                expectedSha256 = info.expectedSha256
            )
            downloader = dl
            val outcome = dl.download { downloaded, total, speed ->
                _status.value = UpdateDownloadStatus(
                    phase = UpdatePhase.DOWNLOADING,
                    versionName = info.latestVersionName,
                    downloadedBytes = downloaded,
                    totalBytes = total,
                    speedBytesPerSec = speed
                )
            }
            downloader = null
            _status.value = when (outcome) {
                is SegmentedDownloadOutcome.Completed -> {
                    writeMarker(appContext, info)
                    UpdateDownloadStatus(
                        phase = UpdatePhase.COMPLETED,
                        versionName = info.latestVersionName,
                        downloadedBytes = apkFile(appContext).length(),
                        totalBytes = apkFile(appContext).length()
                    )
                }

                is SegmentedDownloadOutcome.Paused -> UpdateDownloadStatus(
                    phase = UpdatePhase.PAUSED,
                    versionName = info.latestVersionName,
                    downloadedBytes = outcome.downloadedBytes,
                    totalBytes = outcome.totalBytes,
                    resumable = true
                )

                SegmentedDownloadOutcome.Cancelled -> UpdateDownloadStatus()

                is SegmentedDownloadOutcome.Failed -> UpdateDownloadStatus(
                    phase = UpdatePhase.FAILED,
                    versionName = info.latestVersionName,
                    downloadedBytes = partialProgress(appContext, info)?.first ?: 0L,
                    totalBytes = partialProgress(appContext, info)?.second ?: 0L,
                    errorMessage = outcome.message,
                    resumable = outcome.resumable
                )
            }
        }
    }

    fun pause() {
        downloader?.requestPause()
    }

    fun resume(context: Context) {
        val info = activeOrPersistedInfo(context) ?: return
        if (job?.isActive != true) start(context, info)
    }

    /**
     * Cancels the transfer; the engine deletes the partial file + state.
     * When nothing is running (e.g. a notification action arriving in a
     * fresh process after a kill), the cleanup happens here directly.
     */
    fun cancel(context: Context) {
        val dl = downloader
        if (dl != null) {
            dl.requestCancel()
        } else if (job?.isActive != true) {
            runCatching { apkFile(context).delete() }
            runCatching { stateFile(context).delete() }
            runCatching { infoFile(context).delete() }
            activeInfo = null
            _status.value = UpdateDownloadStatus()
        }
    }

    /** Back to IDLE without touching files (failure acknowledged, etc.). */
    fun resetToIdle() {
        if (job?.isActive != true) {
            _status.value = UpdateDownloadStatus()
        }
    }

    /** Deletes a downloaded update and its completion marker. */
    fun clearCompleted(context: Context) {
        runCatching { apkFile(context).delete() }
        runCatching { markerFile(context).delete() }
        runCatching { infoFile(context).delete() }
        activeInfo = null
        if (job?.isActive != true) {
            _status.value = UpdateDownloadStatus()
        }
    }

    // ------------------------------------------------------------- persistence

    private fun loadProperties(file: File): Properties? {
        if (!file.isFile) return null
        return try {
            Properties().apply { FileInputStream(file).use { load(it) } }
        } catch (_: Exception) {
            null
        }
    }

    private fun persistInfo(context: Context, info: AppUpdateInfo) {
        try {
            val props = Properties()
            props.setProperty("latestVersionCode", info.latestVersionCode.toString())
            props.setProperty("latestVersionName", info.latestVersionName)
            props.setProperty("updateApkUrl", info.updateApkUrl)
            props.setProperty("updateNotes", info.updateNotes)
            props.setProperty("forceUpdate", info.forceUpdate.toString())
            info.expectedSizeBytes?.let { props.setProperty("expectedSizeBytes", it.toString()) }
            info.expectedSha256?.let { props.setProperty("expectedSha256", it) }
            FileOutputStream(infoFile(context)).use { props.store(it, "KaiRox update in flight") }
        } catch (_: Exception) {
            // Best-effort: only used for notification-driven resume.
        }
    }

    private fun loadPersistedInfo(context: Context): AppUpdateInfo? {
        val props = loadProperties(infoFile(context)) ?: return null
        val code = props.getProperty("latestVersionCode")?.toLongOrNull() ?: return null
        val name = props.getProperty("latestVersionName") ?: return null
        val url = props.getProperty("updateApkUrl") ?: return null
        return AppUpdateInfo(
            latestVersionCode = code,
            latestVersionName = name,
            updateApkUrl = url,
            updateNotes = props.getProperty("updateNotes") ?: "",
            forceUpdate = props.getProperty("forceUpdate")?.toBoolean() ?: false,
            expectedSizeBytes = props.getProperty("expectedSizeBytes")?.toLongOrNull(),
            expectedSha256 = props.getProperty("expectedSha256")
        )
    }

    private fun writeMarker(context: Context, info: AppUpdateInfo) {
        try {
            val props = Properties()
            props.setProperty("versionCode", info.latestVersionCode.toString())
            props.setProperty("versionName", info.latestVersionName)
            FileOutputStream(markerFile(context)).use { props.store(it, "KaiRox update downloaded") }
        } catch (_: Exception) {
            // The UI still learns about completion from the status flow.
        }
    }
}

/**
 * Foreground shell for [UpdateDownloadManager]: keeps the process at
 * foreground priority while a transfer runs and renders the shared status
 * as a notification with working Pause / Resume / Cancel actions. Terminal
 * and paused states are posted as regular notifications (so they survive
 * the service stopping) and the service stops itself.
 */
class UpdateDownloadService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collectJob: Job? = null

    /** True once this service instance has rendered a live download phase. */
    private var sawActivePhase = false

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        collectJob = serviceScope.launch {
            UpdateDownloadManager.status.collect { status ->
                when (status.phase) {
                    UpdatePhase.PROBING, UpdatePhase.DOWNLOADING -> {
                        sawActivePhase = true
                        // Foreground notification, refreshed in place.
                        notify(NOTIFICATION_ID, buildNotification(status))
                    }

                    UpdatePhase.PAUSED, UpdatePhase.COMPLETED, UpdatePhase.FAILED -> {
                        // Detach so the notification survives the service stop.
                        notify(NOTIFICATION_ID, buildNotification(status))
                        stopForeground(STOP_FOREGROUND_DETACH)
                        stopSelf()
                    }

                    UpdatePhase.IDLE -> {
                        // Ignore the initial replayed IDLE (no download was
                        // ever rendered by this instance); a later IDLE means
                        // a cancel finished — clear the notification and stop.
                        if (sawActivePhase) {
                            getSystemService(NotificationManager::class.java)
                                ?.cancel(NOTIFICATION_ID)
                            stopSelf()
                        }
                    }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // startForeground must be called promptly after startForegroundService.
        goForeground(UpdateDownloadManager.status.value)
        when (intent?.action) {
            ACTION_PAUSE -> UpdateDownloadManager.pause()
            ACTION_RESUME -> UpdateDownloadManager.resume(this)
            ACTION_CANCEL -> UpdateDownloadManager.cancel(this)
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        collectJob?.cancel()
        super.onDestroy()
    }

    // ------------------------------------------------------------ notifications

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.download_channel_name),
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun notify(id: Int, notification: android.app.Notification) {
        getSystemService(NotificationManager::class.java)?.notify(id, notification)
    }

    private fun goForeground(status: UpdateDownloadStatus) {
        val notification = buildNotification(status)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun appIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun actionIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, UpdateDownloadService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildNotification(status: UpdateDownloadStatus): android.app.Notification {
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(appIntent())
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)

        when (status.phase) {
            UpdatePhase.PROBING -> {
                builder.setContentTitle("KaiRox ${status.versionName}")
                    .setContentText("Preparing update download…")
                    .setProgress(0, 0, true)
                    .setOngoing(true)
            }

            UpdatePhase.DOWNLOADING -> {
                val percent = percentOf(status)
                builder.setContentTitle("Downloading KaiRox ${status.versionName}")
                    .setContentText(
                        "$percent% • ${formatBytes(status.downloadedBytes)} of " +
                            "${formatBytes(status.totalBytes)} • ${formatBytes(status.speedBytesPerSec)}/s"
                    )
                    .setProgress(100, percent, status.totalBytes <= 0L)
                    .setOngoing(true)
                    .addAction(0, "Pause", actionIntent(ACTION_PAUSE, 1))
                    .addAction(0, "Cancel", actionIntent(ACTION_CANCEL, 2))
            }

            UpdatePhase.PAUSED -> {
                builder.setContentTitle("KaiRox ${status.versionName} — download paused")
                    .setContentText(
                        "${formatBytes(status.downloadedBytes)} of ${formatBytes(status.totalBytes)} downloaded"
                    )
                    .setProgress(100, percentOf(status), status.totalBytes <= 0L)
                    .setOngoing(false)
                    .addAction(0, "Resume", actionIntent(ACTION_RESUME, 3))
                    .addAction(0, "Cancel", actionIntent(ACTION_CANCEL, 2))
            }

            UpdatePhase.COMPLETED -> {
                builder.setContentTitle("KaiRox ${status.versionName} is ready to install")
                    .setContentText("Tap to install the update")
                    .setProgress(0, 0, false)
                    .setOngoing(false)
                    .setAutoCancel(true)
            }

            UpdatePhase.FAILED -> {
                builder.setContentTitle("KaiRox update download failed")
                    .setContentText(status.errorMessage ?: "Tap to try again")
                    .setProgress(0, 0, false)
                    .setOngoing(false)
                    .setAutoCancel(true)
            }

            UpdatePhase.IDLE -> {
                builder.setContentTitle("KaiRox update")
                    .setContentText("")
                    .setOngoing(false)
            }
        }
        return builder.build()
    }

    private fun percentOf(status: UpdateDownloadStatus): Int {
        if (status.totalBytes <= 0L) return 0
        return ((status.downloadedBytes * 100L) / status.totalBytes).toInt().coerceIn(0, 100)
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "?"
        val units = arrayOf("B", "KB", "MB", "GB")
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 1024.0 && unit < units.lastIndex) {
            value /= 1024.0
            unit++
        }
        return if (unit == 0) {
            "${bytes} B"
        } else {
            String.format("%.1f %s", value, units[unit])
        }
    }

    companion object {
        private const val NOTIFICATION_ID = 1002
        const val CHANNEL_ID = "kairox_app_update"

        private const val ACTION_PAUSE = "io.github.dipu69_star.kairox.update.action.PAUSE"
        private const val ACTION_RESUME = "io.github.dipu69_star.kairox.update.action.RESUME"
        private const val ACTION_CANCEL = "io.github.dipu69_star.kairox.update.action.CANCEL"

        fun start(context: Context) {
            val intent = Intent(context, UpdateDownloadService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
