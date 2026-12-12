package io.github.dipu69_star.kairox.ui.screens

import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import io.github.dipu69_star.kairox.data.Anime
import io.github.dipu69_star.kairox.data.VideoSources
import io.github.dipu69_star.kairox.data.huesFor
import io.github.dipu69_star.kairox.data.remote.AniListAnime
import io.github.dipu69_star.kairox.data.remote.AniListDetail
import io.github.dipu69_star.kairox.data.remote.AniListRepository
import io.github.dipu69_star.kairox.data.remote.ArchiveItem
import io.github.dipu69_star.kairox.data.remote.InternetArchiveRepository
import io.github.dipu69_star.kairox.ui.components.AnimeCard
import io.github.dipu69_star.kairox.ui.components.CappedAsyncImage
import io.github.dipu69_star.kairox.ui.components.SectionHeader
import io.github.dipu69_star.kairox.ui.navigation.Navigator
import io.github.dipu69_star.kairox.ui.navigation.Route

private fun AniListAnime.toCardAnime(): Anime {
    val (a, b) = huesFor(title)
    return Anime(
        id = "anilist:$id", title = title, jpTitle = romaji, year = seasonYear ?: 0,
        rating = (averageScore ?: 0) / 10.0, genres = genres, type = format ?: "TV",
        status = status ?: "", studio = "", season = "", episodes = episodes ?: 1,
        synopsis = description, hueA = a, hueB = b, posterUrl = coverUrl ?: "",
        bannerUrl = bannerUrl ?: "", popularity = (popularity ?: 0).toDouble()
    )
}

private fun ArchiveItem.toCardAnime(): Anime {
    val (a, b) = huesFor(title)
    return Anime(
        id = "archive:$identifier", title = title, jpTitle = "", year = 0, rating = 0.0,
        genres = listOf("Free"), type = "Movie", status = "Free", studio = "", season = "",
        episodes = 1, synopsis = description, hueA = a, hueB = b, posterUrl = thumbnailUrl
    )
}

/** Home supplement: AniList trending (existing card/rail style, UI unchanged). */
@Composable
fun AniListTrendingRail(nav: Navigator) {
    var items by remember { mutableStateOf<List<AniListAnime>>(emptyList()) }
    LaunchedEffect(Unit) {
        AniListRepository.trending().onSuccess { items = it }
    }
    if (items.isEmpty()) return
    SectionHeader("Trending on AniList")
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(items, key = { it.id }) { anime ->
            AnimeCard(anime.toCardAnime(), onClick = { nav.push(Route.AniListDetail(anime.id)) })
        }
    }
    Spacer(Modifier.height(14.dp))
}

/** Home supplement: public-domain / CC videos from Internet Archive. */
@Composable
fun FreeToWatchRail(nav: Navigator) {
    var items by remember { mutableStateOf<List<ArchiveItem>>(emptyList()) }
    LaunchedEffect(Unit) {
        InternetArchiveRepository.freeToWatch().onSuccess { items = it.take(20) }
    }
    if (items.isEmpty()) return
    SectionHeader("Free to Watch")
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(items, key = { it.identifier }) { item ->
            AnimeCard(item.toCardAnime(),
                onClick = { nav.push(Route.ArchivePlayer(item.identifier, item.title)) })
        }
    }
    Spacer(Modifier.height(14.dp))
}

/** Search supplement: AniList results for the current query. */
@Composable
fun AniListSearchResults(query: String, nav: Navigator) {
    var items by remember(query) { mutableStateOf<List<AniListAnime>>(emptyList()) }
    LaunchedEffect(query) {
        if (query.isBlank()) { items = emptyList(); return@LaunchedEffect }
        kotlinx.coroutines.delay(500)
        AniListRepository.search(query).onSuccess { items = it.take(12) }
    }
    if (items.isEmpty()) return
    SectionHeader("More from AniList")
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(items, key = { it.id }) { anime ->
            AnimeCard(anime.toCardAnime(), onClick = { nav.push(Route.AniListDetail(anime.id)) })
        }
    }
    Spacer(Modifier.height(10.dp))
}

