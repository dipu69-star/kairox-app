package io.github.dipu69_star.kairox.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.dipu69_star.kairox.desktop.data.Anime
import io.github.dipu69_star.kairox.desktop.data.CatalogRepository
import io.github.dipu69_star.kairox.desktop.data.Episode
import io.github.dipu69_star.kairox.desktop.data.Season

private sealed interface DetailsState {
    data object Loading : DetailsState
    data class Ready(val seasons: List<Season>, val episodes: List<Episode>) : DetailsState
    data class Failed(val message: String) : DetailsState
}

@Composable
fun DetailsScreen(
    anime: Anime,
    repository: CatalogRepository,
    onBack: () -> Unit,
    onPlay: (Episode) -> Unit
) {
    var state by remember(anime.id) { mutableStateOf<DetailsState>(DetailsState.Loading) }
    var reloadKey by remember(anime.id) { mutableStateOf(0) }
    var selectedSeason by remember(anime.id) { mutableStateOf<Long?>(null) }

    LaunchedEffect(anime.id, reloadKey) {
        state = DetailsState.Loading
        state = runCatching {
            val seasons = repository.loadSeasons(anime.id)
            val episodes = repository.loadEpisodes(anime.id)
            DetailsState.Ready(seasons, episodes)
        }.getOrElse { e -> DetailsState.Failed(e.message ?: "Could not load this title.") }
        val ready = state as? DetailsState.Ready
        if (ready != null && selectedSeason == null) {
            selectedSeason = ready.seasons.firstOrNull()?.seasonNumber
                ?: ready.episodes.firstOrNull()?.seasonNumber
        }
    }

    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = anime.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        when (val s = state) {
            DetailsState.Loading -> LoadingView("Loading episodes…")
            is DetailsState.Failed -> ErrorView(
                message = s.message,
                onRetry = { reloadKey++ },
                onBack = onBack
            )
            is DetailsState.Ready -> DetailsContent(
                anime = anime,
                seasons = s.seasons,
                episodes = s.episodes,
                selectedSeason = selectedSeason,
                onSelectSeason = { selectedSeason = it },
                onPlay = onPlay
            )
        }
    }
}

@Composable
private fun DetailsContent(
    anime: Anime,
    seasons: List<Season>,
    episodes: List<Episode>,
    selectedSeason: Long?,
    onSelectSeason: (Long) -> Unit,
    onPlay: (Episode) -> Unit
) {
    // Season picker source: season docs when they exist, otherwise the
    // season numbers the episodes themselves carry.
    val seasonNumbers = remember(seasons, episodes) {
        if (seasons.isNotEmpty()) seasons.map { it.seasonNumber }.distinct().sorted()
        else episodes.map { it.seasonNumber }.distinct().sorted()
    }
    val activeSeason = selectedSeason?.takeIf { it in seasonNumbers } ?: seasonNumbers.firstOrNull()
    val seasonEpisodes = remember(episodes, activeSeason) {
        episodes.filter { it.seasonNumber == activeSeason }
    }

    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            if (anime.bannerUrl.isNotBlank()) {
                RemoteImage(
                    url = anime.bannerUrl,
                    modifier = Modifier.fillMaxWidth().height(240.dp),
                    corner = 0.dp
                )
            }
        }
        item {
            Row(modifier = Modifier.padding(20.dp)) {
                RemoteImage(
                    url = anime.posterUrl,
                    modifier = Modifier.width(150.dp).height(225.dp)
                )
                Spacer(Modifier.width(20.dp))
                Column {
                    Text(anime.title, style = MaterialTheme.typography.headlineSmall)
                    if (anime.alternateTitle.isNotBlank()) {
                        Text(
                            anime.alternateTitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    val meta = listOfNotNull(
                        anime.releaseYear.takeIf { it > 0 }?.toString(),
                        anime.type.takeIf { it.isNotBlank() },
                        anime.status.takeIf { it.isNotBlank() }?.replaceFirstChar { it.uppercase() },
                        anime.ageRating.takeIf { it.isNotBlank() },
                        anime.rating.takeIf { it > 0 }?.let { "★ " + String.format("%.1f", it) },
                        anime.episodeCount.takeIf { it > 0 }?.let { "$it episodes" }
                    ).joinToString("  •  ")
                    if (meta.isNotBlank()) {
                        Text(meta, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (anime.genreNames.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(anime.genreNames) { genre -> LabelChip(genre) }
                        }
                    }
                    if (anime.synopsis.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            anime.synopsis,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (episodes.isEmpty()) {
            item { EmptyView("No episodes yet for this title.") }
        } else {
            if (seasonNumbers.size > 1 || seasons.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                        Text("Season", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(seasonNumbers) { number ->
                                val doc = seasons.firstOrNull { it.seasonNumber == number }
                                val label = doc?.title?.takeIf { it.isNotBlank() } ?: "Season $number"
                                val selected = number == activeSeason
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primary
                                            else InkPanel2
                                        )
                                        .clickable { onSelectSeason(number) }
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
            items(seasonEpisodes, key = { it.id }) { episode ->
                EpisodeRow(episode = episode, onClick = { onPlay(episode) })
            }
        }
    }
}

@Composable
private fun EpisodeRow(episode: Episode, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        color = InkPanel
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(InkPanel2),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = episode.episodeNumber.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    color = SkyBlue
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = episode.title.ifBlank { "Episode ${episode.episodeNumber}" },
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val badges = mutableListOf<String>()
                if (episode.audioType.isNotBlank()) badges += episode.audioType.uppercase()
                if (episode.audioLanguages.isNotEmpty()) {
                    badges += episode.audioLanguages.joinToString("/") { it.uppercase() }
                }
                if (episode.subtitleType.isNotBlank() && episode.subtitleType != "none") {
                    badges += "Sub: ${episode.subtitleType}"
                }
                if (episode.durationSeconds > 0) {
                    badges += "${episode.durationSeconds / 60} min"
                }
                if (badges.isNotEmpty()) {
                    Text(
                        text = badges.joinToString("  •  "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = "Play",
                tint = SkyBlue,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}
