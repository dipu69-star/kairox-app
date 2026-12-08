package io.github.dipu69_star.kairox

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import io.github.dipu69_star.kairox.data.update.UpdateDownloadManager
import io.github.dipu69_star.kairox.data.update.UpdatePhase
import io.github.dipu69_star.kairox.ui.AppState
import io.github.dipu69_star.kairox.ui.navigation.Navigator
import io.github.dipu69_star.kairox.ui.navigation.Route
import io.github.dipu69_star.kairox.ui.screens.BlockedScreen
import io.github.dipu69_star.kairox.ui.screens.ChatListScreen
import io.github.dipu69_star.kairox.ui.screens.ChatRoomScreen
import io.github.dipu69_star.kairox.ui.screens.CommentsScreen
import io.github.dipu69_star.kairox.ui.screens.CommunityScreen
import io.github.dipu69_star.kairox.ui.screens.CreatePostScreen
import io.github.dipu69_star.kairox.ui.screens.DetailScreen
import io.github.dipu69_star.kairox.ui.screens.DownloadsScreen
import io.github.dipu69_star.kairox.ui.screens.EditProfileScreen
import io.github.dipu69_star.kairox.ui.screens.GenresScreen
import io.github.dipu69_star.kairox.ui.screens.HomeScreen
import io.github.dipu69_star.kairox.ui.screens.LoginScreen
import io.github.dipu69_star.kairox.ui.screens.MyListScreen
import io.github.dipu69_star.kairox.ui.screens.NotificationsScreen
import io.github.dipu69_star.kairox.ui.screens.PlayerScreen
import io.github.dipu69_star.kairox.ui.screens.ProfileScreen
import io.github.dipu69_star.kairox.ui.screens.RegisterScreen
import io.github.dipu69_star.kairox.ui.screens.RoomDetailScreen
import io.github.dipu69_star.kairox.ui.screens.RoomsScreen
import io.github.dipu69_star.kairox.ui.screens.ScheduleScreen
import io.github.dipu69_star.kairox.ui.screens.SearchScreen
import io.github.dipu69_star.kairox.ui.screens.SettingsScreen
import io.github.dipu69_star.kairox.ui.screens.ShopScreen
import io.github.dipu69_star.kairox.ui.screens.SplashScreen
import io.github.dipu69_star.kairox.ui.screens.SupportScreen
import io.github.dipu69_star.kairox.ui.screens.WelcomeScreen
import io.github.dipu69_star.kairox.ui.theme.AccentPresets
import io.github.dipu69_star.kairox.ui.theme.KaiRoxTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { KaiRoxRoot() }
    }
}

private enum class Phase { SPLASH, WELCOME, LOGIN, REGISTER, MAIN }

@Composable
fun KaiRoxRoot() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("kairox", android.content.Context.MODE_PRIVATE) }
    val state = remember { AppState(context, prefs) }
    var phase by remember { mutableStateOf(Phase.SPLASH) }
    val nav = remember { Navigator() }

    KaiRoxTheme(darkTheme = state.darkTheme, accent = AccentPresets[state.accentIndex].color) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            when (phase) {
                // A persisted Firebase session goes Splash → Main directly;
                // everyone else lands on the Welcome gate (theme flow).
                Phase.SPLASH -> SplashScreen {
                    phase = if (state.isSignedIn) Phase.MAIN else Phase.WELCOME
                }
                Phase.WELCOME -> WelcomeScreen(
                    onLogin = { phase = Phase.LOGIN },
                    onRegister = { phase = Phase.REGISTER },
                    onGuest = { state.guestMode = true; phase = Phase.MAIN }
                )
                Phase.LOGIN -> LoginScreen(
                    state = state,
                    onSuccess = { phase = Phase.MAIN },
                    onRegister = { phase = Phase.REGISTER },
                    onBack = { phase = Phase.WELCOME }
                )
                Phase.REGISTER -> RegisterScreen(
                    state = state,
                    onSuccess = { phase = Phase.MAIN },
                    onLogin = { phase = Phase.LOGIN },
                    onBack = { phase = Phase.WELCOME }
                )
                Phase.MAIN -> MainShell(state, nav, onLogout = { phase = Phase.WELCOME })
            }
        }
    }
}

