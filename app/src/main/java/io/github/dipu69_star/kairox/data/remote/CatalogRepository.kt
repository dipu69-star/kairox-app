package io.github.dipu69_star.kairox.data.remote

import android.content.Context
import io.github.dipu69_star.kairox.R
import io.github.dipu69_star.kairox.data.model.Anime
import io.github.dipu69_star.kairox.data.model.AppSettings
import io.github.dipu69_star.kairox.data.model.AppUpdateInfo
import io.github.dipu69_star.kairox.data.model.Episode
import io.github.dipu69_star.kairox.data.model.Genre
import io.github.dipu69_star.kairox.data.model.Season
import io.github.dipu69_star.kairox.data.model.SubtitleTrack
import io.github.dipu69_star.kairox.data.model.VideoAsset
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class PaginatedResult<T>(
    val items: List<T>,
    val lastSnapshot: DocumentSnapshot?,
    val hasMore: Boolean
)

class CatalogRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    // Guest mode: catalog reads are public (Firestore rules allow anyone to read
    // published content), so no sign-in is required anywhere in this repository.
    // The current uid is still captured in the flow functions below purely so
    // error reporting only fires for the session that started the query.

    // limitCount == null loads the WHOLE published catalog. Search filters
    // this list in memory, so any numeric cap silently hides every title
    // whose document id sorts past it (Firestore returns unordered queries
    // in document-id order) — with ~1,600 published docs, a 600 cap hid
    // ~1,000 titles from Search, Home and Library alike.
    fun observePublishedAnime(limitCount: Long? = 60L): Flow<List<Anime>> = flow {
        val uid = auth.currentUser?.uid
        emitAll(
            db.collection("anime")
                .whereEqualTo("published", true)
                .let { q -> if (limitCount != null) q.limit(limitCount) else q }
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Anime::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, "anime")
                    }
                    throw error
                }
        )
    }

    suspend fun loadAnimePage(
        pageSize: Long = 20L,
        lastSnapshot: DocumentSnapshot? = null
    ): Result<PaginatedResult<Anime>> {
        return try {
            var query = db.collection("anime")
                .whereEqualTo("published", true)
                .limit(pageSize)
            if (lastSnapshot != null) {
                query = query.startAfter(lastSnapshot)
            }
            val snap = query.get().await()
            val items = snap.toObjects(
                Anime::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(
                PaginatedResult(
                    items = items,
                    lastSnapshot = snap.documents.lastOrNull(),
                    hasMore = snap.documents.size.toLong() >= pageSize
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "anime")
            Result.failure(e)
        }
    }

    fun observeAnimeById(animeId: String): Flow<Anime?> = flow {
        val uid = auth.currentUser?.uid
        require(animeId.isNotBlank()) { "animeId must not be blank" }
        val path = "anime/$animeId"
        emitAll(
            db.collection("anime").document(animeId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        Anime::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeGenres(): Flow<List<Genre>> = flow {
        val uid = auth.currentUser?.uid
        emitAll(
            db.collection("genres")
                .whereEqualTo("active", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Genre::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.sortOrder }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, "genres")
                    }
                    throw error
                }
        )
    }

    fun observeLatestEpisodes(limitCount: Long = 30L): Flow<List<Episode>> = flow {
        val uid = auth.currentUser?.uid
        emitAll(
            db.collection("episodes")
                .whereEqualTo("published", true)
                .limit(limitCount)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Episode::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { (it.updatedAt ?: it.createdAt)?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, "episodes")
                    }
                    throw error
                }
        )
    }

    fun observeSeasonsForAnime(animeId: String): Flow<List<Season>> = flow {
        val uid = auth.currentUser?.uid
        require(animeId.isNotBlank()) { "animeId must not be blank" }
        emitAll(
            db.collection("seasons")
                .whereEqualTo("animeId", animeId)
                .whereEqualTo("published", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Season::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.seasonNumber }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, "seasons")
                    }
                    throw error
                }
        )
    }

    suspend fun loadEpisodesPageForAnime(
        animeId: String,
        seasonId: String? = null,
        pageSize: Long = 25L,
        lastSnapshot: DocumentSnapshot? = null
    ): Result<PaginatedResult<Episode>> {
        return try {
            require(animeId.isNotBlank()) { "animeId must not be blank" }
            var query = db.collection("episodes")
                .whereEqualTo("animeId", animeId)
                .whereEqualTo("published", true)
            if (!seasonId.isNullOrBlank()) {
                query = query.whereEqualTo("seasonId", seasonId)
            }
            query = query.limit(pageSize)
            if (lastSnapshot != null) {
                query = query.startAfter(lastSnapshot)
            }
            val snap = query.get().await()
            val episodes = snap.toObjects(
                Episode::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
            Result.success(
                PaginatedResult(
                    items = episodes,
                    lastSnapshot = snap.documents.lastOrNull(),
                    hasMore = snap.documents.size.toLong() >= pageSize
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "episodes")
            Result.failure(e)
        }
    }

    suspend fun getEpisodeById(episodeId: String): Result<Episode?> {
        return try {
            require(episodeId.isNotBlank()) { "episodeId must not be blank" }
            val snap = db.collection("episodes").document(episodeId).get().await()
            val episode = if (snap.exists()) {
                snap.toObject(Episode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
            Result.success(episode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "episodes/$episodeId")
            Result.failure(e)
        }
    }

    suspend fun getVideoAssetsForEpisode(episodeId: String): Result<List<VideoAsset>> {
        return try {
            require(episodeId.isNotBlank()) { "episodeId must not be blank" }
            val snap = db.collection("videoAssets")
                .whereEqualTo("episodeId", episodeId)
                .whereEqualTo("status", "ready")
                .get()
                .await()
            val assets = snap.toObjects(
                VideoAsset::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).sortedByDescending { it.resolutionHeight }
            Result.success(assets)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "videoAssets")
            Result.failure(e)
        }
    }

    suspend fun getSubtitlesForEpisode(episodeId: String): Result<List<SubtitleTrack>> {
        return try {
            require(episodeId.isNotBlank()) { "episodeId must not be blank" }
            val snap = db.collection("subtitles")
                .whereEqualTo("episodeId", episodeId)
                .whereEqualTo("active", true)
                .get()
                .await()
            val tracks = snap.toObjects(
                SubtitleTrack::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).sortedBy { it.label }
            Result.success(tracks)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "subtitles")
            Result.failure(e)
        }
    }

    /**
     * Reads appSettings/mobile for the in-app update check. The doc is
     * guest-readable per the Firestore rules. Returns null when the doc does
     * not exist or ANY of the five update fields is missing — callers must
     * treat null as "no update info" and show nothing.
     */
    suspend fun getAppUpdateInfo(): Result<AppUpdateInfo?> {
        return try {
            val snap = db.collection("appSettings").document("mobile").get().await()
            val info = if (snap.exists()) {
                val versionCode = snap.getLong("latestVersionCode")
                val versionName = snap.getString("latestVersionName")
                val apkUrl = snap.getString("updateApkUrl")
                val notes = snap.getString("updateNotes")
                val force = snap.getBoolean("forceUpdate")
                if (versionCode != null && !versionName.isNullOrBlank() &&
                    !apkUrl.isNullOrBlank() && notes != null && force != null
                ) {
                    AppUpdateInfo(
                        latestVersionCode = versionCode,
                        latestVersionName = versionName,
                        updateApkUrl = apkUrl,
                        updateNotes = notes,
                        forceUpdate = force,
                        // Optional (1.4.8+): integrity data for the in-app
                        // downloader; absent/invalid values simply disable
                        // the extra checks.
                        expectedSizeBytes = snap.getLong("updateApkSizeBytes")
                            ?.takeIf { it > 0L },
                        expectedSha256 = snap.getString("updateApkSha256")
                            ?.takeIf { it.isNotBlank() }
                    )
                } else {
                    null
                }
            } else {
                null
            }
            Result.success(info)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "appSettings/mobile")
            Result.failure(e)
        }
    }

    suspend fun getPublicAppSettings(): Result<AppSettings?> {
        return try {
            val snap = db.collection("appSettings").document("public").get().await()
            val settings = if (snap.exists()) {
                snap.toObject(AppSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
            Result.success(settings)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "appSettings/public")
            Result.failure(e)
        }
    }

    /**
     * Reads appSettings/mobile — the same guest-readable doc the update
     * checker uses — as full [AppSettings]. This is where the admin panel's
     * banner / maintenance section writes (announcement, bannerActive,
     * bannerType, bannerLink, maintenanceMode…), so Home reads them here.
     * Returns null when the doc does not exist.
     */
    suspend fun getMobileAppSettings(): Result<AppSettings?> {
        return try {
            val snap = db.collection("appSettings").document("mobile").get().await()
            val settings = if (snap.exists()) {
                snap.toObject(AppSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
            Result.success(settings)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "appSettings/mobile")
            Result.failure(e)
        }
    }
}
