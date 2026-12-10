package io.github.dipu69_star.kairox.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.dipu69_star.kairox.desktop.data.Anime

@Composable
fun LibraryScreen(catalog: List<Anime>, onOpen: (Anime) -> Unit) {
    if (catalog.isEmpty()) {
        EmptyView("No anime in the catalog yet.")
        return
    }
    Column {
        Text(
            text = "Library — ${catalog.size} titles",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp)
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 156.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(catalog, key = { it.id }) { anime ->
                AnimeCard(anime = anime, onClick = { onOpen(anime) })
            }
        }
    }
}
