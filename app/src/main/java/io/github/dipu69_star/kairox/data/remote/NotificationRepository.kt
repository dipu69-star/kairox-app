package io.github.dipu69_star.kairox.data.remote

import io.github.dipu69_star.kairox.data.model.AppNotification
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * In-app notifications inbox (rules v9): notifications/{id} where
 * userId is the RECIPIENT. The actor's client writes into the other
 * user's inbox; the recipient reads and marks read (the update may
 * touch ONLY the read field). No FCM/push — in-app only.
 *
 * Every create is best-effort: failures are swallowed so a notification
 * problem can never break the vote/comment/like that triggered it.
 */
class NotificationRepository(
    private val db: FirebaseFirestore
) {

    /**
     * The recipient's newest notifications (max 50). The query filters
     * by userId only and sorts client-side, matching the watchHistory
     * pattern — an orderBy on createdAt here would need a composite
     * index that does not exist.
     */
    fun observeNotifications(uid: String): Flow<List<AppNotification>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("notifications")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AppNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                        .take(50)
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(emptyList())
                }
        )
    }

    /**
     * Writes one notification into [recipientId]'s inbox. Skips silently
     * when the actor is the recipient or any id is blank; never throws.
     * Optional fields are omitted when blank — the rules reject a
     * present-but-invalid commentId and cap preview at 120 chars.
     */
    suspend fun createNotification(
        recipientId: String,
        actorId: String,
        actorName: String,
        type: String,
        postId: String,
        commentId: String? = null,
        preview: String? = null
    ) {
        if (recipientId.isBlank() || actorId.isBlank() || postId.isBlank()) return
        if (recipientId == actorId) return
        try {
            val data = hashMapOf<String, Any>(
                "userId" to recipientId,
                "actorId" to actorId,
                "actorName" to actorName.take(80).ifBlank { "KaiRox User" },
                "type" to type,
                "postId" to postId,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (!commentId.isNullOrBlank()) {
                data["commentId"] = commentId
            }
            val cleanPreview = preview?.trim().orEmpty()
            if (cleanPreview.isNotBlank()) {
                data["preview"] = cleanPreview.take(120)
            }
            db.collection("notifications").add(data).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Fire-and-forget by contract: a failed notification write
            // must never break the main action, so this is swallowed.
        }
    }

    /** Marks every currently-unread notification as read (read field only). */
    suspend fun markAllRead(uid: String, notifications: List<AppNotification>) {
        val unread = notifications.filter { !it.read }
        if (uid.isBlank() || unread.isEmpty()) return
        try {
            val batch = db.batch()
            unread.forEach { notif ->
                batch.update(
                    db.collection("notifications").document(notif.id),
                    "read",
                    true
                )
            }
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Best-effort: the unread dots simply stay for next time.
        }
    }
}
