package io.github.dipu69_star.kairox.data.update

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Properties
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/** Terminal outcome of one [SegmentedDownloader.download] run. */
sealed interface SegmentedDownloadOutcome {
    /** File complete and verified; [file] is ready to hand to the installer. */
    data class Completed(val file: File) : SegmentedDownloadOutcome

    /** Stopped by a pause request; the sidecar state allows a later resume. */
    data class Paused(val downloadedBytes: Long, val totalBytes: Long) : SegmentedDownloadOutcome

    /** Cancelled by the user; partial file and state were deleted. */
    data object Cancelled : SegmentedDownloadOutcome

    /**
     * Failed. [resumable] is true when the partial file + state were kept so a
     * later run can pick up where this one stopped.
     */
    data class Failed(val message: String, val resumable: Boolean) : SegmentedDownloadOutcome
}

/**
 * Fast, resumable APK downloader built on [HttpURLConnection] (no extra
 * dependencies).
 *
 * Strategy:
 * 1. Probe the URL (HEAD, falling back to a 1-byte Range GET). When the
 *    server honours Range requests, the file is split into up to
 *    [MAX_SEGMENTS] byte-range segments downloaded concurrently — this is
 *    what keeps the transfer fast on slow or unstable Wi-Fi / mobile data,
 *    because one stalled connection no longer stalls the whole download.
 * 2. Per-segment progress is persisted to a sidecar properties file
 *    ([stateFile]) roughly once a second and on every pause, so an
 *    interrupted download (connection drop, process kill, user pause)
 *    resumes from the saved offsets instead of restarting. The saved state
 *    is validated against a fresh probe (URL, total size, ETag) before it
 *    is trusted.
 * 3. When the server does not honour Range, the engine falls back cleanly
 *    to a single-stream download (a resume is still attempted with a Range
 *    request and degrades to a restart when the server answers 200).
 * 4. Before reporting success the downloaded length must equal the probed
 *    total (and the expected size / SHA-256 when the caller supplied them).
 *
 * Pause/cancel are flag-based: [requestPause] / [requestCancel] flip a flag
 * and disconnect the in-flight connections so blocked reads unwind at once;
 * the running [download] call then returns the matching outcome.
 */
