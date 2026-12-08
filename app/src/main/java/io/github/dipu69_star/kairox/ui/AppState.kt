package io.github.dipu69_star.kairox.ui

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.credentials.CredentialManager
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import io.github.dipu69_star.kairox.BuildConfig
import io.github.dipu69_star.kairox.R
import io.github.dipu69_star.kairox.data.AppNotification
import io.github.dipu69_star.kairox.data.ChatMsg
import io.github.dipu69_star.kairox.data.Post
import io.github.dipu69_star.kairox.data.Room
import io.github.dipu69_star.kairox.data.ShopItem
import io.github.dipu69_star.kairox.data.relTime
import io.github.dipu69_star.kairox.data.toUiAnime
import io.github.dipu69_star.kairox.data.toUiEpisode
import io.github.dipu69_star.kairox.data.toUiNotification
import io.github.dipu69_star.kairox.data.toUiPost
import io.github.dipu69_star.kairox.data.local.UserPreferencesDataStore
import io.github.dipu69_star.kairox.data.model.AppUpdateInfo
import io.github.dipu69_star.kairox.data.model.EpisodeComment
import io.github.dipu69_star.kairox.data.model.PointsWallet
import io.github.dipu69_star.kairox.data.model.PostComment
import io.github.dipu69_star.kairox.data.model.SHOP_ITEMS
import io.github.dipu69_star.kairox.data.model.ShopItemDef
import io.github.dipu69_star.kairox.data.model.SubtitleTrack
import io.github.dipu69_star.kairox.data.model.SupportMessage
import io.github.dipu69_star.kairox.data.model.SupportSenders
import io.github.dipu69_star.kairox.data.model.SupportTicket
import io.github.dipu69_star.kairox.data.model.TierRow
import io.github.dipu69_star.kairox.data.model.UserProfile
import io.github.dipu69_star.kairox.data.model.VideoAsset
import io.github.dipu69_star.kairox.data.model.WatchHistoryEntry
import io.github.dipu69_star.kairox.data.model.WatchlistStatus
import io.github.dipu69_star.kairox.data.model.WatchRoom
import io.github.dipu69_star.kairox.data.offline.DownloadMeta
import io.github.dipu69_star.kairox.data.offline.DownloadUtil
import io.github.dipu69_star.kairox.data.remote.BlockCheck
import io.github.dipu69_star.kairox.data.remote.CatalogRepository
import io.github.dipu69_star.kairox.data.remote.CommunityRepository
import io.github.dipu69_star.kairox.data.remote.GeminiSupportBrain
import io.github.dipu69_star.kairox.data.remote.InstallHeartbeat
import io.github.dipu69_star.kairox.data.remote.NotificationRepository
import io.github.dipu69_star.kairox.data.remote.SocialRepository
import io.github.dipu69_star.kairox.data.remote.SupportRepository
import io.github.dipu69_star.kairox.data.remote.SupportTranscriptLine
import io.github.dipu69_star.kairox.data.remote.UserDataRepository
import io.github.dipu69_star.kairox.data.remote.authStateFlow
import io.github.dipu69_star.kairox.data.remote.onGoogleSignInClicked
import io.github.dipu69_star.kairox.data.remote.registerWithEmail
import io.github.dipu69_star.kairox.data.remote.sendPasswordResetEmail
import io.github.dipu69_star.kairox.data.remote.signInWithEmail
import io.github.dipu69_star.kairox.data.remote.signOut
import io.github.dipu69_star.kairox.ui.support.KaiSupportBot
import io.github.dipu69_star.kairox.ui.support.SupportAction
import io.github.dipu69_star.kairox.ui.support.SupportChatTurn
import io.github.dipu69_star.kairox.ui.support.SupportLang
import io.github.dipu69_star.kairox.ui.support.SupportStrings
import io.github.dipu69_star.kairox.ui.support.detectSupportLang
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import io.github.dipu69_star.kairox.data.Anime as UiAnime
import io.github.dipu69_star.kairox.data.Episode as UiEpisode
import io.github.dipu69_star.kairox.data.model.Anime as FsAnime
import io.github.dipu69_star.kairox.data.model.Episode as FsEpisode
import io.github.dipu69_star.kairox.data.model.RoomMember as FsRoomMember
import io.github.dipu69_star.kairox.data.model.RoomMessage as FsRoomMessage
import io.github.dipu69_star.kairox.data.model.Season as FsSeason

data class ContinueEntry(val animeId: String, val episodeId: String, val episode: Int, val progress: Float)

/** Assembled playback for one episode, mirroring the old PlayerViewModel. */
data class PlaybackData(
    val anime: FsAnime,
    val episode: FsEpisode,
    val siblings: List<FsEpisode>,
    val previous: FsEpisode?,
    val next: FsEpisode?,
    val streamUrl: String,
    val assets: List<VideoAsset>,
    val subtitles: List<SubtitleTrack>,
    val resumeMs: Long,
    val preferredQuality: String,
    val preferredSubtitleLang: String,
    val autoPlayNext: Boolean,
)

data class SupportMsg(
    val id: Long,
    val fromUser: Boolean,
    val text: String,
    val actions: List<SupportAction> = emptyList(),
    val askFeedback: Boolean = false,
    val feedback: Int = 0, // 0 none, 1 solved, 2 not solved
)

/**
 * The app-state holder (theme pattern): ONE object owns auth state, the
 * catalog, the user library, community/social data, wallet, support and the
 * update check, and exposes them as Compose snapshot state. The navigation
 * shell is never recreated when auth changes — sign-in/out only mutates the
 * fields here, and the Profile tab simply reflects them.
 */
class AppState(context: Context, private val prefs: SharedPreferences) {

    val appContext: Context = context.applicationContext
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val credentialManager = CredentialManager.create(appContext)

