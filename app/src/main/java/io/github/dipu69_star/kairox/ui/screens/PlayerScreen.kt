package io.github.dipu69_star.kairox.ui.screens

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.util.Rational
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import io.github.dipu69_star.kairox.data.model.COMMENT_BODY_MAX_CHARS
import io.github.dipu69_star.kairox.data.model.EpisodeComment
import io.github.dipu69_star.kairox.data.offline.DownloadUtil
import io.github.dipu69_star.kairox.data.relTime
import io.github.dipu69_star.kairox.ui.AppState
import io.github.dipu69_star.kairox.ui.PlaybackData
import io.github.dipu69_star.kairox.ui.components.AuthorAvatar
import io.github.dipu69_star.kairox.ui.components.AvatarCircle
import io.github.dipu69_star.kairox.ui.navigation.Navigator
import io.github.dipu69_star.kairox.ui.navigation.Route
import kotlinx.coroutines.delay
import kotlin.math.abs

private fun fmt(ms: Long): String {
    if (ms <= 0) return "0:00"
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

/** Network-family errors (all ERROR_CODE_IO_* live in the 2xxx range). */
private fun isNetworkPlaybackError(errorCode: Int): Boolean = errorCode / 1000 == 2

/** Plain-words reason for a playback failure — never a stack trace. */
private fun playbackErrorMessage(errorCode: Int): String = when (errorCode) {
    PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
    PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE,
    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
    PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
    PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
    PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED,
    PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE ->
        "Network problem — the stream couldn't be loaded. Check your connection and try again."
    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
    PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
    PlaybackException.ERROR_CODE_DECODING_FAILED,
    PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
    PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
    PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED ->
        "This phone couldn't decode this video."
    PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
    PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
    PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ->
        "This video's format isn't supported."
    else -> "Something went wrong while playing this video."
}

private fun trackLanguageLabel(format: Format, fallback: String): String {
    val label = format.label?.takeIf { it.isNotBlank() }
    if (label != null) return label
    return when (format.language?.lowercase()) {
        "en", "eng" -> "English"
        "hi", "hin" -> "Hindi"
        "ja", "jpn" -> "Japanese"
        "te", "tel" -> "Telugu"
        "ta", "tam" -> "Tamil"
        "es", "spa" -> "Spanish"
        "und", null -> fallback
        else -> format.language!!.replaceFirstChar { it.uppercase() }
    }
}

@Composable
fun PlayerScreen(state: AppState, nav: Navigator, animeId: String, episodeId: String) {
    LaunchedEffect(animeId, episodeId) { state.openPlayback(animeId, episodeId) }
    val playback = state.playback
    val error = state.playbackError
    when {
        playback != null && playback.streamUrl.isNotBlank() ->
            PlayerContent(state, nav, playback)
        playback != null || error != null -> {
            Column(Modifier.fillMaxSize().background(Color.Black).padding(16.dp)) {
                IconButton(onClick = { nav.pop() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                }
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(error ?: "No playable stream for this episode.", color = Color.White,
                            style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { state.openPlayback(animeId, episodeId) }) { Text("Retry") }
                    }
                }
            }
        }
        else -> {
            Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun PlayerContent(state: AppState, nav: Navigator, playback: PlaybackData) {
    val anime = playback.anime
    val episode = playback.episode
    val context = LocalContext.current
    val activity = context as? Activity
    val episodeNumber = episode.episodeNumber.toInt()

    var streamOverride by remember(episode.id) { mutableStateOf<String?>(null) }
    val streamUrl = streamOverride ?: playback.streamUrl
    // Position captured at the moment the user switches quality/source, so
    // the rebuilt player resumes THERE instead of jumping back to the
    // position the episode was originally opened at (playback.resumeMs).
    var pendingSeekMs by remember(episode.id) { mutableLongStateOf(-1L) }
    // Incremented by the error overlay's Retry button; part of the player
    // remember keys so a retry rebuilds the player from scratch.
    var retryCount by remember(episode.id) { mutableIntStateOf(0) }
    // User-visible playback failure (plain words) and buffering state,
    // driven by the Player.Listener below.
    var playerError by remember(episode.id) { mutableStateOf<String?>(null) }
    var isBuffering by remember { mutableStateOf(true) }

    val player = remember(episode.id, streamUrl, retryCount) {
        val mediaSourceFactory = DefaultMediaSourceFactory(DownloadUtil.getCacheDataSourceFactory(context))
        // Decoder fallback: if the hardware decoder fails on a file (common
        // with HEVC/MKV on low-end phones), retry with another decoder
        // instead of killing playback outright.
        val renderersFactory = DefaultRenderersFactory(context).setEnableDecoderFallback(true)
        // Light buffers: fast start, bounded memory for weak phones.
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(10_000, 30_000, 1_500, 3_000)
            .build()
        ExoPlayer.Builder(context, renderersFactory).setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl).build().apply {
            val itemBuilder = MediaItem.Builder().setUri(Uri.parse(streamUrl))
            if (playback.subtitles.isNotEmpty()) {
                val subs = playback.subtitles.filter { it.url.isNotBlank() }.map { sub ->
                    MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
                        .setMimeType(sub.mimeType.ifBlank { MimeTypes.TEXT_VTT })
                        .setLanguage(sub.languageCode)
                        .setLabel(sub.label.ifBlank { sub.languageCode })
                        .setSelectionFlags(if (sub.defaultTrack) C.SELECTION_FLAG_DEFAULT else 0)
                        .build()
                }
                if (subs.isNotEmpty()) itemBuilder.setSubtitleConfigurations(subs)
            }
            setMediaItem(itemBuilder.build())
            // English-preferred audio (fixes multi-audio files whose first
            // track is not English), then the user's saved preferences.
            var params = trackSelectionParameters.buildUpon()
                .setPreferredAudioLanguage("en")
            if (playback.preferredSubtitleLang.equals("off", ignoreCase = true)) {
                params = params.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            } else if (playback.preferredSubtitleLang.isNotBlank()) {
                params = params.setPreferredTextLanguage(playback.preferredSubtitleLang)
            }
            val qualityHeight = playback.preferredQuality.filter { it.isDigit() }.toIntOrNull()
            if (qualityHeight != null) {
                params = params.setMaxVideoSize(Int.MAX_VALUE, qualityHeight)
            } else {
                // "Auto" (or blank): cap at 720p so multi-variant streams
                // don't hand a weak phone a heavier variant than it needs.
                params = params.setMaxVideoSize(Int.MAX_VALUE, 720)
            }
            trackSelectionParameters = params.build()
            prepare()
            val startAtMs = if (pendingSeekMs >= 0L) pendingSeekMs else playback.resumeMs
            if (startAtMs > 0) seekTo(startAtMs)
            playWhenReady = true
        }
    }
    var isPlaying by remember { mutableStateOf(true) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var ended by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var fullscreen by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1f) }
    var quality by remember { mutableStateOf(playback.preferredQuality) }
    var subtitle by remember { mutableStateOf("Auto") }
    var subtitleSize by remember { mutableStateOf("Medium") }
    var menu by remember { mutableStateOf<String?>(null) }
    var seekFlash by remember { mutableStateOf<String?>(null) }
    var nextCountdown by remember { mutableIntStateOf(-1) }
    var audioTracks by remember { mutableStateOf<List<Pair<String, TrackSelectionOverride>>>(emptyList()) }
    var textTracks by remember { mutableStateOf<List<Pair<String, TrackSelectionOverride>>>(emptyList()) }
    var introSkipped by remember(episode.id) { mutableStateOf(false) }

    DisposableEffect(player) {
        // One silent auto-retry per player instance for network hiccups
        // (archive.org drops connections often); a second failure surfaces
        // the error overlay instead of looping.
        var autoRetried = false
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(s: Int) {
                if (s == Player.STATE_ENDED) ended = true
                isBuffering = s == Player.STATE_BUFFERING
                if (s == Player.STATE_READY) playerError = null
            }
            override fun onPlayerError(error: PlaybackException) {
                if (isNetworkPlaybackError(error.errorCode) && !autoRetried) {
                    autoRetried = true
                    player.prepare()
                } else {
                    playerError = playbackErrorMessage(error.errorCode)
                }
            }
            override fun onIsPlayingChanged(p: Boolean) { isPlaying = p }
            override fun onTracksChanged(tracks: Tracks) {
                val audios = mutableListOf<Pair<String, TrackSelectionOverride>>()
                val texts = mutableListOf<Pair<String, TrackSelectionOverride>>()
                tracks.groups.forEach { group ->
                    if (group.type == C.TRACK_TYPE_AUDIO) {
                        for (i in 0 until group.length) {
                            audios.add(trackLanguageLabel(group.getTrackFormat(i), "Audio ${audios.size + 1}") to
                                TrackSelectionOverride(group.mediaTrackGroup, i))
                        }
                    } else if (group.type == C.TRACK_TYPE_TEXT) {
                        for (i in 0 until group.length) {
                            texts.add(trackLanguageLabel(group.getTrackFormat(i), "Subtitle ${texts.size + 1}") to
                                TrackSelectionOverride(group.mediaTrackGroup, i))
                        }
                    }
                }
                audioTracks = audios
                textTracks = texts
            }
        }
        player.addListener(listener)
        isBuffering = player.playbackState == Player.STATE_BUFFERING || player.playbackState == Player.STATE_IDLE
        onDispose {
            state.savePlaybackProgress(player.currentPosition, player.duration)
            player.removeListener(listener)
            player.release()
        }
    }
    LaunchedEffect(player) {
        var ticks = 0
        while (true) {
            position = player.currentPosition
            duration = player.duration.coerceAtLeast(0L)
            ticks++
            if (ticks % 10 == 0 && duration > 0) {
                state.savePlaybackProgress(position, duration)
            }
            // Auto skip-intro when the user enabled it and timestamps exist.
            val introStart = (episode.introStartSec ?: 0L) * 1000
            val introEnd = (episode.introEndSec ?: 0L) * 1000
            if (state.skipIntroAuto && !introSkipped && introEnd > introStart && position in introStart..introEnd) {
                introSkipped = true
                player.seekTo(introEnd)
            }
            delay(500)
        }
    }
    // Auto-next countdown
    LaunchedEffect(ended) {
        val next = playback.next
        if (ended && playback.autoPlayNext && next != null) {
            nextCountdown = 5
            while (nextCountdown > 0) { delay(1000); nextCountdown-- }
            nav.replaceTop(Route.Player(anime.id, next.id))
        } else {
            nextCountdown = -1
        }
    }
    // Fullscreen handling
    DisposableEffect(fullscreen) {
        val window = activity?.window
        if (window != null) {
            val controller = androidx.core.view.WindowInsetsControllerCompat(window, window.decorView)
            if (fullscreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                controller.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose { }
    }
    DisposableEffect(Unit) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.let { androidx.core.view.WindowInsetsControllerCompat(it, it.decorView).show(androidx.core.view.WindowInsetsCompat.Type.systemBars()) }
        }
    }

    val audioManager = remember { context.getSystemService(android.content.Context.AUDIO_SERVICE) as AudioManager }
    val introStartMs = (episode.introStartSec ?: 0L) * 1000
    val introEndMs = (episode.introEndSec ?: 0L) * 1000
    val hasIntro = introEndMs > introStartMs && introStartMs >= 0

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Box(
            Modifier
                .then(if (fullscreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                .background(Color.Black)
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        this.player = player
                        useController = false
                        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    }
                },
                update = { view ->
                    val frac = when (subtitleSize) { "Small" -> 0.035f; "Large" -> 0.075f; else -> 0.0533f }
                    view.subtitleView?.setFractionalTextSize(frac)
                },
                modifier = Modifier.fillMaxSize()
            )
            // Gesture layer: double-tap seek, horizontal drag seek, vertical drag volume (right) / brightness (left)
            Box(
                Modifier.fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { showControls = !showControls },
                            onDoubleTap = { offset ->
                                val left = offset.x < size.width / 2
                                val delta = if (left) -10_000L else 10_000L
                                player.seekTo((player.currentPosition + delta).coerceIn(0L, player.duration.coerceAtLeast(0L)))
                                seekFlash = if (left) "−10s" else "+10s"
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        var mode = ""
                        var acc = 0f
                        detectDragGestures(
                            onDragStart = { mode = ""; acc = 0f },
                            onDrag = { change, drag ->
                                if (mode.isEmpty()) {
                                    mode = if (abs(drag.x) > abs(drag.y)) "seek"
                                    else if (change.position.x > size.width / 2) "vol" else "bright"
                                }
                                acc += if (mode == "seek") drag.x else -drag.y
                                when (mode) {
                                    "seek" -> if (abs(acc) > 60f) {
                                        player.seekTo((player.currentPosition + (acc * 40).toLong()).coerceIn(0L, player.duration.coerceAtLeast(0L)))
                                        acc = 0f
                                    }
                                    "vol" -> if (abs(acc) > 40f) {
                                        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                        val step = if (acc > 0) 1 else -1
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (cur + step).coerceIn(0, max), 0)
                                        seekFlash = "Volume ${(cur + step).coerceIn(0, max)}/$max"
                                        acc = 0f
                                    }
                                    "bright" -> if (abs(acc) > 40f) {
                                        val win = activity?.window
                                        if (win != null) {
                                            val attrs = win.attributes
                                            attrs.screenBrightness = (attrs.screenBrightness + if (acc > 0) 0.08f else -0.08f).coerceIn(0.05f, 1f)
                                            win.attributes = attrs
                                            seekFlash = "Brightness ${(attrs.screenBrightness * 100).toInt()}%"
                                        }
                                        acc = 0f
                                    }
                                }
                            }
                        )
                    }
            )
            if (seekFlash != null) {
                LaunchedEffect(seekFlash) { delay(700); seekFlash = null }
                Box(Modifier.align(Alignment.Center).clip(RoundedCornerShape(20.dp)).background(Color.Black.copy(alpha = 0.65f)).padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(seekFlash!!, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
            if (showControls && !ended) {
                // Top bar
                Row(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { nav.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White) }
                    Column(Modifier.weight(1f)) {
                        Text(anime.title, color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        Text("Episode $episodeNumber · ${episode.title}", color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                    IconButton(onClick = {
                        activity?.enterPictureInPictureMode(
                            PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()
                        )
                    }) { Icon(Icons.Filled.PictureInPictureAlt, "Picture in picture", tint = Color.White) }
                }
                // Centre controls
                Row(
                    Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(26.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { playback.previous?.let { nav.replaceTop(Route.Player(anime.id, it.id)) } },
                        enabled = playback.previous != null
                    ) {
                        Icon(Icons.Filled.SkipPrevious, "Previous episode", tint = Color.White, modifier = Modifier.size(34.dp))
                    }
                    Box(Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                        IconButton(onClick = { if (player.isPlaying) player.pause() else player.play() }) {
                            Icon(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Play/Pause", tint = Color.White, modifier = Modifier.size(36.dp))
                        }
                    }
                    IconButton(
                        onClick = { playback.next?.let { nav.replaceTop(Route.Player(anime.id, it.id)) } },
                        enabled = playback.next != null
                    ) {
                        Icon(Icons.Filled.SkipNext, "Next episode", tint = Color.White, modifier = Modifier.size(34.dp))
                    }
                }
                // Bottom controls
                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 12.dp, vertical = 2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(fmt(position), color = Color.White, style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = if (duration > 0) position.toFloat() / duration else 0f,
                            onValueChange = { f -> if (duration > 0) player.seekTo((f * duration).toLong()) },
                            modifier = Modifier.weight(1f).height(22.dp)
                        )
                        Text(fmt(duration), color = Color.White, style = MaterialTheme.typography.labelSmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { player.seekTo((player.currentPosition - 10_000).coerceAtLeast(0L)) }) {
                            Icon(Icons.Filled.Replay, null, tint = Color.White, modifier = Modifier.size(18.dp)); Text(" 10", color = Color.White)
                        }
                        TextButton(onClick = { player.seekTo(player.currentPosition + 10_000) }) {
                            Icon(Icons.Filled.FastForward, null, tint = Color.White, modifier = Modifier.size(18.dp)); Text(" 10", color = Color.White)
                        }
                        Spacer(Modifier.weight(1f))
                        Box {
                            TextButton(onClick = { menu = "speed" }) { Text("${speed}x", color = Color.White) }
                            DropdownMenu(expanded = menu == "speed", onDismissRequest = { menu = null }) {
                                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { s ->
                                    DropdownMenuItem(text = { Text("${s}x") }, onClick = { speed = s; player.setPlaybackSpeed(s); menu = null })
                                }
                            }
                        }
                        Box {
                            TextButton(onClick = { menu = "quality" }) { Text(quality, color = Color.White) }
                            DropdownMenu(expanded = menu == "quality", onDismissRequest = { menu = null }) {
                                listOf("Auto", "1080p", "720p", "480p", "360p").forEach { q ->
                                    DropdownMenuItem(text = { Text(q) }, onClick = {
                                        quality = q
                                        val maxH = when (q) { "1080p" -> 1080; "720p" -> 720; "480p" -> 480; "360p" -> 360; else -> Int.MAX_VALUE }
                                        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().setMaxVideoSize(Int.MAX_VALUE, maxH).build()
                                        menu = null
                                    })
                                }
                                if (playback.assets.isNotEmpty()) {
                                    playback.assets.forEach { asset ->
                                        DropdownMenuItem(text = { Text("Source: ${asset.qualityLabel}") }, onClick = {
                                            quality = asset.qualityLabel
                                            if (asset.bestUrl.isNotBlank()) {
                                                // Capture the position BEFORE the
                                                // stream change rebuilds the player.
                                                pendingSeekMs = player.currentPosition
                                                streamOverride = asset.bestUrl
                                            }
                                            menu = null
                                        })
                                    }
                                }
                            }
                        }
                        if (audioTracks.size > 1) {
                            Box {
                                TextButton(onClick = { menu = "audio" }) { Text("Audio", color = Color.White) }
                                DropdownMenu(expanded = menu == "audio", onDismissRequest = { menu = null }) {
                                    audioTracks.forEach { (label, override) ->
                                        DropdownMenuItem(text = { Text(label) }, onClick = {
                                            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                                .setOverrideForType(override).build()
                                            menu = null
                                        })
                                    }
                                }
                            }
                        }
                        Box {
                            TextButton(onClick = { menu = "sub" }) { Text("CC: $subtitle", color = Color.White) }
                            DropdownMenu(expanded = menu == "sub", onDismissRequest = { menu = null }) {
                                DropdownMenuItem(text = { Text("Subtitles: Off") }, onClick = {
                                    subtitle = "Off"
                                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
                                    menu = null
                                })
                                textTracks.forEach { (label, override) ->
                                    DropdownMenuItem(text = { Text("Subtitle: $label") }, onClick = {
                                        subtitle = label
                                        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                            .setOverrideForType(override).build()
                                        menu = null
                                    })
                                }
                                listOf("Small", "Medium", "Large").forEach { s ->
                                    DropdownMenuItem(text = { Text("Subtitle size: $s") }, onClick = { subtitleSize = s; menu = null })
                                }
                            }
                        }
                        IconButton(onClick = { fullscreen = !fullscreen }) {
                            Icon(if (fullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen, "Fullscreen", tint = Color.White)
                        }
                    }
                }
                // Skip Intro: shown during the episode's real intro window
                if (hasIntro && position in introStartMs..introEndMs) {
                    Button(
                        onClick = { player.seekTo(introEndMs); introSkipped = true },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 108.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) { Text("Skip Intro") }
                }
            }
            if (ended) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.75f)), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Episode finished", color = Color.White, style = MaterialTheme.typography.titleLarge)
                        if (playback.next != null && playback.autoPlayNext && nextCountdown > 0) {
                            Text("Next episode in ${nextCountdown}s…", color = Color.White.copy(alpha = 0.8f))
                            Spacer(Modifier.height(10.dp))
                            Row {
                                Button(onClick = { nav.replaceTop(Route.Player(anime.id, playback.next.id)) }) { Text("Play Next Now") }
                                Spacer(Modifier.width(10.dp))
                                TextButton(onClick = { nextCountdown = -1; ended = false }) { Text("Cancel", color = Color.White) }
                            }
                        } else {
                            Spacer(Modifier.height(10.dp))
                            Row {
                                Button(onClick = { player.seekTo(0); player.play(); ended = false }) { Text("Replay") }
                                Spacer(Modifier.width(10.dp))
                                TextButton(onClick = { nav.pop() }) { Text("Back", color = Color.White) }
                            }
                        }
                    }
                }
            }
            // Buffering spinner: initial load and rebuffering, but never
            // over the error overlay or the end screen.
            if (isBuffering && playerError == null && !ended) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White)
                }
            }
            // Playback failure: plain-words reason + Retry (rebuilds the
            // player, resuming at the position where it failed).
            if (playerError != null) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.85f)), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                        Text("Couldn't play this video.", color = Color.White,
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(playerError!!, color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(14.dp))
                        Button(onClick = {
                            pendingSeekMs = player.currentPosition
                            playerError = null
                            retryCount++
                        }) { Text("Retry") }
                    }
                }
            }
        }
        if (!fullscreen) {
            EpisodeInfoAndComments(state, nav, playback, Modifier.weight(1f))
        }
    }
}