@Composable
fun AniListDetailScreen(nav: Navigator, anilistId: Int) {
    val context = LocalContext.current
    var detail by remember(anilistId) { mutableStateOf<AniListDetail?>(null) }
    var error by remember(anilistId) { mutableStateOf<String?>(null) }
    var reload by remember(anilistId) { mutableIntStateOf(0) }
    LaunchedEffect(anilistId, reload) {
        error = null
        AniListRepository.details(anilistId)
            .onSuccess { detail = it }
            .onFailure { error = it.message ?: "Could not load from AniList" }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { nav.pop() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                }
                Text(detail?.anime?.title ?: "AniList",
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    maxLines = 1)
            }
        }
        val d = detail
        if (d == null) {
            item {
                Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (error == null) CircularProgressIndicator()
                    else {
                        Text(error!!, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = { reload++ }) { Text("Retry") }
                    }
                }
            }
            return@LazyColumn
        }
        item {
            val banner = d.anime.bannerUrl ?: d.anime.coverUrl
            if (!banner.isNullOrBlank()) {
                Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
                    CappedAsyncImage(banner, d.anime.title, 1280, 720, Modifier.fillMaxSize())
                }
            }
            Column(Modifier.padding(16.dp)) {
                Text(d.anime.title, style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold)
                if (d.anime.romaji.isNotBlank() && d.anime.romaji != d.anime.title)
                    Text(d.anime.romaji, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    listOfNotNull(
                        d.anime.averageScore?.let { "★ ${it / 10.0}" },
                        d.anime.seasonYear?.toString(), d.anime.format, d.anime.status,
                        d.anime.episodes?.let { "$it episodes" }
                    ).joinToString(" · "),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (d.anime.genres.isNotEmpty())
                    Text(d.anime.genres.joinToString(" · "),
                        color = MaterialTheme.colorScheme.primary)
                if (d.anime.description.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(d.anime.description, style = MaterialTheme.typography.bodyLarge)
                }
                Spacer(Modifier.height(14.dp))
                // Player logic: own source -> ExoPlayer; YouTube trailer -> embed;
                // otherwise Watch-on buttons below.
                val own = VideoSources.ownStream(d.anime.id)
                if (own != null) {
                    Button(onClick = { nav.push(Route.StreamPlayer(own, d.anime.title)) },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Filled.PlayArrow, null); Text(" Watch Now", fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(10.dp))
                }
                if (d.trailerSite == "youtube" && !d.trailerId.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = { nav.push(Route.YouTubePlayer(d.trailerId, d.anime.title + " — Trailer")) },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Filled.PlayArrow, null); Text(" Watch Trailer")
                    }
                    Spacer(Modifier.height(10.dp))
                }
                if (d.streamingEpisodes.isNotEmpty()) {
                    Text("Watch on", style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    d.streamingEpisodes.distinctBy { it.site }.forEach { ep ->
                        OutlinedButton(
                            onClick = {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ep.url)))
                            },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            shape = RoundedCornerShape(12.dp)) {
                            Text("Watch on ${ep.site}")
                        }
                    }
                }
            }
        }
        if (d.recommendations.isNotEmpty()) {
            item {
                SectionHeader("Recommended")
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(d.recommendations, key = { it.id }) { anime ->
                        AnimeCard(anime.toCardAnime(),
                            onClick = { nav.push(Route.AniListDetail(anime.id)) })
                    }
                }
            }
        }
    }
}