    val db: FirebaseFirestore =
        FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    val catalogRepo = CatalogRepository(db)
    val userRepo = UserDataRepository(db)
    val communityRepo = CommunityRepository(db)
    val socialRepo = SocialRepository(db)
    val notifRepo = NotificationRepository(db)
    val supportRepo = SupportRepository(db)
    val prefsStore = UserPreferencesDataStore(appContext)

    // ---- settings (theme pattern: SharedPreferences-backed) ----
    var darkTheme by mutableStateOf(prefs.getBoolean("dark", true))
        private set
    var accentIndex by mutableStateOf(prefs.getInt("accentIdx", 0))
        private set
    var language by mutableStateOf(prefs.getString("lang", "English") ?: "English")
        private set
    var autoplayNext by mutableStateOf(prefs.getBoolean("autoplay", true))
    var skipIntroAuto by mutableStateOf(prefs.getBoolean("skipIntro", false))
    var notifEpisodes by mutableStateOf(prefs.getBoolean("notifEp", true))
    var notifCommunity by mutableStateOf(prefs.getBoolean("notifCom", true))
    var downloadWifiOnly by mutableStateOf(prefs.getBoolean("dlWifi", true))
    var profilePrivate by mutableStateOf(prefs.getBoolean("priv", false))

    fun setDark(v: Boolean) {
        darkTheme = v; prefs.edit().putBoolean("dark", v).apply()
        scope.launch { prefsStore.setThemeMode(if (v) io.github.dipu69_star.kairox.data.model.ThemeMode.DARK else io.github.dipu69_star.kairox.data.model.ThemeMode.LIGHT) }
        syncPreferencesToProfile()
    }
    fun updateLanguage(v: String) { language = v; prefs.edit().putString("lang", v).apply() }
    fun setAccent(i: Int) { accentIndex = i; prefs.edit().putInt("accentIdx", i).apply() }
    fun persistFlag(key: String, v: Boolean) { prefs.edit().putBoolean(key, v).apply() }

    // ---- auth ----
    var firebaseUser by mutableStateOf(Firebase.auth.currentUser)
        private set
    var guestMode by mutableStateOf(false)
    var profile by mutableStateOf<UserProfile?>(null)
        private set
    var isAdmin by mutableStateOf(false)
        private set
    var blocked by mutableStateOf(false)
    var authBusy by mutableStateOf(false)
    var authError by mutableStateOf<String?>(null)
    var authNotice by mutableStateOf<String?>(null)

    val isSignedIn: Boolean get() = firebaseUser != null
    val uid: String get() = firebaseUser?.uid ?: ""
    val userName: String
        get() = profile?.displayName?.takeIf { it.isNotBlank() }
            ?: firebaseUser?.displayName?.takeIf { it.isNotBlank() }
            ?: firebaseUser?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: if (guestMode) "Guest" else "Anime Fan"
    val userHandle: String
        get() = firebaseUser?.email?.let { "@" + it.substringBefore("@") }
            ?: if (guestMode) "@guest" else "@anime_fan"
    val userPhotoData: String get() = profile?.photoData ?: ""
    val userPhotoUrl: String get() = profile?.photoUrl?.ifBlank { firebaseUser?.photoUrl?.toString() ?: "" } ?: ""

    private var userJobs = mutableListOf<Job>()

    fun signInEmail(email: String, password: String, onSuccess: () -> Unit) {
        authBusy = true; authError = null
        signInWithEmail(email, password, scope,
            onAuthSuccess = { authBusy = false; onSuccess() },
            onAuthError = { authBusy = false; authError = it })
    }

    fun register(name: String, email: String, password: String, onSuccess: () -> Unit) {
        authBusy = true; authError = null
        registerWithEmail(name, email, password, scope,
            onAuthSuccess = { authBusy = false; onSuccess() },
            onAuthError = { authBusy = false; authError = it })
    }

    fun signInGoogle(activityContext: Context, onSuccess: () -> Unit) {
        authBusy = true; authError = null
        onGoogleSignInClicked(activityContext, credentialManager,
            onAuthSuccess = { authBusy = false; onSuccess() },
            onAuthError = { authBusy = false; authError = it },
            scope = scope,
            onAuthCancelled = { authBusy = false })
    }

    fun resetPassword(email: String) {
        if (!email.contains("@")) { authError = "Enter your email first, then tap Forgot password."; return }
        sendPasswordResetEmail(email, scope) { authNotice = it }
    }

    fun signOut(onDone: () -> Unit) {
        signOut(credentialManager, scope) { guestMode = false; onDone() }
    }

    private fun startUserCollectors(userId: String) {
        userJobs.forEach { it.cancel() }; userJobs.clear()
        userJobs += scope.launch {
            userRepo.observeUserProfile(userId).catch { emit(null) }.collect { profile = it }
        }
        userJobs += scope.launch {
            userRepo.observeWatchlist(userId).catch { emit(emptyList()) }.collect { entries ->
                watchStatus.clear()
                entries.forEach { watchStatus[it.animeId] = WatchlistStatus.fromSerialized(it.status).label }
            }
        }
        userJobs += scope.launch {
            userRepo.observeFavorites(userId).catch { emit(emptyList()) }.collect { entries ->
                favourites.clear(); favourites.addAll(entries.map { it.animeId })
            }
        }
        userJobs += scope.launch {
            userRepo.observeWatchHistory(userId).catch { emit(emptyList()) }.collect { entries ->
                history = entries
            }
        }
        userJobs += scope.launch {
            socialRepo.observeWallet(userId).collect { wallet = it }
        }
        userJobs += scope.launch {
            notifRepo.observeNotifications(userId).collect { list ->
                notificationsRaw = list
                notifications.clear(); notifications.addAll(list.map { it.toUiNotification() })
            }
        }
        userJobs += scope.launch {
            supportRepo.observeUserTickets(userId).catch { emit(emptyList()) }.collect { tickets = it }
        }
    }

    private fun stopUserCollectors() {
        userJobs.forEach { it.cancel() }; userJobs.clear()
        profile = null; wallet = PointsWallet(); notifications.clear(); tickets = emptyList()
        // Guests keep their on-device library (DataStore shelves + local favourites).
        scope.launch { loadGuestLibrary() }
    }