@Composable
private fun MainShell(state: AppState, nav: Navigator, onLogout: () -> Unit) {
    // Admin block gate: the shell (Navigator + AppState) is NOT torn down —
    // the blocked screen is rendered in place of the current route, and the
    // exact stack is restored if the block is lifted or the user signs out.
    if (state.blocked) {
        BlockedScreen(state) {
            state.signOut { state.blocked = false; onLogout() }
        }
        return
    }
    val current = nav.current
    val isTab = current in listOf(Route.Home, Route.Genres, Route.Community, Route.MyList, Route.Profile)
    val isPlayer = current is Route.Player

    BackHandler(enabled = !isPlayer && nav.stack.size > 1) { nav.pop() }

    Box(Modifier.fillMaxSize()) {
        when (val r = current) {
            Route.Home -> HomeScreen(state, nav)
            Route.Genres -> GenresScreen(state, nav)
            Route.Community -> CommunityScreen(state, nav)
            Route.MyList -> MyListScreen(state, nav)
            Route.Profile -> ProfileScreen(state, nav)
            is Route.Detail -> DetailScreen(state, nav, r.animeId)
            is Route.Player -> PlayerScreen(state, nav, r.animeId, r.episodeId)
            Route.Search -> SearchScreen(state, nav)
            Route.Schedule -> ScheduleScreen(state, nav)
            Route.Settings -> SettingsScreen(state, nav, onLogout)
            Route.EditProfile -> EditProfileScreen(state, nav)
            Route.Support -> SupportScreen(state, nav)
            Route.Downloads -> DownloadsScreen(state, nav)
            Route.Notifications -> NotificationsScreen(state, nav)
            Route.ChatList -> ChatListScreen(state, nav)
            is Route.ChatRoom -> ChatRoomScreen(state, nav, r.name)
            Route.CreatePost -> CreatePostScreen(state, nav)
            is Route.Comments -> CommentsScreen(state, nav, r.postId)
            Route.Rooms -> RoomsScreen(state, nav)
            is Route.RoomDetail -> RoomDetailScreen(state, nav, r.roomId)
            Route.Shop -> ShopScreen(state, nav)
        }
        if (isTab) {
            PillNavBar(current, Modifier.align(Alignment.BottomCenter)) { nav.switchTab(it) }
        }
        // Need Help pill: floats above the pill nav on tab screens, hidden
        // while watching or already in Support.
        if (!isPlayer && current != Route.Support) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = if (isTab) 88.dp else 20.dp)
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable { nav.push(Route.Support) },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.SupportAgent, "Need Help", tint = MaterialTheme.colorScheme.onPrimary)
            }
        }
        UpdateGate(state)
    }
}

@Composable
private fun UpdateGate(state: AppState) {
    val context = LocalContext.current
    val info = state.updateInfo
    val status by UpdateDownloadManager.status.collectAsState()
    if (info == null || state.updateDismissed) return
    val downloading = status.phase == UpdatePhase.DOWNLOADING || status.phase == UpdatePhase.PROBING
    val completed = status.phase == UpdatePhase.COMPLETED &&
        UpdateDownloadManager.completedVersionCode(context) == info.latestVersionCode
    AlertDialog(
        onDismissRequest = { if (!info.forceUpdate) state.updateDismissed = true },
        title = { Text("Update available — ${info.latestVersionName}") },
        text = {
            Column {
                if (info.updateNotes.isNotBlank()) Text(info.updateNotes)
                Spacer(Modifier.height(10.dp))
                when {
                    completed -> Text("Download complete. Tap Install to update KaiRox.")
                    downloading -> {
                        val total = status.totalBytes
                        val pct = if (total > 0) (status.downloadedBytes * 100 / total).toInt() else 0
                        LinearProgressIndicator(
                            progress = { if (total > 0) status.downloadedBytes.toFloat() / total else 0f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Downloading… $pct%", style = MaterialTheme.typography.labelSmall)
                    }
                    status.phase == UpdatePhase.PAUSED -> Text("Download paused — resume any time.")
                    status.phase == UpdatePhase.FAILED -> Text(status.errorMessage ?: "Download failed. You can retry.")
                    else -> Text("A new version of KaiRox is ready to download.")
                }
            }
        },
        confirmButton = {
            when {
                completed -> Button(onClick = {
                    val apk = UpdateDownloadManager.apkFile(context)
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
                    val intent = Intent(Intent.ACTION_VIEW)
                        .setDataAndType(uri, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                }) { Text("Install") }
                downloading -> Button(onClick = { UpdateDownloadManager.pause() }) { Text("Pause") }
                status.phase == UpdatePhase.PAUSED -> Button(onClick = { UpdateDownloadManager.resume(context) }) { Text("Resume") }
                else -> Button(onClick = { UpdateDownloadManager.start(context, info) }) { Text("Download") }
            }
        },
        dismissButton = {
            if (!info.forceUpdate) {
                TextButton(onClick = { state.updateDismissed = true }) { Text("Later") }
            }
        }
    )
}

@Composable
private fun PillNavBar(current: Route, modifier: Modifier = Modifier, onTab: (Route) -> Unit) {
    data class Tab(val route: Route, val label: String, val icon: ImageVector)
    val tabs = listOf(
        Tab(Route.Home, "Home", Icons.Filled.Home),
        Tab(Route.Genres, "Genres", Icons.Filled.GridView),
        Tab(Route.Community, "Community", Icons.Filled.Forum),
        Tab(Route.MyList, "My List", Icons.Filled.Favorite),
        Tab(Route.Profile, "Profile", Icons.Filled.Person),
    )
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .height(62.dp)
            .clip(RoundedCornerShape(31.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        tabs.forEach { tab ->
            val selected = current == tab.route
            Row(
                Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable { onTab(tab.route) }
                    .padding(horizontal = if (selected) 14.dp else 11.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    tab.icon, contentDescription = tab.label,
                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
                if (selected) {
                    Text(
                        "  " + tab.label,
                        color = MaterialTheme.colorScheme.onPrimary,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