/** Internet Archive playback in the existing ExoPlayer stack, with retry. */
@Composable
fun ArchivePlayerScreen(nav: Navigator, identifier: String, title: String) {
    var url by remember(identifier) { mutableStateOf<String?>(null) }
    var error by remember(identifier) { mutableStateOf<String?>(null) }
    var reload by remember(identifier) { mutableIntStateOf(0) }
    LaunchedEffect(identifier, reload) {
        error = null; url = null
        InternetArchiveRepository.playableFiles(identifier)
            .onSuccess { files ->
                val first = files.firstOrNull()
                if (first == null) error = "No playable file in this item."
                else url = first.url(identifier)
            }
            .onFailure { error = it.message ?: "Could not load from Internet Archive" }
    }
    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { nav.pop() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
            }
            Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold, maxLines = 1)
        }
        when {
            url != null -> ExoStreamView(url!!, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
            error != null -> Column(Modifier.padding(24.dp)) {
                Text(error!!, color = Color.White)
                Spacer(Modifier.height(10.dp))
                Button(onClick = { reload++ }) { Text("Retry") }
            }
            else -> Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
    }
}

/** Direct HLS/MP4 (own VideoSources) in ExoPlayer. */
@Composable
fun StreamPlayerScreen(nav: Navigator, streamUrl: String, title: String) {
    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { nav.pop() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
            }
            Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold, maxLines = 1)
        }
        ExoStreamView(streamUrl, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
    }
}

@Composable
private fun ExoStreamView(streamUrl: String, modifier: Modifier) {
    val context = LocalContext.current
    var retry by remember(streamUrl) { mutableIntStateOf(0) }
    val player = remember(streamUrl, retry) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(streamUrl))
            prepare(); playWhenReady = true
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    Column {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                }
            },
            modifier = modifier
        )
        OutlinedButton(onClick = { retry++ }, modifier = Modifier.padding(16.dp)) {
            Text("Retry playback")
        }
    }
}

/** YouTube trailer / official-channel embed via WebView (no extra library). */
@Composable
fun YouTubePlayerScreen(nav: Navigator, videoId: String, title: String) {
    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { nav.pop() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
            }
            Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold, maxLines = 1)
        }
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    webChromeClient = WebChromeClient()
                    loadDataWithBaseURL(
                        "https://www.youtube.com",
                        "<html><body style='margin:0;background:#000'>" +
                            "<iframe width='100%' height='100%' " +
                            "src='https://www.youtube.com/embed/$videoId?autoplay=1&rel=0' " +
                            "frameborder='0' allow='autoplay; encrypted-media; fullscreen' " +
                            "allowfullscreen></iframe></body></html>",
                        "text/html", "UTF-8", null
                    )
                }
            },
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
        )
    }
}

/** Detail supplement: AniList trailer + "Watch on" for the catalog title. */
@Composable
fun AniListDetailSupplement(title: String, nav: Navigator) {
    val context = LocalContext.current
    var detail by remember(title) { mutableStateOf<AniListDetail?>(null) }
    LaunchedEffect(title) {
        val first = AniListRepository.search(title, perPage = 1).getOrNull()?.firstOrNull()
            ?: return@LaunchedEffect
        AniListRepository.details(first.id).onSuccess { detail = it }
    }
    val d = detail ?: return
    val own = VideoSources.ownStream(d.anime.id)
    if (own == null && d.trailerId.isNullOrBlank() && d.streamingEpisodes.isEmpty()) return
    Column(Modifier.padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(16.dp))
        Text("Watch on", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        if (own != null) {
            Button(onClick = { nav.push(Route.StreamPlayer(own, d.anime.title)) },
                modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Filled.PlayArrow, null); Text(" Watch Now", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
        }
        if (d.trailerSite == "youtube" && !d.trailerId.isNullOrBlank()) {
            OutlinedButton(
                onClick = { nav.push(Route.YouTubePlayer(d.trailerId, d.anime.title + " — Trailer")) },
                modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Filled.PlayArrow, null); Text(" Watch Trailer")
            }
            Spacer(Modifier.height(8.dp))
        }
        d.streamingEpisodes.distinctBy { it.site }.forEach { ep ->
            OutlinedButton(
                onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ep.url))) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                shape = RoundedCornerShape(12.dp)) { Text("Watch on ${ep.site}") }
        }
    }
}
