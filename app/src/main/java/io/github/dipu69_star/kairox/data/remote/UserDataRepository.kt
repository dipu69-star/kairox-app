package io.github.dipu69_star.kairox.data.remote

import android.content.Context
import io.github.dipu69_star.kairox.R
import io.github.dipu69_star.kairox.data.model.Anime
import io.github.dipu69_star.kairox.data.model.Episode
import io.github.dipu69_star.kairox.data.model.FavoriteEntry
import io.github.dipu69_star.kairox.data.model.UserProfile
import io.github.dipu69_star.kairox.data.model.WatchHistoryEntry
import io.github.dipu69_star.kairox.data.model.WatchlistEntry
import io.github.dipu69_star.kairox.data.model.WatchlistStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class UserDataRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    suspend fun ensureUserProfile(firebaseUser: FirebaseUser): Result<Unit> {
        val uid = firebaseUser.uid
        val path = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Signed-in user mismatch" }
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val safeName = (firebaseUser.displayName?.takeIf { it.isNotBlank() }
                ?: firebaseUser.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
                ?: "Anime Fan").take(80)

            if (!snap.exists()) {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", safeName)
                    put("role", "user")
                    firebaseUser.email?.takeIf { it.isNotBlank() }?.let { put("email", it.take(200)) }
                    firebaseUser.photoUrl?.toString()?.takeIf { it.isNotBlank() }?.let { put("photoUrl", it.take(1000)) }
                    put("preferredQuality", "Auto")
                    put("preferredSubtitleLang", "off")
                    put("autoPlayNext", true)
                    put("themeMode", "dark")
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            } else {
                val updates = buildMap<String, Any> {
                    firebaseUser.email?.takeIf { it.isNotBlank() }?.let { put("email", it.take(200)) }
                    firebaseUser.photoUrl?.toString()?.takeIf { it.isNotBlank() }?.let { put("photoUrl", it.take(1000)) }
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user profile read" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(
                        UserProfile::class.java,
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

    suspend fun updateDisplayName(userId: String, displayName: String): Result<Unit> {
        val cleanName = displayName.trim().take(80)
        require(cleanName.isNotEmpty()) { "Display name cannot be empty" }
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "displayName" to cleanName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Profile customization save (1.4.2, gallery data added 1.4.4). Writes
     * ONLY the fields the rules profile-update branch allows
     * (displayName, photoUrl, bio, bannerUrl, accentKey, photoData,
     * bannerData, updatedAt) as a field update — createdAt, userId and
     * role are never rewritten. Blank photoUrl/bannerUrl are written as
     * empty strings; a blank photoData/bannerData DELETES the field,
     * which is how "remove gallery photo/banner" is represented (both
     * keys are in the rules' allowed update set).
     */
    suspend fun updateProfileDetails(
        userId: String,
        displayName: String,
        bio: String,
        photoUrl: String,
        bannerUrl: String,
        accentKey: String,
        photoData: String = "",
        bannerData: String = ""
    ): Result<Unit> {
        val cleanName = displayName.trim().take(80)
        require(cleanName.isNotEmpty()) { "Display name cannot be empty" }
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val updates = buildMap<String, Any> {
                put("displayName", cleanName)
                put("bio", bio.trim().take(300))
                put("photoUrl", photoUrl.trim().take(1000))
                put("bannerUrl", bannerUrl.trim().take(1000))
                put("accentKey", accentKey.take(24))
                if (photoData.isBlank()) {
                    put("photoData", FieldValue.delete())
                } else {
                    put("photoData", photoData)
                }
                if (bannerData.isBlank()) {
                    put("bannerData", FieldValue.delete())
                } else {
                    put("bannerData", bannerData)
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("users").document(uid)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Profile photo quick-change (1.7.3): writes ONLY photoData (plus a
     * cleared photoUrl and updatedAt) so tapping the avatar on the
     * Profile screen never rewrites name/bio/accent. A null [photoData]
     * removes the gallery photo — the field is deleted and photoUrl
     * cleared, so the avatar falls back to the initial/accent rendering.
     * Both keys are in the rules' allowed profile-update set.
     */
    suspend fun updateProfilePhoto(userId: String, photoData: String?): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val updates = buildMap<String, Any> {
                if (photoData.isNullOrBlank()) {
                    put("photoData", FieldValue.delete())
                } else {
                    put("photoData", photoData)
                }
                put("photoUrl", "")
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("users").document(uid)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncUserPreferences(
        userId: String,
        preferredQuality: String,
        preferredSubtitleLang: String,
        autoPlayNext: Boolean,
        themeMode: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "preferredQuality" to preferredQuality.take(24),
                        "preferredSubtitleLang" to preferredSubtitleLang.take(20),
                        "autoPlayNext" to autoPlayNext,
                        "themeMode" to themeMode,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeWatchHistory(userId: String): Flow<List<WatchHistoryEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user history query" }
        emitAll(
            db.collection("watchHistory")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WatchHistoryEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { (it.lastWatchedAt ?: it.updatedAt)?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, "watchHistory")
                    }
                    throw error
                }
        )
    }

    suspend fun getWatchProgressForEpisode(userId: String, episodeId: String): Long {
        return try {
            val uid = requireUserId()
            if (uid != userId || episodeId.isBlank()) return 0L
            val docId = "${uid}_${episodeId}"
            val snap = db.collection("watchHistory").document(docId).get().await()
            if (snap.exists()) {
                val entry = snap.toObject(
                    WatchHistoryEntry::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (entry?.completed == true) 0L else (entry?.positionMs ?: 0L)
            } else {
                0L
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "watchHistory/${userId}_$episodeId")
            0L
        }
    }

    suspend fun upsertWatchProgress(
        userId: String,
        anime: Anime?,
        episode: Episode,
        positionMs: Long,
        durationMs: Long
    ): Result<Unit> {
        val docId = "${userId}_${episode.id}"
        val path = "watchHistory/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val safePos = positionMs.coerceAtLeast(0L)
            val safeDur = durationMs.coerceAtLeast(0L)
            val progressPct = if (safeDur > 0L) {
                ((safePos * 100L) / safeDur).coerceIn(0L, 100L)
            } else 0L
            val completed = safeDur > 0L && progressPct >= 92L

            val docRef = db.collection("watchHistory").document(docId)
            val existing = docRef.get().await()

            val animeTitle = (anime?.title?.ifBlank { episode.animeTitle } ?: episode.animeTitle)
                .ifBlank { "Anime" }
                .take(200)
            val posterUrl = (anime?.posterUrl ?: "").take(1000)
            val thumbnailUrl = (episode.thumbnailUrl.ifBlank { anime?.bannerUrl ?: "" }).take(1000)

            if (existing.exists()) {
                val updates = buildMap<String, Any> {
                    put("positionMs", safePos)
                    put("durationMs", safeDur)
                    put("progressPercent", progressPct)
                    put("completed", completed)
                    put("animeTitle", animeTitle)
                    put("episodeTitle", episode.title.take(200))
                    put("episodeNumber", episode.episodeNumber)
                    put("seasonNumber", episode.seasonNumber)
                    if (posterUrl.isNotBlank()) put("posterUrl", posterUrl)
                    if (thumbnailUrl.isNotBlank()) put("thumbnailUrl", thumbnailUrl)
                    put("lastWatchedAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updates).await()
            } else {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("animeId", episode.animeId)
                    put("episodeId", episode.id)
                    put("animeTitle", animeTitle)
                    put("episodeTitle", episode.title.take(200))
                    put("episodeNumber", episode.episodeNumber)
                    put("seasonNumber", episode.seasonNumber)
                    if (posterUrl.isNotBlank()) put("posterUrl", posterUrl)
                    if (thumbnailUrl.isNotBlank()) put("thumbnailUrl", thumbnailUrl)
                    put("positionMs", safePos)
                    put("durationMs", safeDur)
                    put("progressPercent", progressPct)
                    put("completed", completed)
                    put("lastWatchedAt", FieldValue.serverTimestamp())
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWatchHistoryEntry(userId: String, historyId: String): Result<Unit> {
        val path = "watchHistory/$historyId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            db.collection("watchHistory").document(historyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearWatchHistory(userId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val snap = db.collection("watchHistory")
                .whereEqualTo("userId", uid)
                .get()
                .await()
            val batch = db.batch()
            snap.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "watchHistory")
            Result.failure(e)
        }
    }

    fun observeWatchlist(userId: String): Flow<List<WatchlistEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user watchlist query" }
        emitAll(
            db.collection("watchlists")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WatchlistEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { (it.updatedAt ?: it.createdAt)?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, "watchlists")
                    }
                    throw error
                }
        )
    }

    suspend fun setWatchlistStatus(
        userId: String,
        anime: Anime,
        status: WatchlistStatus
    ): Result<Unit> {
        val docId = "${userId}_${anime.id}"
        val path = "watchlists/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val docRef = db.collection("watchlists").document(docId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = buildMap<String, Any> {
                    put("animeTitle", anime.title.take(200))
                    if (anime.posterUrl.isNotBlank()) put("posterUrl", anime.posterUrl.take(1000))
                    put("status", status.serialized)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updates).await()
            } else {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("animeId", anime.id)
                    put("animeTitle", anime.title.take(200))
                    if (anime.posterUrl.isNotBlank()) put("posterUrl", anime.posterUrl.take(1000))
                    put("status", status.serialized)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeFromWatchlist(userId: String, animeId: String): Result<Unit> {
        val docId = "${userId}_${animeId}"
        val path = "watchlists/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            db.collection("watchlists").document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeFavorites(userId: String): Flow<List<FavoriteEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user favorites query" }
        emitAll(
            db.collection("favorites")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FavoriteEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { (it.updatedAt ?: it.createdAt)?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, "favorites")
                    }
                    throw error
                }
        )
    }

    suspend fun toggleFavorite(
        userId: String,
        anime: Anime,
        currentlyFavorite: Boolean
    ): Result<Unit> {
        val docId = "${userId}_${anime.id}"
        val path = "favorites/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val docRef = db.collection("favorites").document(docId)
            if (currentlyFavorite) {
                docRef.delete().await()
            } else {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("animeId", anime.id)
                    put("animeTitle", anime.title.take(200))
                    if (anime.posterUrl.isNotBlank()) put("posterUrl", anime.posterUrl.take(1000))
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeFavorite(userId: String, animeId: String): Result<Unit> {
        val docId = "${userId}_${animeId}"
        val path = "favorites/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            db.collection("favorites").document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
