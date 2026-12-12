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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.dipu69_star.kairox.data.Anime
import io.github.dipu69_star.kairox.ui.AppState
import io.github.dipu69_star.kairox.ui.components.AnimeCard
import io.github.dipu69_star.kairox.ui.components.AnimeRail
import io.github.dipu69_star.kairox.ui.components.EpisodeThumb
import io.github.dipu69_star.kairox.ui.components.PosterArt
import io.github.dipu69_star.kairox.ui.components.PosterBanner
import io.github.dipu69_star.kairox.ui.components.SectionHeader
import io.github.dipu69_star.kairox.ui.components.SkeletonRow
import io.github.dipu69_star.kairox.ui.navigation.Navigator
import io.github.dipu69_star.kairox.ui.navigation.Route

@Composable
fun HomeScreen(state: AppState, nav: Navigator) {
    val catalog = state.catalog
    val loading = !state.catalogLoaded
    val open: (Anime) -> Unit = { nav.push(Route.Detail(it.id)) }
    val continueEntries = if (state.isSignedIn) state.continueWatching else state.guestContinueWatching

    // Rail lists are remembered on the catalog: they used to be filtered
    // and re-sorted inline inside each LazyColumn item, so EVERY
    // recomposition of this screen (catalog emissions, watch-status or
    // history changes, latest-episode updates) re-ran seven full sorts
    // over the whole catalog on the main thread — a steady source of
    // entry jank and scroll hitch on weak phones. Same lists, computed
    // once per catalog change.
    val popularRail = remember(catalog) {
        catalog.filter { it.popular }.ifEmpty { catalog.sortedByDescending { it.popularity } }.take(20)
    }
    val recentRail = remember(catalog) { catalog.sortedByDescending { it.createdAtSec }.take(20) }
    val updatedRail = remember(catalog) {
        catalog.filter { it.status == "Ongoing" }.sortedByDescending { it.popularity }.take(20)
    }
    val topRatedRail = remember(catalog) {
        catalog.filter { it.rating > 0 }.sortedByDescending { it.rating }.take(20)
    }
    val upcomingRail = remember(catalog) { catalog.filter { it.status == "Upcoming" }.take(12) }
    val moviesRail = remember(catalog) {
        catalog.filter { it.type.equals("Movie", ignoreCase = true) }.take(20)
    }
    val recommendedRail = remember(catalog) {
        catalog.sortedByDescending { it.rating * 10 + it.popularity }.take(20)
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Kai", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                Text("Rox", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { nav.push(Route.Search) }) { Icon(Icons.Filled.Search, "Search") }
                IconButton(onClick = { nav.push(Route.Schedule) }) { Icon(Icons.Filled.CalendarMonth, "Schedule") }
                IconButton(onClick = { nav.push(Route.Notifications) }) { Icon(Icons.Filled.Notifications, "Notifications") }
            }
        }
        if (loading) {
            items(3) { SectionHeader("Loading…"); SkeletonRow(); Spacer(Modifier.height(14.dp)) }
        } else if (catalog.isEmpty()) {
            item {
                Column(Modifier.padding(24.dp)) {
                    Text("No Published Anime Yet", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Titles and episodes published in the KaiRox Admin Dashboard will appear here automatically.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            item { FeaturedCarousel(catalog, onOpen = open) }
            if (continueEntries.isNotEmpty()) {
                item {
                    SectionHeader("Continue Watching")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(continueEntries, key = { it.animeId + it.episodeId }) { entry ->
                            val anime = state.animeById(entry.animeId)
                            if (anime != null) {
                                Column(
                                    Modifier.width(210.dp)
                                        .clickable { nav.push(Route.Player(entry.animeId, entry.episodeId)) }
                                ) {
                                    Box(
                                        Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp))
                                    ) {
                                        PosterArt(anime, Modifier.fillMaxSize(), showTitle = false)
                                        Box(
                                            Modifier.align(Alignment.Center).size(42.dp).clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.5f)),
                                            contentAlignment = Alignment.Center
                                        ) { Icon(Icons.Filled.PlayArrow, null, tint = Color.White) }
                                        LinearProgressIndicator(
                                            progress = { entry.progress },
                                            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                                            color = MaterialTheme.colorScheme.primary,
                                            trackColor = Color.White.copy(alpha = 0.25f)
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(anime.title, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                    Text("Episode ${entry.episode} · ${(entry.progress * 100).toInt()}% watched",
                                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }
            }
            item { TrendingRail(catalog, onOpen = open) }
            item { AniListTrendingRail(nav) }
            item { FreeToWatchRail(nav) }
            item { AnimeRail("Most Popular", popularRail, open) }
            item { AnimeRail("Recently Added", recentRail, open) }
            item { AnimeRail("Recently Updated", updatedRail, open) }
            item { AnimeRail("Top Rated", topRatedRail, open) }
            item { AnimeRail("Upcoming", upcomingRail, open) }
            item { AnimeRail("Movies", moviesRail, open) }
            item { AnimeRail("Recommended For You", recommendedRail, open) }
            item { LatestEpisodesRail(state, nav) }
        }
    }
}

@Composable
private fun FeaturedCarousel(catalog: List<Anime>, onOpen: (Anime) -> Unit) {
    val featured = remember(catalog) {
        catalog.filter { it.featured }.ifEmpty { catalog.sortedByDescending { it.rating }.take(5) }.take(5)
    }
    if (featured.isEmpty()) return
    val pager = rememberPagerState(pageCount = { featured.size })
    Column {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth()) { page ->
            val anime = featured[page]
            Box(
                Modifier.fillMaxWidth().aspectRatio(16f / 10f)
                    .clickable { onOpen(anime) }
            ) {
                PosterBanner(anime, Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f)))))
                Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                    Text("FEATURED", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text(anime.title, color = Color.White, style = MaterialTheme.typography.headlineMedium, maxLines = 2)
                    Text(anime.genres.joinToString(" · ") + "  ·  ★ ${anime.rating}",
                        color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center) {
            featured.indices.forEach { i ->
                Box(
                    Modifier.padding(horizontal = 3.dp).size(if (pager.currentPage == i) 8.dp else 6.dp).clip(CircleShape)
                        .background(if (pager.currentPage == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                )
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun TrendingRail(catalog: List<Anime>, onOpen: (Anime) -> Unit) {
    val trending = remember(catalog) {
        catalog.filter { it.trending }.ifEmpty { catalog.sortedByDescending { it.popularity } }.take(6)
    }
    if (trending.isEmpty()) return
    SectionHeader("Trending Now")
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(trending.withIndex().toList(), key = { it.value.id }) { (idx, anime) ->
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "${idx + 1}",
                    fontSize = 54.sp, fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                    modifier = Modifier.padding(end = 2.dp)
                )
                AnimeCard(anime, onClick = { onOpen(anime) }, width = 104)
            }
        }
    }
    Spacer(Modifier.height(14.dp))
}

@Composable
private fun LatestEpisodesRail(state: AppState, nav: Navigator) {
    val latest = state.latestEpisodeDocs
    if (latest.isEmpty()) return
    SectionHeader("Latest Episodes")
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(latest, key = { it.id }) { ep ->
            val anime = state.animeById(ep.animeId)
            Column(Modifier.width(170.dp).clickable { nav.push(Route.Player(ep.animeId, ep.id)) }) {
                Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp))) {
                    EpisodeThumb(anime, ep.thumbnailUrl, Modifier.fillMaxSize())
                    Box(Modifier.align(Alignment.BottomStart).padding(6.dp).clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                        Text("EP ${ep.episodeNumber}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(ep.animeTitle.ifBlank { anime?.title ?: "Anime" }, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                Text("Episode ${ep.episodeNumber} · ${ep.title}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
fun GenresScreen(state: AppState, nav: Navigator) {
    var selected by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    val genres = remember(state.genreNames, state.catalog) {
        state.genreNames.ifEmpty { state.catalog.flatMap { it.genres }.distinct().sorted() }
    }
    Column(Modifier.fillMaxSize()) {
        Text("Genres", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                GenreChip("All", selected == null) { selected = null }
            }
            items(genres) { g -> GenreChip(g, selected == g) { selected = if (selected == g) null else g } }
        }
        Spacer(Modifier.height(12.dp))
        val filtered = remember(selected, state.catalog) {
            if (selected == null) state.catalog else state.catalog.filter { selected in it.genres }
        }
        if (!state.catalogLoaded) {
            SkeletonRow()
        } else if (filtered.isEmpty()) {
            Text("No titles in this genre yet.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(110.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                gridItems(filtered, key = { it.id }) { anime ->
                    AnimeCard(anime, onClick = { nav.push(Route.Detail(anime.id)) }, width = 160)
                }
            }
        }
    }
}

@Composable
private fun GenreChip(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(20.dp))
            .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(label, color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelLarge)
    }
}
