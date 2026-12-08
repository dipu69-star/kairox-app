package io.github.dipu69_star.kairox.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/** Sender values for [SupportMessage] (rules v13 contract). */
object SupportSenders {
    const val USER = "user"
    const val BOT = "bot"
    const val STAFF = "staff"
}

/** Status values for [SupportTicket] (rules v13 contract). */
object SupportTicketStatus {
    const val OPEN = "open"
    const val RESOLVED = "resolved"
}

/**
 * One human-support ticket in supportTickets/{id} (rules v13). Created
 * from the in-app "Need Help" assistant when the bot could not solve the
 * problem. Signed-in users are identified by [userId] = their uid;
 * guests use userId "guest" plus a [guestName] they type and a random
 * [guestToken] generated on the device — the guest's app keeps the
 * ticket ids locally and reads them back by direct document get (the
 * unguessable id is the capability; listing guest tickets is
 * staff-only in the rules, so they cannot be enumerated).
 *
 * [diagnostics] values are all strings by contract (rules v13 caps the
 * key set and each value's length).
 */
@Keep
@IgnoreExtraProperties
data class SupportTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val displayName: String = "",
    val guestName: String = "",
    val guestToken: String = "",
    val summary: String = "",
    val details: String = "",
    val diagnostics: Map<String, String> = emptyMap(),
    val status: String = SupportTicketStatus.OPEN,
    val handledBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @ServerTimestamp val lastMessageAt: Timestamp? = null
)

/**
 * One message in supportTickets/{ticketId}/messages/{id}. The bot
 * conversation transcript is written here when a ticket is created
 * (senders "user"/"bot"); afterwards the user and staff exchange
 * messages in the same thread (sender "staff" from the admin panel).
 */
@Keep
@IgnoreExtraProperties
data class SupportMessage(
    @DocumentId val id: String = "",
    val sender: String = "",
    val text: String = "",
    val authorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
