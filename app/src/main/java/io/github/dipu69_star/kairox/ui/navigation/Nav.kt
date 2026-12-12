package io.github.dipu69_star.kairox.ui.navigation

import androidx.compose.runtime.mutableStateListOf

/**
 * Theme navigation: a simple back-stack held by the shell. IDs are Firestore
 * document IDs (String) — the catalog has no numeric ids.
 */
sealed class Route {
    data object Home : Route()
    data object Genres : Route()
    data object Community : Route()
    data object MyList : Route()
    data object Profile : Route()
    data class Detail(val animeId: String) : Route()
    data class Player(val animeId: String, val episodeId: String) : Route()
    data object Search : Route()
    data object Schedule : Route()
    data object Settings : Route()
    data object EditProfile : Route()
    data object Downloads : Route()
    data object Notifications : Route()
    data object ChatList : Route()
    data class ChatRoom(val name: String) : Route()
    data object CreatePost : Route()
    data class Comments(val postId: String) : Route()
    data object Rooms : Route()
    data class RoomDetail(val roomId: String) : Route()
    data object Shop : Route()
    data class AniListDetail(val anilistId: Int) : Route()
    data class ArchivePlayer(val identifier: String, val title: String) : Route()
    data class StreamPlayer(val streamUrl: String, val title: String) : Route()
    data class YouTubePlayer(val videoId: String, val title: String) : Route()
}

val TabRoutes = listOf(Route.Home, Route.Genres, Route.Community, Route.MyList, Route.Profile)

class Navigator(start: Route = Route.Home) {
    val stack = mutableStateListOf(start)
    val current: Route get() = stack.last()
    fun push(r: Route) { stack.add(r) }
    fun pop(): Boolean = if (stack.size > 1) { stack.removeAt(stack.lastIndex); true } else false
    fun switchTab(r: Route) {
        // Tabs reset the stack to that tab (AniFam-style shell behaviour).
        stack.clear(); stack.add(r)
    }
    fun replaceTop(r: Route) { stack[stack.lastIndex] = r }
}