    private suspend fun loadGuestLibrary() {
        val local = prefsStore.preferencesFlow.firstOrNull() ?: return
        watchStatus.clear()
        local.localShelves.forEach { entry ->
            watchStatus[entry.animeId] = WatchlistStatus.fromSerialized(entry.status).label
        }
        favourites.clear()
        favourites.addAll(prefs.getStringSet("favIds", emptySet()) ?: emptySet())
    }

    private fun syncPreferencesToProfile() {
        val userId = uid; if (userId.isBlank()) return
        scope.launch {
            val local = prefsStore.preferencesFlow.firstOrNull()
            userRepo.syncUserPreferences(
                userId,
                local?.preferredQuality ?: "Auto",
                local?.preferredSubtitleLang ?: "off",
                local?.autoPlayNext ?: true,
                if (darkTheme) "dark" else "light"
            )
        }
    }

    // ---- catalog ----
    var catalog by mutableStateOf<List<UiAnime>>(emptyList())
        private set
    var catalogDocs by mutableStateOf<List<FsAnime>>(emptyList())
        private set
    var catalogLoaded by mutableStateOf(false)
        private set
    var genreNames by mutableStateOf<List<String>>(emptyList())
        private set
    var latestEpisodeDocs by mutableStateOf<List<FsEpisode>>(emptyList())
        private set

    fun animeById(id: String): UiAnime? = catalog.firstOrNull { it.id == id }
    fun animeDoc(id: String): FsAnime? = catalogDocs.firstOrNull { it.id == id }

    // ---- library ----
    /** animeId -> Watching / Plan to Watch / Completed (backend labels). */
    val watchStatus = mutableStateMapOf<String, String>()
    /** Personal star ratings are kept on-device (the catalog score is the
     *  displayed rating — same behaviour as the previous app). */
    val userRatings = mutableStateMapOf<String, Int>()
    val favourites = mutableStateListOf<String>()
    var history by mutableStateOf<List<WatchHistoryEntry>>(emptyList())
        private set

    val continueWatching: List<ContinueEntry>
        get() = history.filter { !it.completed && it.durationMs > 0 && it.positionMs > 0 }
            .map {
                ContinueEntry(
                    it.animeId, it.episodeId, it.episodeNumber.toInt(),
                    (it.positionMs.toFloat() / it.durationMs).coerceIn(0f, 1f)
                )
            }

    /** Guest continue-watching lives in the local resume store. */
    val guestContinueWatching: List<ContinueEntry>
        get() = guestContinue.map { ContinueEntry(it.animeId, it.episodeId, it.episode, it.progress) }
    private val guestContinue = mutableStateListOf<ContinueEntry>()

    fun setWatchStatus(anime: UiAnime, label: String?) {
        val userId = uid
        if (userId.isBlank()) {
            // Guest: on-device shelf via DataStore.
            scope.launch {
                if (label == null) {
                    prefsStore.removeLocalShelf(anime.id)
                    watchStatus.remove(anime.id)
                } else {
                    val serialized = WatchlistStatus.entries.firstOrNull { it.label == label }?.serialized ?: "watching"
                    prefsStore.setLocalShelf(anime.id, serialized, anime.title, anime.posterUrl)
                    watchStatus[anime.id] = label
                }
            }
            return
        }
        val doc = animeDoc(anime.id) ?: return
        scope.launch {
            if (label == null) userRepo.removeFromWatchlist(userId, anime.id)
            else {
                val status = WatchlistStatus.entries.firstOrNull { it.label == label } ?: WatchlistStatus.WATCHING
                userRepo.setWatchlistStatus(userId, doc, status)
            }
        }
    }

    fun toggleFavourite(anime: UiAnime) {
        val userId = uid
        val isFav = favourites.contains(anime.id)
        if (userId.isBlank()) {
            if (isFav) favourites.remove(anime.id) else favourites.add(anime.id)
            prefs.edit().putStringSet("favIds", favourites.toSet()).apply()
            return
        }
        val doc = animeDoc(anime.id) ?: return
        scope.launch { userRepo.toggleFavorite(userId, doc, isFav) }
    }

    // ---- playback resume (local mirror for guests + instant player start) ----
    private val resumeMs = mutableStateMapOf<String, Long>()
    private fun resumeKey(animeId: String, episodeId: String) = "${animeId}_$episodeId"
    fun loadLocalResume(animeId: String, episodeId: String): Long =
        resumeMs[resumeKey(animeId, episodeId)]
            ?: prefs.getLong("resume_" + resumeKey(animeId, episodeId), 0L)

    fun saveResume(animeId: String, episodeId: String, episodeNumber: Int, posMs: Long, durationMs: Long) {
        resumeMs[resumeKey(animeId, episodeId)] = posMs
        prefs.edit().putLong("resume_" + resumeKey(animeId, episodeId), posMs).apply()
        if (uid.isBlank() && durationMs > 0) {
            val frac = (posMs.toFloat() / durationMs).coerceIn(0f, 1f)
            val entry = ContinueEntry(animeId, episodeId, episodeNumber, frac)
            val idx = guestContinue.indexOfFirst { it.animeId == animeId }
            if (idx >= 0) guestContinue[idx] = entry else guestContinue.add(0, entry)
            if (frac >= 0.92f) guestContinue.removeAll { it.animeId == animeId }
        }
    }

    // ---- episodes cache (Detail + Player) ----
    val seasonsCache = mutableStateMapOf<String, List<FsSeason>>()
    val episodesCache = mutableStateMapOf<String, List<FsEpisode>>()
    val episodesLoadingFor = mutableStateListOf<String>()

