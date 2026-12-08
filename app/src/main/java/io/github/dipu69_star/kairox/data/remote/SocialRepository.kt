package io.github.dipu69_star.kairox.data.remote

import io.github.dipu69_star.kairox.data.model.Anime
import io.github.dipu69_star.kairox.data.model.ChatMessage
import io.github.dipu69_star.kairox.data.model.DAILY_REWARD_POINTS
import io.github.dipu69_star.kairox.data.model.Episode
import io.github.dipu69_star.kairox.data.model.PointsWallet
import io.github.dipu69_star.kairox.data.model.RoomMember
import io.github.dipu69_star.kairox.data.model.RoomMessage
import io.github.dipu69_star.kairox.data.model.ShopItemDef
import io.github.dipu69_star.kairox.data.model.WatchRoom
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Social data layer for the 1.9.0 AnimeX-theme features: live community
 * chat, Watch Together rooms and the points wallet/shop.
 *
 * Follows the established KaiRox patterns (snapshot-listener flows via
 * the Firestore KTX `snapshots()`, author identity resolved through
 * [CommunityRepository.authorIdentity], counts kept exact with
 * transactions). Reads are public where the feature is public (chat and
 * public rooms are guest-readable); every write requires sign-in and is
 * performed under the writer's own uid, per rules v14.
 */