@Composable
private fun EpisodeInfoAndComments(state: AppState, nav: Navigator, playback: PlaybackData, modifier: Modifier = Modifier) {
    val anime = playback.anime
    val episode = playback.episode
    val uiAnime = state.animeById(anime.id)
    var draft by remember(episode.id) { mutableStateOf("") }
    var replyTo by remember(episode.id) { mutableStateOf<EpisodeComment?>(null) }
    var sort by remember(episode.id) { mutableStateOf("Newest") }
    val all = state.episodeComments
    // Same one-level threading as post comments: replies under their
    // top-level parent (chronological), orphans of deleted parents and
    // legacy reply-to-reply rows surface as top-level rows.
    val flattened = remember(all, sort) {
        val byId = all.associateBy { it.id }
        val tops = all.filter { it.parentId.isBlank() || it.parentId !in byId }
        val claimed = mutableSetOf<String>()
        val threads = tops.map { top ->
            val replies = all.filter { it.parentId == top.id }
                .sortedWith(compareBy({ it.createdAt?.seconds ?: 0L }, { it.createdAt?.nanoseconds ?: 0 }))
            claimed.addAll(replies.map { it.id })
            top to replies
        }
        val topIds = tops.map { it.id }.toSet()
        val strays = all.filter { it.id !in claimed && it.id !in topIds }
        val orderedTops = (threads.map { it.first } + strays).let { list ->
            when (sort) {
                "Oldest" -> list.sortedWith(
                    compareBy({ it.createdAt?.seconds ?: 0L }, { it.createdAt?.nanoseconds ?: 0 })
                )
                "Top" -> list.sortedWith(
                    compareByDescending<EpisodeComment> { it.likeCount }
                        .thenByDescending { it.createdAt?.seconds ?: 0L }
                )
                else -> list.sortedWith(
                    compareByDescending<EpisodeComment> { it.createdAt?.seconds ?: 0L }
                        .thenByDescending { it.createdAt?.nanoseconds ?: 0 }
                )
            }
        }
        val repliesByTop = threads.toMap()
        orderedTops.flatMap { top ->
            listOf(top to 0) + (repliesByTop[top].orEmpty()).map { it to 1 }
        }
    }
    val replyCounts = remember(all) {
        all.filter { it.parentId.isNotBlank() }.groupingBy { it.parentId }.eachCount()
    }
    Column(modifier.background(MaterialTheme.colorScheme.background)) {
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Column(Modifier.padding(16.dp)) {
                    Text("${anime.title} — Episode ${episode.episodeNumber}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (episode.title.isNotBlank()) {
                        Text(episode.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    val audioLine = episode.audioLanguages.joinToString(" · ") {
                        when (it.lowercase()) {
                            "en", "eng" -> "English"; "hi", "hin" -> "Hindi"; "ja", "jpn" -> "Japanese"
                            else -> it.replaceFirstChar { c -> c.uppercase() }
                        }
                    }
                    Text(
                        listOfNotNull(
                            if (audioLine.isNotBlank()) "Audio: $audioLine" else null,
                            if (episode.subtitleType.isNotBlank()) "Subtitles: ${episode.subtitleType}" else null,
                        ).joinToString("  ·  ").ifBlank { "Streaming from the KaiRox catalog." },
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    if (uiAnime != null) {
                        val uiEp = state.uiEpisodes(anime.id).firstOrNull { it.id == episode.id }
                        if (uiEp != null && uiEp.streamUrl.isNotBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Button(onClick = { state.startDownload(uiAnime, uiEp) }) {
                                Icon(Icons.Filled.Download, null, modifier = Modifier.size(18.dp))
                                Text(" Download episode")
                            }
                        }
                    }
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Comments (${all.size})", style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    listOf("Newest", "Oldest", "Top").forEach { s ->
                        Box(
                            Modifier.padding(start = 6.dp).clip(RoundedCornerShape(16.dp))
                                .background(if (sort == s) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { sort = s }.padding(horizontal = 11.dp, vertical = 5.dp)
                        ) {
                            Text(s, color = if (sort == s) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                if (!state.isSignedIn) {
                    Text("Sign in to comment on this episode.", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
            if (state.episodeCommentsLoading) {
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(Modifier.size(26.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("Loading comments…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else if (flattened.isEmpty()) {
                item {
                    Text("No comments yet — be the first to share your take on this episode.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
                }
            }
            items(flattened, key = { it.first.id }) { (comment, depth) ->
                EpisodeCommentRow(
                    state, comment, depth = depth,
                    replyCount = if (depth == 0) replyCounts[comment.id] ?: 0 else 0,
                    onReply = { replyTo = comment }
                )
            }
        }
        if (state.isSignedIn) {
            if (replyTo != null) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Replying to ${replyTo!!.authorName}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f), maxLines = 1)
                    TextButton(onClick = { replyTo = null }) { Text("Cancel") }
                }
            }
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    draft, { draft = it.take(COMMENT_BODY_MAX_CHARS) },
                    placeholder = { Text(if (replyTo != null) "Write a reply…" else "Comment on this episode…") },
                    modifier = Modifier.weight(1f), maxLines = 4,
                    supportingText = if (draft.length >= COMMENT_BODY_MAX_CHARS - 100) {
                        { Text("${draft.length}/$COMMENT_BODY_MAX_CHARS") }
                    } else null
                )
                IconButton(
                    onClick = {
                        if (draft.isNotBlank()) {
                            val target = replyTo
                            state.addEpisodeComment(draft, target?.let { it.parentId.ifBlank { it.id } })
                            draft = ""; replyTo = null
                        }
                    },
                    enabled = draft.isNotBlank()
                ) { Icon(Icons.AutoMirrored.Filled.Send, "Send comment") }
            }
        }
    }
}

@Composable
private fun EpisodeCommentRow(
    state: AppState,
    comment: EpisodeComment,
    depth: Int,
    replyCount: Int = 0,
    onReply: () -> Unit,
) {
    val liked = state.likedEpisodeCommentIds.contains(comment.id)
    Row(Modifier.fillMaxWidth().padding(start = (16 + depth * 28).dp, end = 16.dp, top = 6.dp, bottom = 6.dp)) {
        AuthorAvatar(comment.authorName.ifBlank { "Fan" }, comment.authorPhotoUrl, 32)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(comment.authorName.ifBlank { "Anime Fan" }, style = MaterialTheme.typography.labelLarge)
                val time = relTime(comment.createdAt)
                if (time.isNotBlank()) {
                    Text("  ·  $time", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(comment.body, style = MaterialTheme.typography.bodyLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { state.toggleEpisodeCommentLike(comment) }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Filled.ThumbUp, "Like comment",
                        tint = if (liked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp))
                }
                Text("${comment.likeCount}", style = MaterialTheme.typography.labelSmall)
                TextButton(onClick = onReply) { Text("Reply") }
                if (replyCount > 0) {
                    Text("${replyCount} ${if (replyCount == 1) "reply" else "replies"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (state.isSignedIn && (comment.authorId == state.uid || state.isAdmin)) {
                    IconButton(onClick = { state.deleteEpisodeComment(comment) }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Filled.Delete, "Delete comment", modifier = Modifier.size(15.dp))
                    }
                }
            }
        }
    }
}