class SegmentedDownloader(
    private val url: String,
    private val targetFile: File,
    private val stateFile: File,
    private val expectedSizeBytes: Long? = null,
    private val expectedSha256: String? = null,
    private val maxSegments: Int = MAX_SEGMENTS
) {

    private val pauseRequested = AtomicBoolean(false)
    private val cancelRequested = AtomicBoolean(false)
    private val activeConnections = ConcurrentLinkedQueue<HttpURLConnection>()

    /** Ask the running download to stop at the next chunk boundary, keeping state. */
    fun requestPause() {
        pauseRequested.set(true)
        disconnectActive()
    }

    /** Ask the running download to stop and delete the partial file + state. */
    fun requestCancel() {
        cancelRequested.set(true)
        disconnectActive()
    }

    private fun disconnectActive() {
        while (true) {
            val conn = activeConnections.poll() ?: break
            runCatching { conn.disconnect() }
        }
    }

    // ------------------------------------------------------------------ probe

    private data class Probe(
        val totalBytes: Long,
        val rangeSupported: Boolean,
        val etag: String?,
        val lastModified: String?
    )

    private fun openConnection(rangeHeader: String? = null, headOnly: Boolean = false): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = CONNECT_TIMEOUT_MS
        conn.readTimeout = READ_TIMEOUT_MS
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("User-Agent", "KaiRox-Updater")
        if (headOnly) conn.requestMethod = "HEAD"
        if (rangeHeader != null) conn.setRequestProperty("Range", rangeHeader)
        return conn
    }

    private fun probe(): Probe {
        // HEAD first: cheap, and GitHub release assets answer it reliably.
        try {
            val conn = openConnection(headOnly = true)
            try {
                val code = conn.responseCode
                if (code in 200..299) {
                    val total = conn.contentLengthLong
                    if (total > 0L) {
                        return Probe(
                            totalBytes = total,
                            rangeSupported = conn.getHeaderField("Accept-Ranges")
                                ?.contains("bytes", ignoreCase = true) == true,
                            etag = conn.getHeaderField("ETag"),
                            lastModified = conn.getHeaderField("Last-Modified")
                        )
                    }
                }
            } finally {
                conn.disconnect()
            }
        } catch (_: IOException) {
            // Fall through to the Range probe.
        }
        // Range probe: one byte tells us both the total and Range support.
        val conn = openConnection(rangeHeader = "bytes=0-0")
        try {
            return when (conn.responseCode) {
                HttpURLConnection.HTTP_PARTIAL -> {
                    val range = conn.getHeaderField("Content-Range").orEmpty()
                    val total = range.substringAfter('/', "").toLongOrNull() ?: -1L
                    Probe(
                        totalBytes = total,
                        rangeSupported = true,
                        etag = conn.getHeaderField("ETag"),
                        lastModified = conn.getHeaderField("Last-Modified")
                    )
                }

                HttpURLConnection.HTTP_OK -> Probe(
                    totalBytes = conn.contentLengthLong,
                    rangeSupported = false,
                    etag = conn.getHeaderField("ETag"),
                    lastModified = conn.getHeaderField("Last-Modified")
                )

                else -> throw IOException("Update server answered HTTP ${conn.responseCode}")
            }
        } finally {
            conn.disconnect()
        }
    }

    // ------------------------------------------------------------- saved state

    private class SavedState(
        val totalBytes: Long,
        val segmented: Boolean,
        /** (start, endInclusive, downloaded) per segment, segmented mode only. */
        val segments: List<Triple<Long, Long, Long>>,
        val singleDownloaded: Long
    )

    private fun loadState(): Properties? {
        if (!stateFile.isFile) return null
        return try {
            Properties().apply {
                FileInputStream(stateFile).use { load(it) }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun stateMatches(props: Properties, probe: Probe): Boolean {
        if (props.getProperty("url") != url) return false
        val savedTotal = props.getProperty("total")?.toLongOrNull() ?: return false
        if (probe.totalBytes > 0L && savedTotal != probe.totalBytes) return false
        val savedEtag = props.getProperty("etag")
        if (!savedEtag.isNullOrBlank() && !probe.etag.isNullOrBlank() && savedEtag != probe.etag) {
            return false
        }
        return targetFile.isFile
    }

    private fun savedStateFrom(props: Properties): SavedState {
        val total = props.getProperty("total")?.toLongOrNull() ?: -1L
        val mode = props.getProperty("mode")
        return if (mode == "segmented") {
            val count = props.getProperty("segments.count")?.toIntOrNull() ?: 0
            val segments = (0 until count).mapNotNull { i ->
                val start = props.getProperty("seg.$i.start")?.toLongOrNull()
                val end = props.getProperty("seg.$i.end")?.toLongOrNull()
                val done = props.getProperty("seg.$i.done")?.toLongOrNull()
                if (start != null && end != null && done != null) Triple(start, end, done) else null
            }
            SavedState(total, true, segments, 0L)
        } else {
            SavedState(
                totalBytes = total,
                segmented = false,
                segments = emptyList(),
                singleDownloaded = props.getProperty("single.done")?.toLongOrNull() ?: 0L
            )
        }
    }

    private fun persistState(
        probe: Probe,
        segmented: Boolean,
        segments: List<Segment>?,
        singleDownloaded: Long
    ) {
        try {
            val props = Properties()
            props.setProperty("url", url)
            props.setProperty("total", probe.totalBytes.toString())
            probe.etag?.let { props.setProperty("etag", it) }
            probe.lastModified?.let { props.setProperty("lastModified", it) }
            if (segmented && segments != null) {
                props.setProperty("mode", "segmented")
                props.setProperty("segments.count", segments.size.toString())
                segments.forEachIndexed { i, seg ->
                    props.setProperty("seg.$i.start", seg.start.toString())
                    props.setProperty("seg.$i.end", seg.endInclusive.toString())
                    props.setProperty("seg.$i.done", seg.downloaded.get().toString())
                }
            } else {
                props.setProperty("mode", "single")
                props.setProperty("single.done", singleDownloaded.toString())
            }
            stateFile.parentFile?.mkdirs()
            FileOutputStream(stateFile).use { props.store(it, "KaiRox update download") }
        } catch (_: Exception) {
            // State persistence is best-effort; losing it only costs a restart.
        }
    }

    private fun clearFiles() {
        runCatching { targetFile.delete() }
        runCatching { stateFile.delete() }
    }

    // ---------------------------------------------------------------- segments

    private class Segment(val start: Long, val endInclusive: Long, initialDownloaded: Long) {
        val downloaded = AtomicLong(initialDownloaded)
        val length: Long get() = endInclusive - start + 1L
        val isComplete: Boolean get() = downloaded.get() >= length
    }

    private class RangeNotHonoredException : IOException("Server stopped honouring Range requests")

    private fun buildSegments(total: Long, saved: SavedState?): List<Segment> {
        val count = (total / SEGMENT_TARGET_SIZE).toInt()
            .coerceIn(MIN_SEGMENTS, maxSegments.coerceIn(MIN_SEGMENTS, MAX_SEGMENTS))
        val boundaries = (0 until count).map { i ->
            val start = total * i / count
            val end = total * (i + 1) / count - 1L
            start to end
        }
        val savedByBoundary = saved
            ?.takeIf { it.segmented && it.segments.size == count }
            ?.segments
            ?.associate { (start, end, done) -> (start to end) to done }
        return boundaries.map { (start, end) ->
            val length = end - start + 1L
            val done = (savedByBoundary?.get(start to end) ?: 0L).coerceIn(0L, length)
            Segment(start, end, done)
        }
    }

    private suspend fun runSegment(seg: Segment) {
        var attempts = 0
        while (!seg.isComplete) {
            if (pauseRequested.get() || cancelRequested.get()) return
            var conn: HttpURLConnection? = null
            try {
                val from = seg.start + seg.downloaded.get()
                conn = openConnection(rangeHeader = "bytes=$from-${seg.endInclusive}")
                activeConnections.add(conn)
                when (val code = conn.responseCode) {
                    HttpURLConnection.HTTP_PARTIAL -> {
                        val before = seg.downloaded.get()
                        streamInto(conn, seg)
                        if (seg.downloaded.get() > before) attempts = 0
                    }

                    HttpURLConnection.HTTP_OK -> throw RangeNotHonoredException()

                    416 -> {
                        // Beyond EOF: only acceptable when the segment is done.
                        if (!seg.isComplete) {
                            seg.downloaded.set(0L)
                            attempts++
                            if (attempts > MAX_SEGMENT_ATTEMPTS) {
                                throw IOException("Update server rejected the resume range (HTTP 416)")
                            }
                        }
                    }

                    else -> throw IOException("Update server answered HTTP $code")
                }
            } catch (e: RangeNotHonoredException) {
                throw e
            } catch (e: IOException) {
                if (pauseRequested.get() || cancelRequested.get()) return
                attempts++
                if (attempts > MAX_SEGMENT_ATTEMPTS) throw e
                delay(RETRY_BASE_DELAY_MS * attempts)
            } finally {
                conn?.let {
                    activeConnections.remove(it)
                    runCatching { it.disconnect() }
                }
            }
        }
    }

    /** Streams the connection body into the target file at the segment offset. */
    private fun streamInto(conn: HttpURLConnection, seg: Segment) {
        val input = BufferedInputStream(conn.inputStream, BUFFER_SIZE)
        RandomAccessFile(targetFile, "rw").use { raf ->
            raf.seek(seg.start + seg.downloaded.get())
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                if (pauseRequested.get() || cancelRequested.get()) break
                val read = input.read(buffer)
                if (read == -1) break
                raf.write(buffer, 0, read)
                seg.downloaded.addAndGet(read.toLong())
            }
        }
    }

    // ------------------------------------------------------------------- speed

    private class SpeedTracker(initialBytes: Long) {
        private var lastBytes = initialBytes
        private var lastTimeMs = System.currentTimeMillis()
        private var speed = 0L

        fun sample(currentBytes: Long): Long {
            val now = System.currentTimeMillis()
            val elapsed = now - lastTimeMs
            if (elapsed >= 200L) {
                val instant = (currentBytes - lastBytes).coerceAtLeast(0L) * 1000L / elapsed
                speed = if (speed == 0L) instant else (speed * 7L + instant * 3L) / 10L
                lastBytes = currentBytes
                lastTimeMs = now
            }
            return speed
        }
    }

    // -------------------------------------------------------------------- main

    /**
     * Runs the download to a terminal outcome, reporting progress roughly
     * every 300 ms. Suspending; safe to call again after a pause/failure —
     * saved state is picked up automatically.
     */
    suspend fun download(
        onProgress: (downloadedBytes: Long, totalBytes: Long, speedBytesPerSec: Long) -> Unit
    ): SegmentedDownloadOutcome {
        val savedProps = loadState()
        val probe = try {
            probe()
        } catch (e: IOException) {
            return SegmentedDownloadOutcome.Failed(
                message = "Could not reach the update server. Check your connection and try again.",
                resumable = savedProps != null && targetFile.isFile
            )
        }

        val resumable = savedProps != null && stateMatches(savedProps, probe)
        val saved = if (resumable) savedStateFrom(savedProps) else null
        if (!resumable) clearFiles()

        return try {
            if (probe.rangeSupported && probe.totalBytes >= MIN_SEGMENTED_TOTAL) {
                runSegmented(probe, saved, onProgress)
            } else {
                runSingleStream(probe, saved, onProgress)
            }
        } catch (e: CancellationException) {
            if (cancelRequested.get()) {
                clearFiles()
                SegmentedDownloadOutcome.Cancelled
            } else {
                throw e
            }
        } catch (e: RangeNotHonoredException) {
            // The probe said Range works but the transfer disagrees: restart
            // cleanly as a single-stream download.
            clearFiles()
            try {
                runSingleStream(probe, null, onProgress)
            } catch (e2: CancellationException) {
                if (cancelRequested.get()) {
                    clearFiles()
                    SegmentedDownloadOutcome.Cancelled
                } else {
                    throw e2
                }
            }
        }
    }

    private suspend fun runSegmented(
        probe: Probe,
        saved: SavedState?,
        onProgress: (Long, Long, Long) -> Unit
    ): SegmentedDownloadOutcome {
        val total = probe.totalBytes
        val segments = buildSegments(total, saved)

        // Preallocate so segment writers can seek freely.
        targetFile.parentFile?.mkdirs()
        RandomAccessFile(targetFile, "rw").use { raf ->
            if (raf.length() != total) raf.setLength(total)
        }
        persistState(probe, segmented = true, segments = segments, singleDownloaded = 0L)

        val downloadedNow = { segments.sumOf { it.downloaded.get() } }
        val tracker = SpeedTracker(downloadedNow())

        try {
            coroutineScope {
                val ticker = launch {
                    var ticks = 0
                    while (isActive) {
                        delay(PROGRESS_INTERVAL_MS)
                        onProgress(downloadedNow(), total, tracker.sample(downloadedNow()))
                        // Persist resume state about once a second.
                        if (++ticks % 3 == 0) {
                            persistState(probe, segmented = true, segments = segments, singleDownloaded = 0L)
                        }
                    }
                }
                try {
                    segments.map { seg -> async { runSegment(seg) } }.forEach { it.await() }
                } finally {
                    ticker.cancel()
                }
            }
        } catch (e: RangeNotHonoredException) {
            throw e
        } catch (e: IOException) {
            persistState(probe, segmented = true, segments = segments, singleDownloaded = 0L)
            return SegmentedDownloadOutcome.Failed(
                message = "Download interrupted. Your progress is saved — tap Resume to continue.",
                resumable = true
            )
        }

        if (cancelRequested.get()) {
            clearFiles()
            return SegmentedDownloadOutcome.Cancelled
        }
        if (pauseRequested.get()) {
            persistState(probe, segmented = true, segments = segments, singleDownloaded = 0L)
            return SegmentedDownloadOutcome.Paused(downloadedNow(), total)
        }

        onProgress(total, total, 0L)
        return verifyCompletion(total)
    }

    private suspend fun runSingleStream(
        probe: Probe,
        saved: SavedState?,
        onProgress: (Long, Long, Long) -> Unit
    ): SegmentedDownloadOutcome {
        var total = if (probe.totalBytes > 0L) probe.totalBytes else (expectedSizeBytes ?: -1L)
        val downloaded = AtomicLong(0L)

        var startAt = 0L
        if (saved != null && !saved.segmented && saved.singleDownloaded > 0L && targetFile.isFile &&
            targetFile.length() == saved.singleDownloaded
        ) {
            startAt = saved.singleDownloaded
        }

        val tracker = SpeedTracker(startAt)
        try {
            coroutineScope {
                val ticker = launch {
                    var ticks = 0
                    while (isActive) {
                        delay(PROGRESS_INTERVAL_MS)
                        onProgress(downloaded.get(), total, tracker.sample(downloaded.get()))
                        if (++ticks % 3 == 0) {
                            persistState(probe, segmented = false, segments = null, singleDownloaded = downloaded.get())
                        }
                    }
                }

                var attempts = 0
                var finished = false
                try {
                    while (!finished) {
                    if (pauseRequested.get() || cancelRequested.get()) break
                    var conn: HttpURLConnection? = null
                    try {
                        conn = openConnection(
                            rangeHeader = if (startAt > 0L) "bytes=$startAt-" else null
                        )
                        activeConnections.add(conn)
                        when (conn.responseCode) {
                            HttpURLConnection.HTTP_PARTIAL -> {
                                val rangeTotal = conn.getHeaderField("Content-Range")
                                    ?.substringAfter('/', "")
                                    ?.toLongOrNull()
                                if (rangeTotal != null && rangeTotal > 0L) total = rangeTotal
                                downloaded.set(startAt)
                                streamSingle(conn, downloaded, startAt)
                                finished = true
                            }

                            HttpURLConnection.HTTP_OK -> {
                                // Server ignored our Range (or none was sent):
                                // (re)start from byte 0.
                                if (conn.contentLengthLong > 0L) total = conn.contentLengthLong
                                startAt = 0L
                                downloaded.set(0L)
                                streamSingle(conn, downloaded, 0L)
                                finished = true
                            }

                            else -> throw IOException("Update server answered HTTP ${conn.responseCode}")
                        }
                        attempts = 0
                    } catch (e: IOException) {
                        if (pauseRequested.get() || cancelRequested.get()) break
                        attempts++
                        if (attempts > MAX_SEGMENT_ATTEMPTS) throw e
                        // Resume the retry from whatever actually landed.
                        startAt = downloaded.get()
                        delay(RETRY_BASE_DELAY_MS * attempts)
                    } finally {
                        conn?.let {
                            activeConnections.remove(it)
                            runCatching { it.disconnect() }
                        }
                    }
                    }
                } finally {
                    ticker.cancel()
                }
            }
        } catch (e: IOException) {
            persistState(probe, segmented = false, segments = null, singleDownloaded = downloaded.get())
            return SegmentedDownloadOutcome.Failed(
                message = "Download interrupted. Your progress is saved — tap Resume to continue.",
                resumable = downloaded.get() > 0L
            )
        }

        if (cancelRequested.get()) {
            clearFiles()
            return SegmentedDownloadOutcome.Cancelled
        }
        if (pauseRequested.get()) {
            persistState(probe, segmented = false, segments = null, singleDownloaded = downloaded.get())
            return SegmentedDownloadOutcome.Paused(downloaded.get(), total)
        }

        if (total <= 0L) total = downloaded.get()
        onProgress(downloaded.get(), total, 0L)
        return verifyCompletion(total)
    }

    private fun streamSingle(conn: HttpURLConnection, downloaded: AtomicLong, offset: Long) {
        val input = BufferedInputStream(conn.inputStream, BUFFER_SIZE)
        RandomAccessFile(targetFile, "rw").use { raf ->
            raf.seek(offset)
            if (offset == 0L) raf.setLength(0L)
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                if (pauseRequested.get() || cancelRequested.get()) break
                val read = input.read(buffer)
                if (read == -1) break
                raf.write(buffer, 0, read)
                downloaded.addAndGet(read.toLong())
            }
        }
    }

    // -------------------------------------------------------------- verification

    private fun verifyCompletion(probedTotal: Long): SegmentedDownloadOutcome {
        val length = if (targetFile.isFile) targetFile.length() else -1L
        if (probedTotal > 0L && length != probedTotal) {
            return SegmentedDownloadOutcome.Failed(
                message = "The downloaded file is incomplete ($length of $probedTotal bytes). Tap Retry to continue.",
                resumable = true
            )
        }
        if (expectedSizeBytes != null && length != expectedSizeBytes) {
            clearFiles()
            return SegmentedDownloadOutcome.Failed(
                message = "The downloaded file does not match the expected size. Please try again.",
                resumable = false
            )
        }
        if (!expectedSha256.isNullOrBlank()) {
            val actual = sha256Hex(targetFile)
            if (actual == null || !actual.equals(expectedSha256.trim(), ignoreCase = true)) {
                clearFiles()
                return SegmentedDownloadOutcome.Failed(
                    message = "The downloaded file failed its integrity check. Please try again.",
                    resumable = false
                )
            }
        }
        runCatching { stateFile.delete() }
        return SegmentedDownloadOutcome.Completed(targetFile)
    }

    private fun sha256Hex(file: File): String? {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { input ->
                val buffer = ByteArray(BUFFER_SIZE)
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 30_000
        private const val BUFFER_SIZE = 64 * 1024
        private const val PROGRESS_INTERVAL_MS = 350L
        private const val RETRY_BASE_DELAY_MS = 800L
        private const val MAX_SEGMENT_ATTEMPTS = 6

        private const val MIN_SEGMENTS = 4
        private const val MAX_SEGMENTS = 8

        /** Aim for ~4 MB per segment: a 32 MB APK lands on the 8-segment cap. */
        private const val SEGMENT_TARGET_SIZE = 4L * 1024L * 1024L

        /** Below this size segmentation buys nothing; go single-stream. */
        private const val MIN_SEGMENTED_TOTAL = 1L * 1024L * 1024L

        /**
         * Reads the sidecar state (if any) for [url] and returns
         * (downloadedBytes, totalBytes) of the interrupted download, or null
         * when there is nothing resumable.
         */
        fun peekProgress(stateFile: File, targetFile: File, url: String): Pair<Long, Long>? {
            if (!stateFile.isFile || !targetFile.isFile) return null
            val props = try {
                Properties().apply { FileInputStream(stateFile).use { load(it) } }
            } catch (_: Exception) {
                return null
            }
            if (props.getProperty("url") != url) return null
            val total = props.getProperty("total")?.toLongOrNull() ?: return null
            if (total <= 0L) return null
            val downloaded = if (props.getProperty("mode") == "segmented") {
                val count = props.getProperty("segments.count")?.toIntOrNull() ?: 0
                (0 until count).sumOf { i ->
                    props.getProperty("seg.$i.done")?.toLongOrNull() ?: 0L
                }
            } else {
                props.getProperty("single.done")?.toLongOrNull() ?: 0L
            }
            if (downloaded <= 0L || downloaded >= total) return null
            return downloaded to total
        }
    }
}
