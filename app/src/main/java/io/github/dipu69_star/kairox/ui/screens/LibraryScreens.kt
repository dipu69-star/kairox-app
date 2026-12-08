package io.github.dipu69_star.kairox.ui.screens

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.offline.Download
import io.github.dipu69_star.kairox.data.offline.DownloadRegistry
import io.github.dipu69_star.kairox.data.offline.DownloadUtil
import io.github.dipu69_star.kairox.ui.AppState
import io.github.dipu69_star.kairox.ui.components.AnimeCard
import io.github.dipu69_star.kairox.ui.components.EpisodeThumb
import io.github.dipu69_star.kairox.ui.components.PosterArt
import io.github.dipu69_star.kairox.ui.navigation.Navigator
import io.github.dipu69_star.kairox.ui.navigation.Route
import kotlinx.coroutines.delay

@Composable
fun MyListScreen(state: AppState, nav: Navigator) {
    var shelf by remember { mutableStateOf("All") }
    val shelves = listOf("All", "Watching", "Plan to Watch", "Completed", "Favourites", "History")
    val ids = when (shelf) {
        "All" -> (state.watchStatus.keys + state.favourites).distinct()
        "Favourites" -> state.favourites.toList()
        "History" -> emptyList()
        else -> state.watchStatus.filterValues { it == shelf }.keys.toList()
    }
    val list = ids.mapNotNull { id -> state.animeById(id) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("My List", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = { nav.push(Route.Downloads) }) { Icon(Icons.Filled.Download, "Downloads") }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(shelves) { s ->
                Box(
                    Modifier.clip(RoundedCornerShape(18.dp))
                        .background(if (shelf == s) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { shelf = s }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(s, color = if (shelf == s) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (shelf == "History") {
            if (state.history.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(bottom = 80.dp), contentAlignment = Alignment.Center) {
                    Text(
                        if (state.isSignedIn) "Nothing watched yet." else "Sign in to sync your watch history across devices.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
                    items(state.history, key = { it.id }) { entry ->
                        val anime = state.animeById(entry.animeId)
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { nav.push(Route.Player(entry.animeId, entry.episodeId)) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.width(110.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp))) {
                                EpisodeThumb(anime, entry.thumbnailUrl, Modifier.fillMaxSize())
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(entry.animeTitle, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                Text("S${entry.seasonNumber} · Episode ${entry.episodeNumber} — ${entry.episodeTitle}",
                                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                if (entry.durationMs > 0) {
                                    Spacer(Modifier.height(4.dp))
                                    LinearProgressIndicator(
                                        progress = { (entry.positionMs.toFloat() / entry.durationMs).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else if (list.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(bottom = 80.dp), contentAlignment = Alignment.Center) {
                Text("Nothing here yet — add anime from any Details page.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(110.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                gridItems(list, key = { it.id }) { anime ->
                    AnimeCard(anime, onClick = { nav.push(Route.Detail(anime.id)) }, width = 160)
                }
            }
        }
    }
}

private fun downloadStateLabel(download: Download?): String = when (download?.state) {
    Download.STATE_COMPLETED -> "Completed"
    Download.STATE_DOWNLOADING -> "Downloading"
    Download.STATE_QUEUED -> "Queued"
    Download.STATE_STOPPED -> "Paused"
    Download.STATE_FAILED -> "Failed"
    Download.STATE_REMOVING -> "Removing"
    Download.STATE_RESTARTING -> "Restarting"
    else -> "Queued"
}

@Composable
fun DownloadsScreen(state: AppState, nav: Navigator) {
    val context = LocalContext.current
    val metas by DownloadRegistry.entries(context).collectAsState(initial = emptyList())
    var downloads by remember { mutableStateOf<List<Download>>(emptyList()) }
    LaunchedEffect(Unit) {
        val manager = DownloadUtil.getDownloadManager(context)
        while (true) {
            downloads = manager.currentDownloads
            delay(1000)
        }
    }
    val byId = downloads.associateBy { it.request.id }
    val totalBytes = downloads.sumOf { it.bytesDownloaded.coerceAtLeast(0L) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { nav.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                Text("Downloads", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text("Storage", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text("%.1f MB downloaded on this device".format(totalBytes / 1_000_000.0),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    if (state.downloadWifiOnly) "Wi-Fi only downloads: ON (Settings)" else "Wi-Fi only downloads: OFF (Settings)",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Text(
                    "Download any episode from its Details page or the player — completed downloads play offline.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
        }
        if (metas.isEmpty()) {
            item { Text("No downloads yet.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(metas, key = { it.episodeId }) { meta ->
            val download = byId[meta.episodeId]
            val anime = state.animeById(meta.animeId)
            val label = downloadStateLabel(download)
            val pct = download?.percentDownloaded ?: if (label == "Completed") 100f else 0f
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.width(96.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp))) {
                    EpisodeThumb(anime, meta.thumbnailUrl, Modifier.fillMaxSize())
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("${meta.animeTitle} — EP ${meta.episodeNumber}", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    Text(meta.episodeTitle, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    Text("$label · ${pct.coerceIn(0f, 100f).toInt()}%",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(progress = { (pct / 100f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                }
                when (label) {
                    "Downloading", "Queued" -> IconButton(onClick = { DownloadUtil.pauseDownload(context, meta.episodeId) }) {
                        Icon(Icons.Filled.Pause, "Pause")
                    }
                    "Paused" -> IconButton(onClick = { DownloadUtil.resumeDownload(context, meta.episodeId) }) {
                        Icon(Icons.Filled.PlayArrow, "Resume")
                    }
                    "Completed" -> IconButton(onClick = { nav.push(Route.Player(meta.animeId, meta.episodeId)) }) {
                        Icon(Icons.Filled.PlayArrow, "Play offline")
                    }
                }
                IconButton(onClick = { DownloadUtil.removeDownload(context, meta.episodeId) }) {
                    Icon(Icons.Filled.Close, "Remove download")
                }
            }
        }
    }
}