    fun ensureEpisodes(animeId: String) {
        if (episodesCache.containsKey(animeId) || episodesLoadingFor.contains(animeId)) return
        episodesLoadingFor.add(animeId)
        scope.launch {
            try {
                val seasons = catalogRepo.observeSeasonsForAnime(animeId).firstOrNull().orEmpty()
                seasonsCache[animeId] = seasons
                val all = mutableListOf<FsEpisode>()
                var last: com.google.firebase.firestore.DocumentSnapshot? = null
                repeat(10) {
                    val page = catalogRepo.loadEpisodesPageForAnime(animeId, null, 100L, last)
                        .getOrNull() ?: return@repeat
                    all.addAll(page.items)
                    last = page.lastSnapshot
                    if (!page.hasMore) return@repeat
                }
                episodesCache[animeId] = all.sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
            } catch (e: Exception) {
                episodesCache[animeId] = emptyList()
            } finally {
                episodesLoadingFor.remove(animeId)
            }
        }
    }

    fun uiEpisodes(animeId: String): List<UiEpisode> =
        episodesCache[animeId]?.map { it.toUiEpisode() } ?: emptyList()

    fun episodeDoc(animeId: String, episodeId: String): FsEpisode? =
        episodesCache[animeId]?.firstOrNull { it.id == episodeId }

    // ---- playback assembly ----
    var playback by mutableStateOf<PlaybackData?>(null)
        private set
    var playbackError by mutableStateOf<String?>(null)
        private set
    private var playbackJob: Job? = null

    fun openPlayback(animeId: String, episodeId: String) {
        playbackJob?.cancel()
        playback = null; playbackError = null
        openEpisodeComments(episodeId)
        playbackJob = scope.launch {
            val local = prefsStore.preferencesFlow.firstOrNull()
            val anime = catalogRepo.observeAnimeById(animeId).catch { emit(null) }.firstOrNull()
            val episodeResult = catalogRepo.getEpisodeById(episodeId)
            val episode = episodeResult.getOrNull()
            if (anime == null || episode == null) {
                playbackError = episodeResult.exceptionOrNull()?.localizedMessage
                    ?: "Episode could not be loaded."
                return@launch
            }
            val assets = catalogRepo.getVideoAssetsForEpisode(episodeId).getOrDefault(emptyList())
            val subtitles = catalogRepo.getSubtitlesForEpisode(episodeId).getOrDefault(emptyList())
            val siblings = catalogRepo.loadEpisodesPageForAnime(
                animeId, episode.seasonId.takeIf { it.isNotBlank() }, 100L
            ).getOrNull()?.items.orEmpty()
                .sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
            if (siblings.isNotEmpty()) episodesCache[animeId] = siblings
            val idx = siblings.indexOfFirst { it.id == episodeId }
            val resume = when {
                uid.isNotBlank() -> userRepo.getWatchProgressForEpisode(uid, episodeId)
                else -> loadLocalResume(animeId, episodeId)
            }
            val bestAssetUrl = assets.firstOrNull {
                it.qualityLabel.equals(local?.preferredQuality, ignoreCase = true)
            }?.bestUrl ?: assets.firstOrNull()?.bestUrl ?: ""
            val streamUrl = episode.bestStreamUrl.ifBlank { bestAssetUrl }
            if (streamUrl.isBlank()) {
                playbackError = "No playable stream URL found for this episode."
                playback = PlaybackData(anime, episode, siblings, null, null, "", assets, subtitles,
                    resume, local?.preferredQuality ?: "Auto", local?.preferredSubtitleLang ?: "off",
                    local?.autoPlayNext ?: true)
                return@launch
            }
            playback = PlaybackData(
                anime = anime,
                episode = episode,
                siblings = siblings,
                previous = if (idx > 0) siblings[idx - 1] else null,
                next = if (idx in 0 until siblings.lastIndex) siblings[idx + 1] else null,
                streamUrl = streamUrl,
                assets = assets,
                subtitles = subtitles,
                resumeMs = if ((episode.durationSeconds * 1000) > 0 &&
                    resume >= (episode.durationSeconds * 1000) * 92 / 100) 0L else resume,
                preferredQuality = local?.preferredQuality ?: "Auto",
                preferredSubtitleLang = local?.preferredSubtitleLang ?: "off",
                autoPlayNext = local?.autoPlayNext ?: true,
            )
        }
    }

    fun savePlaybackProgress(positionMs: Long, durationMs: Long) {
        val data = playback ?: return
        saveResume(data.anime.id, data.episode.id, data.episode.episodeNumber.toInt(), positionMs, durationMs)
        val userId = uid
        if (userId.isBlank()) return
        if (durationMs <= 0L && positionMs <= 0L) return
        scope.launch {
            userRepo.upsertWatchProgress(userId, data.anime, data.episode, positionMs, durationMs)
        }
    }

    // ---- downloads ----
    fun startDownload(anime: UiAnime, episode: UiEpisode) {
        if (episode.streamUrl.isBlank()) return
        val meta = DownloadMeta(
            episodeId = episode.id,
            animeId = anime.id,
            animeTitle = anime.title,
            episodeNumber = episode.number.toLong(),
            episodeTitle = episode.title,
            posterUrl = anime.posterUrl,
            thumbnailUrl = episode.thumbnailUrl,
            streamUrl = episode.streamUrl,
        )
        DownloadUtil.startDownload(appContext, meta)
    }

    // ---- community ----
    var posts by mutableStateOf<List<Post>>(emptyList())
        private set
    var userVotes by mutableStateOf<Map<String, Long>>(emptyMap())
        private set
    var userPollVotes by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    private var votesJob: Job? = null

    fun votePost(post: Post, direction: Int) {
        val userId = uid; if (userId.isBlank()) return
        val current = userVotes[post.id] ?: 0L
        val dir = if (current == direction.toLong()) 0 else direction
        scope.launch {
            communityRepo.castVote(post.id, userId, dir)
            if (dir == 1) {
                notifRepo.createNotification(post.authorId, userId, userName, "post_upvote", post.id,
                    preview = post.title.ifBlank { post.text.take(80) })
            }
        }
    }

