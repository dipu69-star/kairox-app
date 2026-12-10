package io.github.dipu69_star.kairox.desktop.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.dipu69_star.kairox.desktop.data.Anime
import io.github.dipu69_star.kairox.desktop.data.AuthRepository
import io.github.dipu69_star.kairox.desktop.data.CatalogRepository
import io.github.dipu69_star.kairox.desktop.data.Episode
import io.github.dipu69_star.kairox.desktop.data.LoadState

sealed interface Screen {
    data object Home : Screen
    data object Library : Screen
    data object Search : Screen
    data object Auth : Screen
    data class Details(val animeId: String) : Screen
    data class Player(val anime: Anime, val episode: Episode) : Screen
}

@Composable
fun App(
    auth: AuthRepository,
    catalogRepository: CatalogRepository,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit
) {
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var detailsReturn by remember { mutableStateOf<Screen>(Screen.Home) }
    var catalogState by remember { mutableStateOf<LoadState>(LoadState.Loading) }
    var catalogReload by remember { mutableStateOf(0) }
    // AuthRepository holds plain vars, not Compose state — bump this to
    // re-render the account area after sign-in / sign-out.
    var authVersion by remember { mutableStateOf(0) }

    LaunchedEffect(catalogReload) {
        catalogState = LoadState.Loading
        catalogState = runCatching { catalogRepository.loadPublishedAnime() }
            .fold(
                onSuccess = { LoadState.Success(it) },
                onFailure = { LoadState.Error(it.message ?: "Could not load the catalog.") }
            )
    }

    val catalog = (catalogState as? LoadState.Success)?.items

    fun openDetails(anime: Anime) {
        detailsReturn = when (val s = screen) {
            Screen.Library, Screen.Search -> s
            else -> Screen.Home
        }
        screen = Screen.Details(anime.id)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (!isFullscreen) {
            TopBar(
                screen = screen,
                auth = auth,
                authVersion = authVersion,
                onNavigate = { screen = it },
                onSignOut = {
                    auth.signOut()
                    authVersion++
                }
            )
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (val s = screen) {
                Screen.Home, Screen.Library, Screen.Search -> when (val cs = catalogState) {
                    LoadState.Loading -> LoadingView("Loading the catalog…")
                    is LoadState.Error -> ErrorView(cs.message, onRetry = { catalogReload++ })
                    is LoadState.Success -> when (s) {
                        Screen.Home -> HomeScreen(cs.items, onOpen = { openDetails(it) })
                        Screen.Library -> LibraryScreen(cs.items, onOpen = { openDetails(it) })
                        else -> SearchScreen(cs.items, onOpen = { openDetails(it) })
                    }
                }

                Screen.Auth -> AuthScreen(
                    auth = auth,
                    onSignedIn = {
                        authVersion++
                        screen = Screen.Home
                    },
                    onContinueAsGuest = { screen = Screen.Home }
                )

                is Screen.Details -> {
                    val anime = catalog?.firstOrNull { it.id == s.animeId }
                    when {
                        catalogState is LoadState.Loading -> LoadingView("Loading the catalog…")
                        anime == null -> ErrorView(
                            message = "This title could not be found in the catalog.",
                            onBack = { screen = detailsReturn }
                        )
                        else -> DetailsScreen(
                            anime = anime,
                            repository = catalogRepository,
                            onBack = { screen = detailsReturn },
                            onPlay = { episode -> screen = Screen.Player(anime, episode) }
                        )
                    }
                }

                is Screen.Player -> PlayerScreen(
                    anime = s.anime,
                    episode = s.episode,
                    onBack = { screen = Screen.Details(s.anime.id) },
                    isFullscreen = isFullscreen,
                    onToggleFullscreen = onToggleFullscreen
                )
            }
        }
    }
}

@Composable
private fun TopBar(
    screen: Screen,
    auth: AuthRepository,
    authVersion: Int,
    onNavigate: (Screen) -> Unit,
    onSignOut: () -> Unit
) {
    // Read session after authVersion so sign-in/out re-renders this bar.
    val session = remember(authVersion) { auth.session }
    Surface(color = InkPanel) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = "KaiRox",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = SkyBlue
            )
            Spacer(Modifier.width(24.dp))
            NavButton("Home", screen == Screen.Home || screen is Screen.Details || screen is Screen.Player) {
                onNavigate(Screen.Home)
            }
            NavButton("Library", screen == Screen.Library) { onNavigate(Screen.Library) }
            NavButton("Search", screen == Screen.Search) { onNavigate(Screen.Search) }
            Spacer(Modifier.weight(1f))
            if (session != null) {
                Text(
                    text = session.email,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onSignOut) { Text("Sign out") }
            } else {
                Text(
                    text = "Guest mode",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(8.dp))
                Button(onClick = { onNavigate(Screen.Auth) }) { Text("Sign in") }
            }
        }
    }
}

@Composable
private fun NavButton(label: String, selected: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) SkyBlue else MaterialTheme.colorScheme.onSurface
        )
    }
}
