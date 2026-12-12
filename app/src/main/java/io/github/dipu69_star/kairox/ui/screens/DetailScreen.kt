package io.github.dipu69_star.kairox.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.dipu69_star.kairox.ui.AppState
import io.github.dipu69_star.kairox.ui.components.AnimeRail
import io.github.dipu69_star.kairox.ui.components.EpisodeThumb
import io.github.dipu69_star.kairox.ui.components.PosterArt
import io.github.dipu69_star.kairox.ui.components.PosterBanner
import io.github.dipu69_star.kairox.ui.components.RateStars
import io.github.dipu69_star.kairox.ui.components.SectionHeader
import io.github.dipu69_star.kairox.ui.components.SmallBadge
import io.github.dipu69_star.kairox.ui.navigation.Navigator
import io.github.dipu69_star.kairox.ui.navigation.Route

private val WeekDays = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")

private fun languageLabel(code: String): String = when (code.lowercase()) {
    "en", "eng", "english" -> "English"
    "hi", "hin", "hindi" -> "Hindi"
    "ja", "jpn", "japanese" -> "Japanese"
    "te", "tel", "telugu" -> "Telugu"
    "ta", "tam", "tamil" -> "Tamil"
    "es", "spa", "spanish" -> "Spanish"
    else -> code.replaceFirstChar { it.uppercase() }
}

