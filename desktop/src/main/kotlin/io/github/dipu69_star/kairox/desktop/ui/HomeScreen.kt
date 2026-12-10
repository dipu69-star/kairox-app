package io.github.dipu69_star.kairox.desktop.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.dipu69_star.kairox.desktop.data.Anime

private data class Rail(val title: String, val items: List<Anime>)

private fun buildRails(catalog: List<Anime>): List<Rail> {
    val rails = mutableListOf<Rail>()
    val featured = catalog.filter { it.featured }
    if (featured.isNotEmpty()) rails += Rail("Featured", featured)
    val trending = catalog.filter { it.trending }
    if (trending.isNotEmpty()) rails += Rail("Trending now", trending)
    val popular = catalog.filter { it.popular }
        .ifEmpty { catalog.sortedByDescending { it.popularityScore }.take(18) }
    if (popular.isNotEmpty()) rails += Rail("Popular", popular)
    val newest = catalog.filter { it.createdAtMs > 0 }
        .sortedByDescending { it.createdAtMs }.take(18)
    if (newest.isNotEmpty()) rails += Rail("Recently added", newest)
    // Genre rails: the three biggest genres in the catalog.
    catalog.flatMap { anime -> anime.genreNames.map { genre -> genre to anime } }
        .groupBy({ it.first }, { it.second })
        .entries
        .filter { it.value.size >= 5 }
        .sortedByDescending { it.value.size }
        .take(3)
        .forEach { (genre, anime) ->
            rails += Rail(genre, anime.sortedByDescending { it.popularityScore }.take(18))
        }
    return rails
}

@Composable
fun HomeScreen(catalog: List<Anime>, onOpen: (Anime) -> Unit) {
    if (catalog.isEmpty()) {
        EmptyView("No anime in the catalog yet.")
        return
    }
    val rails = remember(catalog) { buildRails(catalog) }
    LazyColumn(contentPadding = PaddingValues(vertical = 16.dp)) {
        items(rails, key = { it.title }) { rail ->
            Column {
                Text(
                    text = rail.title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp)) {
                    items(rail.items, key = { it.id }) { anime ->
                        AnimeCard(anime = anime, onClick = { onOpen(anime) }, modifier = Modifier.width(150.dp))
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}
