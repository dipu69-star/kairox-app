package io.github.dipu69_star.kairox.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.dipu69_star.kairox.desktop.data.Anime
import io.github.dipu69_star.kairox.desktop.data.Episode
import kotlinx.coroutines.delay
import uk.co.caprica.vlcj.player.base.State
import com.sun.jna.NativeLibrary
import uk.co.caprica.vlcj.player.component.EmbeddedMediaPlayerComponent
import java.io.File
import java.awt.event.HierarchyEvent
import java.awt.event.HierarchyListener

private const val VLC_MISSING_MESSAGE =
    "KaiRox could not start its video engine on this PC. Try reopening " +
        "KaiRox; if it keeps happening, reinstall KaiRox."

private const val PLAYBACK_ERROR_MESSAGE =
    "This video could not be played. The file may be temporarily unavailable — " +
        "try again, or go back and pick another episode."

private fun formatTime(ms: Long): String {
    if (ms <= 0) return "0:00"
    val totalSec = ms / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/**
 * The VLC engine ships inside the KaiRox installer (resources/vlc), so
 * playback works directly from the app with nothing else to install.
 * Falls back to a system-installed VLC when no bundled engine is present
 * (e.g. running from source during development).
 */
private fun createPlayerComponent(): EmbeddedMediaPlayerComponent {
    val candidates = listOfNotNull(
        System.getProperty("compose.application.resources.dir")?.let { File(it, "vlc") },
        File("resources/vlc")
    )
    val bundled = candidates.firstOrNull { File(it, "libvlc.dll").isFile }
    if (bundled != null) {
        NativeLibrary.addSearchPath("libvlc", bundled.absolutePath)
        return EmbeddedMediaPlayerComponent(
            "--plugin-path=${File(bundled, "plugins").absolutePath}",
            "--no-video-title-show"
        )
    }
    return EmbeddedMediaPlayerComponent()
}

/**
 * Video playback via vlcj (the VLC engine — it plays the catalog's MKV/HEVC
 * files that lighter players cannot). All status/error feedback lives in
 * the control bar under the video surface, never as an overlay on top of
 * the AWT canvas, so nothing depends on Swing/Compose layering.
 */
@Composable
fun PlayerScreen(
    anime: Anime,
    episode: Episode,
    onBack: () -> Unit,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit
) {
    val url = episode.bestStreamUrl

    var vlcMissing by remember { mutableStateOf(false) }
    val component = remember {
        try {
            createPlayerComponent()
        } catch (t: Throwable) {
            vlcMissing = true
            null
        }
    }

    if (component == null) {
        ErrorView(message = VLC_MISSING_MESSAGE, onBack = onBack)
        return
    }
    val player = remember(component) { component.mediaPlayer() }

    var playerState by remember { mutableStateOf(State.NOTHING_SPECIAL) }
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf(0L) }
    var volume by remember { mutableStateOf(80) }
    var seeking by remember { mutableStateOf(false) }
    var seekFraction by remember { mutableStateOf(0f) }
    var startKey by remember { mutableStateOf(0) }

    // Start only once the video surface is actually showing — libvlc needs a
    // displayable window handle, otherwise the picture never appears.
    DisposableEffect(component) {
        val listener = HierarchyListener { event ->
            if ((event.changeFlags and HierarchyEvent.SHOWING_CHANGED.toLong()) != 0L &&
                component.isShowing
            ) {
                runCatching {
                    player.media().play(url)
                    player.audio().setVolume(volume)
                }
            }
        }
        component.addHierarchyListener(listener)
        onDispose {
            component.removeHierarchyListener(listener)
            runCatching { player.controls().stop() }
            runCatching { component.release() }
        }
    }

    // Manual (re)starts: first composition when already showing, retries and
    // replays after the end of the video.
    LaunchedEffect(startKey) {
        if (startKey > 0 || component.isShowing) {
            runCatching {
                player.media().play(url)
                player.audio().setVolume(volume)
            }
        }
    }

    // Poll playback status for the seek bar and status line.
    LaunchedEffect(player) {
        while (true) {
            val snapshot = runCatching {
                val status = player.status()
                Triple(status.state(), status.isPlaying, status.time() to status.length())
            }.getOrNull()
            if (snapshot == null) break
            playerState = snapshot.first
            isPlaying = snapshot.second
            if (!seeking) {
                positionMs = snapshot.third.first.coerceAtLeast(0L)
                durationMs = snapshot.third.second.coerceAtLeast(0L)
            }
            delay(400)
        }
    }

    val ended = playerState == State.ENDED
    val failed = playerState == State.ERROR
    val buffering = !failed && !ended &&
        (playerState == State.OPENING || playerState == State.BUFFERING ||
            (durationMs <= 0L && positionMs <= 0L && !isPlaying))

    Column(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            SwingPanel(
                factory = { component },
                background = Color.Black,
                modifier = Modifier.fillMaxSize()
            )
        }

        Surface(color = InkPanel) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = anime.title,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Season ${episode.seasonNumber} • Episode ${episode.episodeNumber}" +
                                episode.title.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    when {
                        failed -> Button(onClick = { startKey++ }) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry")
                        }
                        ended -> Button(onClick = { startKey++ }) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Replay")
                        }
                        buffering -> Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Loading video…",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (failed) {
                    Text(
                        text = PLAYBACK_ERROR_MESSAGE,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = 48.dp, bottom = 4.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = {
                            runCatching {
                                when {
                                    ended || failed -> startKey++
                                    isPlaying -> player.controls().pause()
                                    else -> player.controls().play()
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (isPlaying && !ended) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = SkyBlue,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(formatTime(positionMs), style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = if (seeking) seekFraction
                        else if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                        else 0f,
                        onValueChange = {
                            seeking = true
                            seekFraction = it
                        },
                        onValueChangeFinished = {
                            seeking = false
                            if (durationMs > 0) {
                                runCatching {
                                    player.controls().setTime((seekFraction * durationMs).toLong())
                                }
                            }
                        },
                        enabled = durationMs > 0,
                        modifier = Modifier.weight(1f)
                    )
                    Text(formatTime(durationMs), style = MaterialTheme.typography.labelMedium)
                    Icon(
                        imageVector = Icons.Filled.VolumeUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Slider(
                        value = volume.toFloat(),
                        onValueChange = {
                            volume = it.toInt()
                            runCatching { player.audio().setVolume(volume) }
                        },
                        valueRange = 0f..100f,
                        modifier = Modifier.width(110.dp)
                    )
                    IconButton(onClick = onToggleFullscreen) {
                        Icon(
                            imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                            contentDescription = if (isFullscreen) "Exit fullscreen" else "Fullscreen"
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
            }
        }
    }
}