@Composable
fun DetailScreen(state: AppState, nav: Navigator, animeId: String) {
    val anime = state.animeById(animeId)
    val context = LocalContext.current
    LaunchedEffect(animeId) { state.ensureEpisodes(animeId) }

    if (anime == null) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            IconButton(onClick = { nav.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text(
                if (state.catalogLoaded) "This title could not be found." else "Loading…",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 24.dp)
            )
        }
        return
    }

    var statusMenu by remember { mutableStateOf(false) }
    var epQuery by remember { mutableStateOf("") }
    var epPage by remember { mutableStateOf(1) }
    val status = state.watchStatus[animeId]
    val isFav = state.favourites.contains(animeId)
    val allEpisodes = state.uiEpisodes(animeId)
    val episodesLoading = state.episodesLoadingFor.contains(animeId)
    val seasonNumbers = remember(allEpisodes, state.seasonsCache[animeId]) {
        val fromSeasons = state.seasonsCache[animeId]?.map { it.seasonNumber.toInt() } ?: emptyList()
        (fromSeasons + allEpisodes.map { it.seasonNumber }).distinct().sorted().ifEmpty { listOf(1) }
    }
    var season by remember(animeId) { mutableStateOf(seasonNumbers.firstOrNull() ?: 1) }
    if (season !in seasonNumbers && seasonNumbers.isNotEmpty()) season = seasonNumbers.first()
    val seasonEpisodes = if (anime.type.equals("Movie", ignoreCase = true)) allEpisodes
        else allEpisodes.filter { it.seasonNumber == season }
    val filtered = seasonEpisodes.filter {
        epQuery.isBlank() || it.number.toString() == epQuery.trim() || it.title.contains(epQuery, ignoreCase = true)
    }
    val pageSize = 50
    val visible = filtered.take(pageSize * epPage)
    val audioLine = remember(allEpisodes) {
        val langs = allEpisodes.flatMap { it.audioLanguages }.distinct()
        if (langs.isEmpty()) "" else langs.joinToString(" · ") { languageLabel(it) }
    }
    val continueEntry = (if (state.isSignedIn) state.continueWatching else state.guestContinueWatching)
        .firstOrNull { it.animeId == animeId }
    val firstEpisode = allEpisodes.firstOrNull()
    // Catalog says this title has no episodes and none loaded: the Watch
    // button must say so plainly instead of sitting greyed and silent.
    val noEpisodes = !episodesLoading && firstEpisode == null && continueEntry == null &&
        (if (allEpisodes.isNotEmpty()) allEpisodes.size else anime.episodes) == 0
    // Remembered like the Home rails: full-catalog filters, recomputed
    // only when the catalog or this title changes — not per recomposition.
    val relatedRail = remember(state.catalog, animeId, anime.genres) {
        state.catalog.filter { it.id != animeId && it.genres.any { g -> g in anime.genres } }.take(8)
    }
    val recommendedRail = remember(state.catalog, animeId) {
        state.catalog.filter { it.id != animeId && it.rating >= 8.0 }.take(8)
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
                PosterBanner(anime, Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.25f), Color.Transparent, MaterialTheme.colorScheme.background))))
                IconButton(onClick = { nav.pop() }, modifier = Modifier.padding(8.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                }
            }
        }
        item {
            Row(Modifier.padding(horizontal = 16.dp).padding(top = 4.dp)) {
                Box(Modifier.width(104.dp).aspectRatio(0.70f).clip(RoundedCornerShape(12.dp))) {
                    PosterArt(anime, Modifier.fillMaxSize())
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(anime.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (anime.jpTitle.isNotBlank()) {
                        Text(anime.jpTitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Star, null, tint = Color(0xFFFACC15), modifier = Modifier.size(16.dp))
                        Text(" ${anime.rating}", style = MaterialTheme.typography.labelLarge)
                    }
                    Text("${anime.year} · ${anime.type} · ${anime.status}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${if (allEpisodes.isNotEmpty()) allEpisodes.size else anime.episodes} episode${if (anime.episodes > 1) "s" else ""}",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (audioLine.isNotBlank()) {
                        Text("Audio: $audioLine", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        val target = continueEntry?.episodeId ?: firstEpisode?.id
                        if (target != null) nav.push(Route.Player(animeId, target))
                    },
                    enabled = firstEpisode != null || continueEntry != null,
                    modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.PlayArrow, null)
                    Text(
                        when {
                            continueEntry != null -> " Continue"
                            noEpisodes -> " No episodes yet"
                            else -> " Watch Now"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
                Box {
                    OutlinedButton(
                        onClick = { statusMenu = true },
                        modifier = Modifier.height(48.dp), shape = RoundedCornerShape(12.dp)
                    ) {
                        if (status != null) Icon(Icons.Filled.Check, null, modifier = Modifier.size(18.dp))
                        Text(status ?: "+ Watchlist")
                    }
                    DropdownMenu(expanded = statusMenu, onDismissRequest = { statusMenu = false }) {
                        listOf("Watching", "Plan to Watch", "Completed").forEach { s ->
                            DropdownMenuItem(
                                text = { Text(s) },
                                onClick = { state.setWatchStatus(anime, s); statusMenu = false },
                                trailingIcon = if (status == s) { { Icon(Icons.Filled.Check, null) } } else null
                            )
                        }
                        if (status != null) {
                            DropdownMenuItem(
                                text = { Text("Remove from My List") },
                                onClick = { state.setWatchStatus(anime, null); statusMenu = false }
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = { state.toggleFavourite(anime) },
                    modifier = Modifier.height(48.dp), shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Favourite",
                        tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                }
                OutlinedButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "Watch ${anime.title} (${anime.year}) on KaiRox — rated ${anime.rating}/10")
                        }
                        context.startActivity(Intent.createChooser(intent, "Share anime"))
                    },
                    modifier = Modifier.height(48.dp), shape = RoundedCornerShape(12.dp)
                ) { Icon(Icons.Filled.Share, "Share") }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                if (anime.synopsis.isNotBlank()) {
                    Text(anime.synopsis, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(12.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    anime.genres.forEach { g ->
                        Box(Modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { nav.switchTab(Route.Genres) }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Text(g, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                MetaRow("Type", anime.type)
                MetaRow("Status", anime.status)
                MetaRow("Release year", "${anime.year}")
                if (anime.ageRating.isNotBlank()) MetaRow("Age rating", anime.ageRating)
                if (anime.airDay != null) {
                    MetaRow("Airs", WeekDays.getOrElse(anime.airDay) { "" } + if (anime.airTime.isNotBlank()) " · ${anime.airTime}" else "")
                }
                MetaRow("Total episodes", "${if (allEpisodes.isNotEmpty()) allEpisodes.size else anime.episodes}")
                Spacer(Modifier.height(10.dp))
                Text("Rate this anime", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                RateStars(state.userRatings[animeId] ?: 0) { state.userRatings[animeId] = it }
                if ((state.userRatings[animeId] ?: 0) > 0) {
                    Text("Your rating: ${state.userRatings[animeId]}/5 (saved on this device)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        item {
            Spacer(Modifier.height(18.dp))
            SectionHeader("Episodes")
            if (!anime.type.equals("Movie", ignoreCase = true) && seasonNumbers.size > 1) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    seasonNumbers.forEach { s ->
                        Box(
                            Modifier.clip(RoundedCornerShape(18.dp))
                                .background(if (season == s) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { season = s; epPage = 1 }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text("Season $s", color = if (season == s) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            OutlinedTextField(
                epQuery, { epQuery = it; epPage = 1 },
                placeholder = { Text("Search episodes by number or title") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            )
            if (episodesLoading) {
                Text("Loading episodes…", Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(visible, key = { it.id }) { ep ->
            Row(
                Modifier.fillMaxWidth().clickable { nav.push(Route.Player(animeId, ep.id)) }
                    .padding(horizontal = 16.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.width(104.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp))) {
                    EpisodeThumb(anime, ep.thumbnailUrl, Modifier.fillMaxSize())
                    Box(Modifier.align(Alignment.Center).size(26.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("E${ep.number} · ${ep.title}", style = MaterialTheme.typography.labelLarge, maxLines = 2)
                    Text("${ep.durationMin} min", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 3.dp)) {
                        if (ep.sub) SmallBadge("SUB")
                        if (ep.dub) SmallBadge("DUB", accent = true)
                        if (ep.filler) SmallBadge("FILLER")
                    }
                }
                if (ep.streamUrl.isNotBlank()) {
                    IconButton(onClick = { state.startDownload(anime, ep) }) {
                        Icon(Icons.Filled.Download, "Download episode")
                    }
                }
            }
        }
        if (filtered.size > visible.size) {
            item {
                OutlinedButton(
                    onClick = { epPage++ },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                ) { Text("Show more episodes (${filtered.size - visible.size} remaining)") }
            }
        }
        if (!episodesLoading && filtered.isEmpty()) {
            item { Text("No episodes available yet.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        item { AniListDetailSupplement(anime.title, nav) }
        item {
            Spacer(Modifier.height(16.dp))
            AnimeRail("Related Anime", relatedRail) {
                nav.push(Route.Detail(it.id))
            }
        }
        item {
            AnimeRail("Recommended", recommendedRail) {
                nav.push(Route.Detail(it.id))
            }
        }
    }
}

@Composable
private fun MetaRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(120.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}
