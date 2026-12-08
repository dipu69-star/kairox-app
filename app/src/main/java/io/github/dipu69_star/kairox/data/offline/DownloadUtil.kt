package io.github.dipu69_star.kairox.data.offline

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.DatabaseProvider
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.offline.DownloadManager
import java.io.File
import java.util.concurrent.Executors

/**
 * Single owner of everything Media3-offline in the app: one shared
 * [SimpleCache], one [DownloadManager] and the HTTP upstream factory.
 *
 * The player reads through the same cache (see getCacheDataSourceFactory),
 * so a completed download plays offline with no special-casing, and streamed
 * content reuses already-downloaded segments when the URLs match.
 */
@OptIn(UnstableApi::class)
object DownloadUtil {

    /** App-specific stop reason used to mark a user-paused download. */
    const val STOP_REASON_PAUSED: Int = 1

    private var databaseProvider: DatabaseProvider? = null
    private var cache: SimpleCache? = null
    private var downloadManager: DownloadManager? = null

    @Synchronized
    private fun getDatabaseProvider(context: Context): DatabaseProvider {
        return databaseProvider ?: StandaloneDatabaseProvider(context.applicationContext)
            .also { databaseProvider = it }
    }

    private fun downloadDirectory(context: Context): File {
        val base = context.applicationContext.getExternalFilesDir(null)
            ?: context.applicationContext.filesDir
        return File(base, "downloads").apply { mkdirs() }
    }

    @Synchronized
    fun getCache(context: Context): Cache {
        val appContext = context.applicationContext
        return cache ?: SimpleCache(
            downloadDirectory(appContext),
            NoOpCacheEvictor(),
            getDatabaseProvider(appContext)
        ).also { cache = it }
    }

    fun getHttpDataSourceFactory(): DefaultHttpDataSource.Factory =
        DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true)

    /** Cache-first data source factory used by both downloads and the player. */
    fun getCacheDataSourceFactory(context: Context): CacheDataSource.Factory =
        CacheDataSource.Factory()
            .setCache(getCache(context))
            .setUpstreamDataSourceFactory(getHttpDataSourceFactory())
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

    @Synchronized
    fun getDownloadManager(context: Context): DownloadManager {
        val appContext = context.applicationContext
        return downloadManager ?: DownloadManager(
            appContext,
            getDatabaseProvider(appContext),
            getCache(appContext),
            getHttpDataSourceFactory(),
            Executors.newFixedThreadPool(3)
        ).also { manager ->
            manager.maxParallelDownloads = 3
            downloadManager = manager
        }
    }

    fun isHlsUrl(url: String): Boolean = url.contains(".m3u8", ignoreCase = true)

    /**
     * Builds the request for one episode. The request id is the episode id, so
     * registry entries, download state and watch progress all key off the same
     * value. HLS URLs get the HLS mime type (HlsDownloader); everything else
     * is left typeless so the default factory uses a ProgressiveDownloader.
     */
    fun buildDownloadRequest(episodeId: String, url: String): DownloadRequest {
        val builder = DownloadRequest.Builder(episodeId, Uri.parse(url))
        if (isHlsUrl(url)) {
            builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }
        return builder.build()
    }

    fun startDownload(context: Context, meta: DownloadMeta) {
        if (meta.streamUrl.isBlank()) return
        DownloadRegistry.put(context, meta)
        DownloadService.sendAddDownload(
            context.applicationContext,
            KairoxDownloadService::class.java,
            buildDownloadRequest(meta.episodeId, meta.streamUrl),
            false
        )
    }

    fun pauseDownload(context: Context, episodeId: String) {
        DownloadService.sendSetStopReason(
            context.applicationContext,
            KairoxDownloadService::class.java,
            episodeId,
            STOP_REASON_PAUSED,
            false
        )
    }

    fun resumeDownload(context: Context, episodeId: String) {
        DownloadService.sendSetStopReason(
            context.applicationContext,
            KairoxDownloadService::class.java,
            episodeId,
            Download.STOP_REASON_NONE,
            false
        )
    }

    fun removeDownload(context: Context, episodeId: String) {
        DownloadRegistry.remove(context, episodeId)
        DownloadService.sendRemoveDownload(
            context.applicationContext,
            KairoxDownloadService::class.java,
            episodeId,
            false
        )
    }
}