    fun votePoll(post: Post, optionIndex: Int) {
        val userId = uid; if (userId.isBlank()) return
        scope.launch {
            communityRepo.castBuilderVote(
                post.id, userId, optionIndex.toString(),
                (0..3).associate { it.toString() to "pollCount$it" }
            )
            notifRepo.createNotification(post.authorId, userId, userName, "poll_vote", post.id,
                preview = post.title.ifBlank { post.text.take(80) })
        }
    }

    fun voteMatchup(post: Post, choice: String) {
        val userId = uid; if (userId.isBlank()) return
        scope.launch {
            communityRepo.castBuilderVote(
                post.id, userId, choice,
                mapOf("a" to "votesA", "b" to "votesB")
            )
            notifRepo.createNotification(post.authorId, userId, userName, "poll_vote", post.id,
                preview = post.title.ifBlank { post.text.take(80) })
        }
    }

    fun createPost(
        type: String,
        title: String,
        body: String,
        anime: FsAnime?,
        pollOptions: List<String> = emptyList(),
        matchupA: FsAnime? = null,
        matchupB: FsAnime? = null,
        tierRows: List<TierRow> = emptyList(),
        onDone: (Boolean) -> Unit,
    ) {
        val userId = uid
        if (userId.isBlank()) { onDone(false); return }
        scope.launch {
            val result = communityRepo.createPost(userId, type, title, body, anime, pollOptions, matchupA, matchupB, tierRows)
            onDone(result.isSuccess)
        }
    }

    fun deletePost(post: Post) {
        scope.launch { communityRepo.deletePost(post.id) }
    }

    fun setPostPinned(post: Post, pinned: Boolean) {
        scope.launch { communityRepo.setPinned(post.id, pinned) }
    }

