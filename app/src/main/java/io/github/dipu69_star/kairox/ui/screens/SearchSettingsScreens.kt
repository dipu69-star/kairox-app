package io.github.dipu69_star.kairox.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.dipu69_star.kairox.BuildConfig
import io.github.dipu69_star.kairox.data.SearchMatcher
import io.github.dipu69_star.kairox.ui.AppState
import io.github.dipu69_star.kairox.ui.components.AnimeCard
import io.github.dipu69_star.kairox.ui.navigation.Navigator
import io.github.dipu69_star.kairox.ui.navigation.Route
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(state: AppState, nav: Navigator) {
    var query by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf<String?>(null) }
    var yearF by remember { mutableStateOf<String?>(null) }
    var statusF by remember { mutableStateOf<String?>(null) }
    var typeF by remember { mutableStateOf<String?>(null) }
    var sort by remember { mutableStateOf("Rating") }

    val catalog = state.catalog
    val genreOptions = remember(catalog, state.genreNames) {
        state.genreNames.ifEmpty { catalog.flatMap { it.genres }.distinct().sorted() }.take(10)
    }
    val yearOptions = remember(catalog) {
        catalog.map { it.year }.filter { it > 0 }.distinct().sortedDescending().take(10).map { it.toString() }
    }
    // Remembered on their actual inputs: the filter + sort used to run
    // again on EVERY recomposition of this screen — each keystroke, but
    // also every unrelated state change (search-history writes, catalog
    // emissions) — over the full 1,600+ title catalog. Same matcher,
    // same ordering, computed once per input change.
    val results = remember(catalog, query, genre, yearF, statusF, typeF, sort) {
        catalog.filter { a ->
            (query.isBlank() || SearchMatcher.matches(query, a.title, a.jpTitle)) &&
                (genre == null || genre in a.genres) &&
                (yearF == null || a.year.toString() == yearF) &&
                (statusF == null || a.status == statusF) &&
                (typeF == null || a.type.equals(typeF, ignoreCase = true))
        }.let { list ->
            when (sort) {
                "Rating" -> list.sortedByDescending { it.rating }
                "Newest" -> list.sortedByDescending { it.year }
                "A–Z" -> list.sortedBy { it.title }
                else -> list
            }
        }
    }
    val suggestions = remember(catalog, query) {
        if (query.isBlank()) catalog.sortedByDescending { it.rating }.take(5)
        else catalog.filter { SearchMatcher.matches(query, it.title, it.jpTitle) }.take(5)
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { nav.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            OutlinedTextField(
                query, { query = it },
                placeholder = { Text("Search anime, e.g. Frieren") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        if (query.isBlank() && state.searchHistory.isNotEmpty()) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Recent searches", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = { state.clearSearchHistory() }) { Text("Clear") }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.searchHistory.toList()) { h ->
                        Box(Modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { query = h }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Text(h, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        if (query.isNotBlank()) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text("Suggestions", style = MaterialTheme.typography.labelLarge)
                suggestions.forEach { a ->
                    Text(a.title, style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.fillMaxWidth().clickable {
                            state.addSearch(a.title)
                            nav.push(Route.Detail(a.id))
                        }.padding(vertical = 6.dp))
                }
                Spacer(Modifier.height(4.dp))
            }
        }
        FilterRow("Genre", listOf("All") + genreOptions, genre ?: "All") { genre = if (it == "All") null else it }
        FilterRow("Year", listOf("All") + yearOptions, yearF ?: "All") { yearF = if (it == "All") null else it }
        FilterRow("Status", listOf("All", "Ongoing", "Completed", "Upcoming"), statusF ?: "All") { statusF = if (it == "All") null else it }
        FilterRow("Type", listOf("All", "TV", "Movie"), typeF ?: "All") { typeF = if (it == "All") null else it }
        FilterRow("Sort", listOf("Rating", "Newest", "A–Z"), sort) { sort = it }
        Spacer(Modifier.height(8.dp))
        AniListSearchResults(query, nav)
        Text("${results.size} results", style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(110.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            gridItems(results, key = { it.id }) { anime ->
                AnimeCard(anime, onClick = {
                    if (query.isNotBlank()) state.addSearch(query)
                    nav.push(Route.Detail(anime.id))
                }, width = 160)
            }
        }
    }
}

@Composable
private fun FilterRow(label: String, options: List<String>, selected: String, onPick: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 16.dp, end = 8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(end = 16.dp)) {
            items(options) { o ->
                Box(
                    Modifier.clip(RoundedCornerShape(16.dp))
                        .background(if (selected == o) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onPick(o) }.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(o, style = MaterialTheme.typography.labelLarge,
                        color = if (selected == o) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
    Spacer(Modifier.height(6.dp))
}

@Composable
fun SettingsScreen(state: AppState, nav: Navigator, onLogout: () -> Unit) {
    var langMenu by remember { mutableStateOf(false) }
    var qualityMenu by remember { mutableStateOf(false) }
    var subtitleMenu by remember { mutableStateOf(false) }
    var updateMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val localPrefs by state.prefsStore.preferencesFlow.collectAsState(initial = null)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { nav.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                Text("Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }
        item { SettingsHeader("Appearance") }
        item {
            SwitchRow("Dark theme", "Dark-first design; light theme included", state.darkTheme) { state.setDark(it) }
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Text("Accent colour", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(io.github.dipu69_star.kairox.ui.theme.AccentPresets.withIndex().toList(), key = { it.index }) { (i, preset) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.padding(2.dp).clip(RoundedCornerShape(20.dp))
                                    .background(preset.color)
                                    .clickable { state.setAccent(i) }
                                    .padding(horizontal = 18.dp, vertical = 10.dp)
                            ) {
                                Text(if (state.accentIndex == i) "✓" else " ", color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Bold)
                            }
                            Text(preset.name, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        item { SettingsHeader("Language") }
        item {
            Box(Modifier.padding(horizontal = 16.dp)) {
                Row(
                    Modifier.fillMaxWidth().clickable { langMenu = true }.padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("App language", style = MaterialTheme.typography.labelLarge)
                        Text(state.language, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("Change", color = MaterialTheme.colorScheme.primary)
                }
                DropdownMenu(expanded = langMenu, onDismissRequest = { langMenu = false }) {
                    listOf("English", "Bengali", "Hindi", "Japanese", "Spanish").forEach { l ->
                        DropdownMenuItem(text = { Text(l) }, onClick = {
                            state.updateLanguage(l)
                            langMenu = false
                        })
                    }
                }
            }
        }
        item { SettingsHeader("Player") }
        item {
            SwitchRow("Autoplay next episode", "Countdown then play the next episode", state.autoplayNext) {
                state.autoplayNext = it; state.persistFlag("autoplay", it)
                scope.launch { state.prefsStore.setAutoPlayNext(it) }
            }
            SwitchRow("Auto skip intro", "Skip intro automatically when timestamps exist", state.skipIntroAuto) {
                state.skipIntroAuto = it; state.persistFlag("skipIntro", it)
            }
            Box(Modifier.padding(horizontal = 16.dp)) {
                Row(
                    Modifier.fillMaxWidth().clickable { qualityMenu = true }.padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Preferred video quality", style = MaterialTheme.typography.labelLarge)
                        Text(localPrefs?.preferredQuality ?: "Auto", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("Change", color = MaterialTheme.colorScheme.primary)
                }
                DropdownMenu(expanded = qualityMenu, onDismissRequest = { qualityMenu = false }) {
                    listOf("Auto", "1080p", "720p", "480p", "360p").forEach { q ->
                        DropdownMenuItem(text = { Text(q) }, onClick = {
                            scope.launch { state.prefsStore.setPreferredQuality(q) }
                            qualityMenu = false
                        })
                    }
                }
            }
            Box(Modifier.padding(horizontal = 16.dp)) {
                Row(
                    Modifier.fillMaxWidth().clickable { subtitleMenu = true }.padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Preferred subtitle language", style = MaterialTheme.typography.labelLarge)
                        Text(localPrefs?.preferredSubtitleLang ?: "off", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("Change", color = MaterialTheme.colorScheme.primary)
                }
                DropdownMenu(expanded = subtitleMenu, onDismissRequest = { subtitleMenu = false }) {
                    listOf("off" to "Off", "en" to "English", "hi" to "Hindi", "ja" to "Japanese").forEach { (code, label) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = {
                            scope.launch { state.prefsStore.setPreferredSubtitleLang(code) }
                            subtitleMenu = false
                        })
                    }
                }
            }
        }
        item { SettingsHeader("Downloads") }
        item {
            SwitchRow("Wi-Fi only", "Download episodes only on Wi-Fi", state.downloadWifiOnly) {
                state.downloadWifiOnly = it; state.persistFlag("dlWifi", it)
            }
            TextButton(onClick = { nav.push(Route.Downloads) }) { Text("Open Downloads") }
        }
        item { SettingsHeader("Notifications") }
        item {
            SwitchRow("New episode alerts", "When a followed anime gets a new episode", state.notifEpisodes) {
                state.notifEpisodes = it; state.persistFlag("notifEp", it)
            }
            SwitchRow("Community notifications", "Likes, comments and votes on your posts", state.notifCommunity) {
                state.notifCommunity = it; state.persistFlag("notifCom", it)
            }
        }
        item { SettingsHeader("Privacy & Account") }
        item {
            SwitchRow("Private profile", "Only signed-in users can see your shelves and posts", state.profilePrivate) {
                state.profilePrivate = it; state.persistFlag("priv", it)
            }
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Text("Account", style = MaterialTheme.typography.labelLarge)
                Text(
                    if (state.isSignedIn) "${state.userName} · ${state.firebaseUser?.email ?: ""}" else "Browsing as guest",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (state.isSignedIn) {
                    TextButton(onClick = { nav.push(Route.EditProfile) }) { Text("Edit profile") }
                }
            }
        }
        item { SettingsHeader("About") }
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Text("KaiRox", style = MaterialTheme.typography.labelLarge)
                Text(
                    "Version ${BuildConfig.VERSION_NAME}. Stream anime from the KaiRox catalog with Continue Watching, downloads, community posts, watch-together rooms and a points shop — all synced to your account.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = {
                    updateMessage = "Checking…"
                    state.checkUpdate { available ->
                        updateMessage = if (available) "An update is available — see the prompt."
                            else "KaiRox is up to date."
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("Check for updates") }
                if (updateMessage != null) {
                    Text(updateMessage!!, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp))
                }
                Spacer(Modifier.height(16.dp))
                if (state.isSignedIn) {
                    OutlinedButton(onClick = { state.signOut(onLogout) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Log Out")
                    }
                } else {
                    Button(onClick = onLogout, modifier = Modifier.fillMaxWidth()) {
                        Text("Sign In")
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsHeader(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