class SocialRepository(
    private val db: FirebaseFirestore
) {
    private val communityRepository = CommunityRepository(db)

    // ---------------------------------------------------------------
    // Community chat (single public room: communityChat collection)
    // ---------------------------------------------------------------

    fun observeChatMessages(): Flow<List<ChatMessage>> =
        db.collection("communityChat")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limit(200)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ChatMessage::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(emptyList())
            }

    suspend fun sendChatMessage(
        uid: String,
        text: String,
        gif: Boolean = false,
        replyToText: String = ""
    ): Result<Unit> = runCatching {
        val identity = communityRepository.authorIdentity(uid)
        val data = hashMapOf<String, Any>(
            "authorId" to uid,
            "authorName" to identity.name,
            "authorPhotoUrl" to identity.photoUrl,
            "text" to text,
            "gif" to gif,
            "replyToText" to replyToText,
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.collection("communityChat").add(data).await()
        Unit
    }

    // ---------------------------------------------------------------
    // Watch Together (watchRooms + messages/members subcollections)
    // ---------------------------------------------------------------

    fun observeRooms(): Flow<List<WatchRoom>> =
        db.collection("watchRooms")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(50)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    WatchRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(emptyList())
            }

    fun observeRoom(roomId: String): Flow<WatchRoom?> =
        db.collection("watchRooms").document(roomId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        WatchRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(null)
            }

    suspend fun createRoom(
        uid: String,
        name: String,
        isPrivate: Boolean,
        anime: Anime,
        episode: Episode?
    ): Result<String> = runCatching {
        val identity = communityRepository.authorIdentity(uid)
        val code = generateRoomCode()
        val data = hashMapOf<String, Any>(
            "name" to name.trim(),
            "code" to code,
            "hostId" to uid,
            "hostName" to identity.name,
            "animeId" to anime.id,
            "animeTitle" to anime.title,
            "posterUrl" to anime.posterUrl,
            "episodeId" to (episode?.id ?: ""),
            "episodeNumber" to (episode?.episodeNumber ?: 1L),
            "isPrivate" to isPrivate,
            "isPlaying" to false,
            "positionMs" to 0L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val ref = db.collection("watchRooms").add(data).await()
        ref.id
    }

    suspend fun findRoomByCode(code: String): Result<WatchRoom?> = runCatching {
        val snap = db.collection("watchRooms")
            .whereEqualTo("code", code.trim().uppercase(Locale.US))
            .limit(1)
            .get()
            .await()
        snap.documents.firstOrNull()?.toObject(WatchRoom::class.java)
    }

    /** Host-only shared playback state (play/pause/seek). */
    suspend fun updateRoomPlayback(
        roomId: String,
        isPlaying: Boolean,
        positionMs: Long
    ): Result<Unit> = runCatching {
        db.collection("watchRooms").document(roomId)
            .update(
                mapOf(
                    "isPlaying" to isPlaying,
                    "positionMs" to positionMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            .await()
        Unit
    }

    suspend fun setRoomEpisode(
        roomId: String,
        episode: Episode
    ): Result<Unit> = runCatching {
        db.collection("watchRooms").document(roomId)
            .update(
                mapOf(
                    "episodeId" to episode.id,
                    "episodeNumber" to episode.episodeNumber,
                    "isPlaying" to false,
                    "positionMs" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            .await()
        Unit
    }

    fun observeRoomMessages(roomId: String): Flow<List<RoomMessage>> =
        db.collection("watchRooms").document(roomId).collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limit(200)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    RoomMessage::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(emptyList())
            }

    suspend fun sendRoomMessage(roomId: String, uid: String, text: String): Result<Unit> =
        runCatching {
            val identity = communityRepository.authorIdentity(uid)
            val data = hashMapOf<String, Any>(
                "authorId" to uid,
                "authorName" to identity.name,
                "text" to text,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("watchRooms").document(roomId)
                .collection("messages").add(data).await()
            Unit
        }

    /** Presence: members/{uid} with a server timestamp, refreshed by the
     *  room screen every ~30s while the room is open. */
    suspend fun heartbeat(roomId: String, uid: String): Result<Unit> = runCatching {
        val identity = communityRepository.authorIdentity(uid)
        val data = hashMapOf<String, Any>(
            "name" to identity.name,
            "photoUrl" to identity.photoUrl,
            "lastSeenAt" to FieldValue.serverTimestamp()
        )
        db.collection("watchRooms").document(roomId)
            .collection("members").document(uid).set(data).await()
        Unit
    }

    fun observeRoomMembers(roomId: String): Flow<List<RoomMember>> =
        db.collection("watchRooms").document(roomId).collection("members")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    RoomMember::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(emptyList())
            }

    // ---------------------------------------------------------------
    // Points wallet & shop (fields on users/{uid})
    // ---------------------------------------------------------------

    fun observeWallet(uid: String): Flow<PointsWallet> =
        db.collection("users").document(uid)
            .snapshots()
            .map { snapshot ->
                PointsWallet(
                    points = (snapshot.getLong("points") ?: 0L),
                    inventory = (snapshot.get("inventory") as? List<*>)
                        ?.filterIsInstance<String>() ?: emptyList(),
                    lastDailyClaim = snapshot.getString("lastDailyClaim") ?: ""
                )
            }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(PointsWallet())
            }

    private fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    /** Claims the daily reward exactly once per calendar day; the
     *  transaction makes double-claims impossible. */
    suspend fun claimDailyReward(uid: String): Result<Long> = runCatching {
        val ref = db.collection("users").document(uid)
        val today = todayKey()
        db.runTransaction { txn ->
            val snap = txn.get(ref)
            val last = snap.getString("lastDailyClaim") ?: ""
            if (last == today) {
                0L
            } else {
                val current = snap.getLong("points") ?: 0L
                txn.update(
                    ref,
                    mapOf(
                        "points" to current + DAILY_REWARD_POINTS,
                        "lastDailyClaim" to today
                    )
                )
                DAILY_REWARD_POINTS
            }
        }.await()
    }

    /** Validates balance + ownership inside a transaction, then deducts
     *  and adds the item to the inventory atomically. */
    suspend fun buyItem(uid: String, item: ShopItemDef): Result<Unit> = runCatching {
        val ref = db.collection("users").document(uid)
        db.runTransaction { txn ->
            val snap = txn.get(ref)
            val points = snap.getLong("points") ?: 0L
            val inventory = (snap.get("inventory") as? List<*>)
                ?.filterIsInstance<String>() ?: emptyList()
            check(item.id !in inventory) { "Already owned" }
            check(points >= item.price) { "Not enough points" }
            txn.update(
                ref,
                mapOf(
                    "points" to points - item.price,
                    "inventory" to inventory + item.id
                )
            )
            Unit
        }.await()
    }

    private fun generateRoomCode(): String {
        val alphabet = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
        return (1..6).map { alphabet.random() }.joinToString("")
    }
}