    fun reportPost(post: Post) {
        val userId = uid
        scope.launch {
            runCatching {
                db.collection("reports").add(
                    mapOf(
                        "postId" to post.id,
                        "reporterId" to userId,
                        "reason" to "Reported from the app",
                        "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                    )
                )
            }
        }
    }

    // Post comments (Comments screen)
    var postComments by mutableStateOf<List<PostComment>>(emptyList())
        private set
    var likedCommentIds by mutableStateOf<Set<String>>(emptySet())
        private set
    private var commentsJob: Job? = null
    private var likedJob: Job? = null
    private var currentPostId: String = ""

    fun openPostComments(postId: String) {
        currentPostId = postId
        commentsJob?.cancel(); likedJob?.cancel()
        postComments = emptyList(); likedCommentIds = emptySet()
        commentsJob = scope.launch {
            communityRepo.observeComments(postId).catch { emit(emptyList()) }.collect { postComments = it }
        }
        likedJob = scope.launch {
            @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
            androidx.compose.runtime.snapshotFlow { postComments.map { it.id } }
                .distinctUntilChanged()
                .flatMapLatest { ids -> communityRepo.observeLikedComments(postId, uid, ids) }
                .catch { emit(emptySet()) }
                .collect { likedCommentIds = it }
        }
    }

    fun addComment(body: String, parentId: String? = null) {
        val userId = uid; if (userId.isBlank() || currentPostId.isBlank()) return
        val postId = currentPostId
        scope.launch {
            val result = communityRepo.addComment(postId, userId, body, parentId)
            if (result.isSuccess) {
                val post = posts.firstOrNull { it.id == postId }
                if (parentId == null) {
                    post?.let {
                        notifRepo.createNotification(it.authorId, userId, userName, "post_comment", postId,
                            preview = body.take(80))
                    }
                } else {
                    val parent = postComments.firstOrNull { it.id == parentId }
                    parent?.let {
                        notifRepo.createNotification(it.authorId, userId, userName, "comment_reply", postId,
                            commentId = parentId, preview = body.take(80))
                    }
                }
            }
        }
    }

    fun toggleCommentLike(comment: PostComment) {
        val userId = uid; if (userId.isBlank() || currentPostId.isBlank()) return
        scope.launch {
            val liked = communityRepo.toggleCommentLike(currentPostId, comment.id, userId)
            if (liked.getOrDefault(false)) {
                notifRepo.createNotification(comment.authorId, userId, userName, "comment_like",
                    currentPostId, commentId = comment.id, preview = comment.body.take(80))
            }
        }
    }

    fun deleteComment(comment: PostComment) {
        if (currentPostId.isBlank()) return
        scope.launch { communityRepo.deleteComment(currentPostId, comment.id) }
    }

    // Episode comments (Player screen)
    var episodeComments by mutableStateOf<List<EpisodeComment>>(emptyList())
        private set
    var likedEpisodeCommentIds by mutableStateOf<Set<String>>(emptySet())
        private set
    private var epCommentsJob: Job? = null
    private var epLikedJob: Job? = null
    private var currentEpisodeId: String = ""

    fun openEpisodeComments(episodeId: String) {
        if (episodeId.isBlank()) return
        currentEpisodeId = episodeId
        epCommentsJob?.cancel(); epLikedJob?.cancel()
        episodeComments = emptyList(); likedEpisodeCommentIds = emptySet()
        epCommentsJob = scope.launch {
            communityRepo.observeEpisodeComments(episodeId).catch { emit(emptyList()) }
                .collect { episodeComments = it }
        }
        epLikedJob = scope.launch {
            @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
            androidx.compose.runtime.snapshotFlow { episodeComments.map { it.id } }
                .distinctUntilChanged()
                .flatMapLatest { ids -> communityRepo.observeLikedEpisodeComments(episodeId, uid, ids) }
                .catch { emit(emptySet()) }
                .collect { likedEpisodeCommentIds = it }
        }
    }

    fun addEpisodeComment(body: String) {
        val userId = uid; if (userId.isBlank() || currentEpisodeId.isBlank()) return
        scope.launch { communityRepo.addEpisodeComment(currentEpisodeId, userId, body) }
    }

    fun toggleEpisodeCommentLike(comment: EpisodeComment) {
        val userId = uid; if (userId.isBlank() || currentEpisodeId.isBlank()) return
        scope.launch { communityRepo.toggleEpisodeCommentLike(currentEpisodeId, comment.id, userId) }
    }

    fun deleteEpisodeComment(comment: EpisodeComment) {
        if (currentEpisodeId.isBlank()) return
        scope.launch { communityRepo.deleteEpisodeComment(currentEpisodeId, comment.id) }
    }

    // ---- community chat ----
    var chatMessages by mutableStateOf<List<ChatMsg>>(emptyList())
        private set
    private var chatRaw: List<io.github.dipu69_star.kairox.data.model.ChatMessage> = emptyList()

    private fun refreshChatMapping() {
        val myId = uid
        chatMessages = chatRaw.map { msg ->
            ChatMsg(
                id = msg.id,
                author = msg.authorName.ifBlank { "Anime Fan" },
                authorId = msg.authorId,
                text = msg.text,
                time = relTime(msg.createdAt),
                mine = myId.isNotBlank() && msg.authorId == myId,
                gif = msg.gif,
                replyTo = msg.replyToText.ifBlank { null },
            )
        }
    }

    fun sendChat(text: String, gif: Boolean = false, replyTo: String = "") {
        val userId = uid; if (userId.isBlank()) return
        scope.launch { socialRepo.sendChatMessage(userId, text, gif, replyTo) }
    }

    // ---- watch together ----
    var rooms by mutableStateOf<List<Room>>(emptyList())
        private set
    var roomDetail by mutableStateOf<WatchRoom?>(null)
        private set
    var roomMessages by mutableStateOf<List<FsRoomMessage>>(emptyList())
        private set
    var roomMembers by mutableStateOf<List<FsRoomMember>>(emptyList())
        private set
    private var roomJobs = mutableListOf<Job>()
    private var currentRoomId: String = ""

    fun openRoom(roomId: String) {
        currentRoomId = roomId
        roomJobs.forEach { it.cancel() }; roomJobs.clear()
        roomDetail = null; roomMessages = emptyList(); roomMembers = emptyList()
        roomJobs += scope.launch {
            socialRepo.observeRoom(roomId).collect { roomDetail = it }
        }
        roomJobs += scope.launch {
            socialRepo.observeRoomMessages(roomId).collect { roomMessages = it }
        }
        roomJobs += scope.launch {
            socialRepo.observeRoomMembers(roomId).collect { roomMembers = it }
        }
        if (uid.isNotBlank()) {
            roomJobs += scope.launch {
                while (true) {
                    socialRepo.heartbeat(roomId, uid)
                    delay(25_000)
                }
            }
        }
    }

    fun closeRoom() {
        roomJobs.forEach { it.cancel() }; roomJobs.clear()
        currentRoomId = ""
    }

    fun createRoom(name: String, isPrivate: Boolean, anime: FsAnime, episode: FsEpisode?, onDone: (String?) -> Unit) {
        val userId = uid
        if (userId.isBlank()) { onDone(null); return }
        scope.launch {
            val result = socialRepo.createRoom(userId, name, isPrivate, anime, episode)
            onDone(result.getOrNull())
        }
    }

    fun joinRoomByCode(code: String, onDone: (WatchRoom?) -> Unit) {
        scope.launch {
            val result = socialRepo.findRoomByCode(code.trim().uppercase())
            onDone(result.getOrNull())
        }
    }

    fun sendRoomMessage(text: String) {
        val userId = uid; if (userId.isBlank() || currentRoomId.isBlank()) return
        scope.launch { socialRepo.sendRoomMessage(currentRoomId, userId, text) }
    }

    fun setRoomPlayback(isPlaying: Boolean, positionMs: Long) {
        if (currentRoomId.isBlank()) return
        scope.launch { socialRepo.updateRoomPlayback(currentRoomId, isPlaying, positionMs) }
    }

    fun setRoomEpisode(episode: FsEpisode) {
        if (currentRoomId.isBlank()) return
        scope.launch { socialRepo.setRoomEpisode(currentRoomId, episode) }
    }

    // ---- rewards & shop ----
    var wallet by mutableStateOf(PointsWallet())
        private set
    val points: Int get() = wallet.points.toInt()
    val ownedItems: List<String> get() = wallet.inventory
    val level: Int get() = wallet.level
    val shopItems: List<ShopItem> = SHOP_ITEMS.map {
        ShopItem(it.id, it.name, it.kind, it.price.toInt(), it.hueA, it.hueB)
    }
    private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val dailyClaimed: Boolean get() = wallet.lastDailyClaim == todayKey()

    fun claimDaily(onDone: (Long) -> Unit = {}) {
        val userId = uid; if (userId.isBlank()) { onDone(0L); return }
        scope.launch { onDone(socialRepo.claimDailyReward(userId).getOrDefault(0L)) }
    }

    fun buy(item: ShopItem, onDone: (Boolean, String) -> Unit) {
        val userId = uid
        if (userId.isBlank()) { onDone(false, "Sign in to use the shop."); return }
        val def = SHOP_ITEMS.firstOrNull { it.id == item.id } ?: return
        scope.launch {
            val result = socialRepo.buyItem(userId, def)
            onDone(result.isSuccess, result.exceptionOrNull()?.message ?: "")
        }
    }

    // ---- notifications ----
    val notifications = mutableStateListOf<AppNotification>()
    private var notificationsRaw: List<io.github.dipu69_star.kairox.data.model.AppNotification> = emptyList()

    fun markNotificationsRead() {
        val userId = uid; if (userId.isBlank()) return
        scope.launch { notifRepo.markAllRead(userId, notificationsRaw) }
    }

    // ---- search ----
    val searchHistory = mutableStateListOf<String>()
    fun addSearch(query: String) {
        val q = query.trim(); if (q.isBlank()) return
        searchHistory.remove(q); searchHistory.add(0, q)
        scope.launch { prefsStore.addRecentSearch(q) }
    }
    fun clearSearchHistory() {
        searchHistory.clear()
        scope.launch { prefsStore.clearRecentSearches() }
    }

    // ---- support (Need Help: Kai bot + tickets) ----
    val supportChat = mutableStateListOf<SupportMsg>()
    var supportLang by mutableStateOf(SupportLang.EN)
        private set
    var supportShowTicket by mutableStateOf(false)
    var supportBusy by mutableStateOf(false)
        private set
    var tickets by mutableStateOf<List<SupportTicket>>(emptyList())
        private set
    var openTicketId by mutableStateOf<String?>(null)
        private set
    var ticketMessages by mutableStateOf<List<SupportMessage>>(emptyList())
        private set
    private var ticketJob: Job? = null
    private var guestTicketsJob: Job? = null
    private var nextSupportId = 1L

    private fun addSupportMsg(fromUser: Boolean, text: String, actions: List<SupportAction> = emptyList(), askFeedback: Boolean = false) {
        supportChat.add(SupportMsg(nextSupportId++, fromUser, text, actions, askFeedback))
    }

    fun startSupportIfNeeded() {
        if (supportChat.isNotEmpty()) return
        addSupportMsg(false, KaiSupportBot.greeting(if (isSignedIn) userName else null, supportLang))
        if (uid.isBlank()) loadGuestTickets()
    }

    fun onSupportTopic(topicId: String) {
        val topic = KaiSupportBot.topicById(topicId) ?: return
        addSupportMsg(true, topic.chipLabel)
        addSupportMsg(false, topic.answer(supportLang), topic.actions, askFeedback = true)
    }

    fun sendSupportText(raw: String) {
        val text = raw.trim(); if (text.isBlank() || supportBusy) return
        if (detectSupportLang(text) == SupportLang.BN) supportLang = SupportLang.BN
        addSupportMsg(true, text)
        val topic = KaiSupportBot.route(text)
        if (topic != null) {
            addSupportMsg(false, topic.answer(supportLang), topic.actions, askFeedback = true)
            return
        }
        supportBusy = true
        scope.launch {
            var answered: String? = null
            runCatching {
                val config = supportRepo.getSupportAiConfig()
                if (config?.isUsable == true) {
                    val history = supportChat.takeLast(10).map {
                        SupportChatTurn(if (it.fromUser) SupportSenders.USER else SupportSenders.BOT, it.text)
                    }
                    answered = GeminiSupportBrain(config.apiKey, config.model).answer(text, history, supportLang)
                }
            }
            supportBusy = false
            if (!answered.isNullOrBlank()) {
                addSupportMsg(false, answered!!, askFeedback = true)
            } else {
                addSupportMsg(false, KaiSupportBot.fallbackAnswer(supportLang),
                    actions = listOf(SupportAction.CONTACT_SUPPORT))
            }
        }
    }

    fun onSupportFeedback(msgId: Long, solved: Boolean) {
        val idx = supportChat.indexOfFirst { it.id == msgId }
        if (idx >= 0) supportChat[idx] = supportChat[idx].copy(feedback = if (solved) 1 else 2, askFeedback = false)
        if (solved) {
            addSupportMsg(false, SupportStrings.solvedThanks(supportLang))
        } else {
            addSupportMsg(false, SupportStrings.notSolvedIntro(supportLang))
            supportShowTicket = true
        }
    }

    fun runSupportAction(action: SupportAction, openSettings: () -> Unit) {
        when (action) {
            SupportAction.OPEN_SETTINGS -> openSettings()
            SupportAction.CONTACT_SUPPORT, SupportAction.REPORT_BROKEN_EPISODE -> supportShowTicket = true
            SupportAction.CLEAR_CACHE -> scope.launch {
                val result = withContext(Dispatchers.IO) {
                    val dir = appContext.cacheDir
                    val size = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                    dir.listFiles()?.forEach { it.deleteRecursively() }
                    size
                }
                addSupportMsg(false, if (result > 0) {
                    SupportStrings.cacheCleared("%.1f MB".format(result / 1_000_000.0), supportLang)
                } else SupportStrings.cacheAlreadyClean(supportLang))
            }
            SupportAction.CHECK_UPDATE -> {
                checkUpdate { available ->
                    addSupportMsg(false, when {
                        available -> SupportStrings.updateAvailable(updateInfo?.latestVersionName ?: "", supportLang)
                        updateInfo == null && lastUpdateCheckFailed -> SupportStrings.updateCheckFailed(supportLang)
                        else -> SupportStrings.upToDate(BuildConfig.VERSION_NAME, supportLang)
                    })
                }
            }
            SupportAction.TEST_CONNECTION -> scope.launch {
                val result = supportRepo.testConnection()
                addSupportMsg(false, result.fold(
                    onSuccess = { SupportStrings.connectionPassed(it, supportLang) },
                    onFailure = { SupportStrings.connectionFailed(supportLang) }
                ))
            }
        }
    }

    fun submitTicket(summary: String, details: String, onDone: (Boolean) -> Unit) {
        scope.launch {
            val diagnostics = mapOf(
                "appVersion" to "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                "androidVersion" to Build.VERSION.RELEASE,
                "device" to "${Build.MANUFACTURER} ${Build.MODEL}",
                "account" to (firebaseUser?.email ?: "guest"),
            )
            val transcript = supportChat.map {
                SupportTranscriptLine(
                    if (it.fromUser) SupportSenders.USER else SupportSenders.BOT,
                    it.text,
                    if (it.fromUser) userName else "Kai"
                )
            }
            val guest = uid.isBlank()
            var token = ""
            if (guest) {
                token = prefsStore.guestSupportToken() ?: java.util.UUID.randomUUID().toString()
                    .also { prefsStore.setGuestSupportToken(it) }
            }
            val result = supportRepo.createTicket(
                userId = if (guest) "guest" else uid,
                userEmail = firebaseUser?.email ?: "",
                displayName = if (guest) "" else userName,
                guestName = if (guest) userName else "",
                guestToken = token,
                summary = summary,
                details = details,
                diagnostics = diagnostics,
                transcript = transcript,
            )
            if (result.isSuccess) {
                supportShowTicket = false
                addSupportMsg(false, SupportStrings.ticketCreated(supportLang))
                if (guest) {
                    result.getOrNull()?.let { prefsStore.addGuestTicketId(it) }
                    loadGuestTickets()
                }
            }
            onDone(result.isSuccess)
        }
    }

    private fun loadGuestTickets() {
        guestTicketsJob?.cancel()
        guestTicketsJob = scope.launch {
            val ids = prefsStore.guestTicketIds()
            if (ids.isEmpty()) { tickets = emptyList(); return@launch }
            supportRepo.observeGuestTickets(ids).catch { emit(emptyList()) }.collect { tickets = it }
        }
    }

    fun openTicket(ticketId: String) {
        openTicketId = ticketId
        ticketJob?.cancel()
        ticketMessages = emptyList()
        ticketJob = scope.launch {
            supportRepo.observeMessages(ticketId).catch { emit(emptyList()) }.collect { ticketMessages = it }
        }
    }

    fun closeTicket() {
        openTicketId = null
        ticketJob?.cancel()
    }

    fun postTicketMessage(text: String) {
        val ticketId = openTicketId ?: return
        scope.launch { supportRepo.postMessage(ticketId, SupportSenders.USER, text, userName) }
    }

    // ---- in-app update ----
    var updateInfo by mutableStateOf<AppUpdateInfo?>(null)
        private set
    var updateDismissed by mutableStateOf(false)
    private var lastUpdateCheckFailed = false

    fun checkUpdate(onResult: ((Boolean) -> Unit)? = null) {
        scope.launch {
            val info = catalogRepo.getAppUpdateInfo().getOrNull()
            lastUpdateCheckFailed = info == null
            val available = info != null && info.latestVersionCode > BuildConfig.VERSION_CODE
            if (available) updateInfo = info
            onResult?.invoke(available)
        }
    }

    // ---- profile edits ----
    fun updateProfilePhotoData(photoData: String?) {
        val userId = uid; if (userId.isBlank()) return
        scope.launch { userRepo.updateProfilePhoto(userId, photoData) }
    }

    fun saveProfileDetails(
        displayName: String, bio: String, photoUrl: String, bannerUrl: String,
        accentKey: String, photoData: String, bannerData: String,
        onDone: (Boolean) -> Unit,
    ) {
        val userId = uid
        if (userId.isBlank()) { onDone(false); return }
        scope.launch {
            val result = userRepo.updateProfileDetails(
                userId, displayName, bio, photoUrl, bannerUrl, accentKey, photoData, bannerData
            )
            onDone(result.isSuccess)
        }
    }

    init {
        InstallHeartbeat.record(appContext, prefsStore)
        scope.launch { loadGuestLibrary() }
        scope.launch {
            prefsStore.preferencesFlow.firstOrNull()?.recentSearches?.let { saved ->
                if (searchHistory.isEmpty()) searchHistory.addAll(saved)
            }
        }
        scope.launch {
            catalogRepo.observePublishedAnime(150).catch { emit(emptyList()) }.collect { docs ->
                catalogDocs = docs
                catalog = docs.map { it.toUiAnime() }
                catalogLoaded = true
            }
        }
        scope.launch {
            catalogRepo.observeGenres().catch { emit(emptyList()) }.collect { genres ->
                if (genres.isNotEmpty()) genreNames = genres.map { it.name }
            }
        }
        scope.launch {
            catalogRepo.observeLatestEpisodes(24).catch { emit(emptyList()) }.collect { latestEpisodeDocs = it }
        }
        scope.launch {
            communityRepo.observePosts().catch { emit(emptyList()) }.collect { docs ->
                posts = docs.map { it.toUiPost() }
                refreshVotesCollectors()
            }
        }
        scope.launch {
            socialRepo.observeChatMessages().collect { messages ->
                chatRaw = messages
                refreshChatMapping()
            }
        }
        scope.launch {
            socialRepo.observeRooms().collect { docs ->
                rooms = docs.map { room ->
                    Room(
                        id = room.id, name = room.name, animeId = room.animeId,
                        animeTitle = room.animeTitle, posterUrl = room.posterUrl,
                        members = 0, isPrivate = room.isPrivate, host = room.hostName,
                        hostId = room.hostId, code = room.code, episodeId = room.episodeId,
                        episodeNumber = room.episodeNumber.toInt(), isPlaying = room.isPlaying,
                    )
                }
            }
        }
        scope.launch {
            Firebase.auth.authStateFlow().collect { user ->
                firebaseUser = user
                if (user != null) {
                    guestMode = false
                    userRepo.ensureUserProfile(user)
                    startUserCollectors(user.uid)
                    blocked = BlockCheck.isBlocked(appContext, user.uid)
                    isAdmin = runCatching { communityRepo.isAdmin(user.uid) }.getOrDefault(false)
                    refreshChatMapping()
                    refreshVotesCollectors()
                } else {
                    stopUserCollectors()
                    refreshChatMapping()
                }
            }
        }
        checkUpdate()
    }

    private fun refreshVotesCollectors() {
        votesJob?.cancel()
        val userId = uid
        if (userId.isBlank() || posts.isEmpty()) {
            userVotes = emptyMap(); userPollVotes = emptyMap()
            return
        }
        val ids = posts.map { it.id }
        votesJob = scope.launch {
            launch {
                communityRepo.observeUserVotes(userId, ids).catch { emit(emptyMap()) }
                    .collect { userVotes = it }
            }
            launch {
                communityRepo.observeUserPollVotes(userId, ids).catch { emit(emptyMap()) }
                    .collect { userPollVotes = it }
            }
        }
    }
}
