package io.github.dipu69_star.kairox.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/** Notification types (rules v9 contract for notifications/{id}). */
object NotificationTypes {
    const val POST_UPVOTE = "post_upvote"
    const val POST_COMMENT = "post_comment"
    const val COMMENT_REPLY = "comment_reply"
    const val COMMENT_LIKE = "comment_like"
    const val POLL_VOTE = "poll_vote"
}

/**
 * One in-app notification in the recipient's inbox. Written by the
 * ACTOR's client (fire-and-forget — a failed write never affects the
 * action that caused it), read only by the recipient. commentId and
 * preview are optional and are omitted from the doc when blank (the
 * rules reject a present-but-invalid commentId).
 */
@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val type: String = "",
    val postId: String = "",
    val commentId: String = "",
    val preview: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)
