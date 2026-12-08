package io.github.dipu69_star.kairox.data.remote

import io.github.dipu69_star.kairox.data.model.SupportMessage
import io.github.dipu69_star.kairox.data.model.SupportSenders
import io.github.dipu69_star.kairox.data.model.SupportTicket
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date

/** One chat line handed to [SupportRepository.createTicket] as the transcript. */
data class SupportTranscriptLine(
    val sender: String,
    val text: String,
    val authorName: String = ""
)

/**
 * Human-support tickets (rules v13): supportTickets/{id} plus its
 * messages subcollection. Written by the in-app "Need Help" assistant
 * when the bot cannot solve a problem; staff answer from the admin
 * panel's Support tab.
 *
 * Identity model (mirrors the rules): a signed-in user's tickets carry
 * their uid and are listed with a userId query. Guests have no auth, so
 * their tickets carry userId "guest" + a device-generated guestToken;
 * the app stores the created ticket ids in DataStore and reads each
 * ticket back by direct document get — the rules deliberately allow
 * get (never list) for guest tickets so they cannot be enumerated.
 *
 * Optional fields are OMITTED when blank, never written empty: the
 * rules validators reject a present-but-invalid guestName/guestToken,
 * the same contract createPost follows for attached-anime fields.
 */
class SupportRepository(
    private val db: FirebaseFirestore
) {

    private fun tickets() = db.collection("supportTickets")

    private fun messages(ticketId: String) =
        tickets().document(ticketId).collection("messages")

    // ------------------------------------------------------------ reading

    /** A signed-in user's tickets, newest activity first (max 50). */
    fun observeUserTickets(uid: String): Flow<List<SupportTicket>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            tickets()
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SupportTicket::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { ticketSortKey(it) }.take(50)
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(emptyList())
                }
        )
    }

    /** One guest ticket by direct get (live). Emits null once/if it vanishes. */
    fun observeGuestTicket(ticketId: String): Flow<SupportTicket?> = flow {
        if (ticketId.isBlank()) {
            emit(null)
            return@flow
        }
        emitAll(
            tickets().document(ticketId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        SupportTicket::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(null)
                }
        )
    }

    /** All of a guest's locally-known tickets, newest activity first. */
    fun observeGuestTickets(ticketIds: List<String>): Flow<List<SupportTicket>> {
        val ids = ticketIds.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) return flowOf(emptyList())
        return combine(ids.map { observeGuestTicket(it) }) { snapshots ->
            snapshots.filterNotNull()
                .sortedByDescending { ticketSortKey(it) }
                .take(50)
        }
    }

    /** The full thread of one ticket, oldest first. */
    fun observeMessages(ticketId: String): Flow<List<SupportMessage>> = flow {
        if (ticketId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            messages(ticketId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SupportMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy(
                            { it.createdAt?.seconds ?: 0L },
                            { it.createdAt?.nanoseconds ?: 0 }
                        )
                    )
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(emptyList())
                }
        )
    }

    private fun ticketSortKey(ticket: SupportTicket): Long =
        (ticket.lastMessageAt ?: ticket.createdAt)?.seconds ?: 0L

    // ------------------------------------------------------------ writing

    /**
     * Creates a ticket and seeds its thread with the bot conversation
     * [transcript]. The ticket document is written first (awaited) so
     * the messages' rules parent-get always sees it; the transcript
     * lines are then batch-written with client timestamps staggered a
     * second apart into the recent past, which keeps their order stable
     * under the client-side createdAt sort while staying <= request.time
     * as the rules require. Returns the new ticket id.
     */
    suspend fun createTicket(
        userId: String,
        userEmail: String,
        displayName: String,
        guestName: String,
        guestToken: String,
        summary: String,
        details: String,
        diagnostics: Map<String, String>,
        transcript: List<SupportTranscriptLine>
    ): Result<String> {
        return try {
            val ticketRef = tickets().document()
            val data = hashMapOf<String, Any>(
                "userId" to userId,
                "summary" to summary.trim().take(200),
                "details" to details.trim().take(4000),
                "diagnostics" to diagnostics,
                "status" to "open",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
                "lastMessageAt" to FieldValue.serverTimestamp()
            )
            if (userEmail.isNotBlank()) data["userEmail"] = userEmail.trim().take(200)
            if (displayName.isNotBlank()) data["displayName"] = displayName.trim().take(80)
            if (guestName.isNotBlank()) data["guestName"] = guestName.trim().take(80)
            if (guestToken.isNotBlank()) data["guestToken"] = guestToken.trim()
            ticketRef.set(data).await()

            val lines = transcript.filter { it.text.isNotBlank() }
            if (lines.isNotEmpty()) {
                val batch = db.batch()
                val nowMs = System.currentTimeMillis()
                lines.forEachIndexed { index, line ->
                    val msgRef = messages(ticketRef.id).document()
                    val msgData = hashMapOf<String, Any>(
                        "sender" to line.sender,
                        "text" to line.text.trim().take(4000),
                        "createdAt" to Timestamp(
                            Date(nowMs - (lines.size - index) * 1000L)
                        )
                    )
                    if (line.authorName.isNotBlank()) {
                        msgData["authorName"] = line.authorName.trim().take(80)
                    }
                    batch.set(msgRef, msgData)
                }
                batch.commit().await()
            }
            Result.success(ticketRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "supportTickets")
            Result.failure(e)
        }
    }

    /**
     * Appends one message to a ticket thread and bumps the ticket's
     * lastMessageAt/updatedAt (the only fields the owner update rule
     * allows a non-staff writer to touch).
     */
    suspend fun postMessage(
        ticketId: String,
        sender: String,
        text: String,
        authorName: String
    ): Result<Unit> {
        val clean = text.trim()
        if (ticketId.isBlank() || clean.isBlank()) {
            return Result.failure(IllegalArgumentException("Empty support message"))
        }
        return try {
            val batch = db.batch()
            val msgRef = messages(ticketId).document()
            val msgData = hashMapOf<String, Any>(
                "sender" to sender,
                "text" to clean.take(4000),
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (authorName.isNotBlank()) {
                msgData["authorName"] = authorName.trim().take(80)
            }
            batch.set(msgRef, msgData)
            batch.update(
                tickets().document(ticketId),
                mapOf(
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "supportTickets/$ticketId/messages")
            Result.failure(e)
        }
    }

    /**
     * Lightweight live connectivity probe for the bot's "Test connection"
     * action: forces a SERVER read of the guest-readable
     * appSettings/mobile doc (Source.SERVER bypasses the local cache, so
     * a success really means Firestore was reached). Returns the
     * round-trip time in milliseconds.
     */
    suspend fun testConnection(): Result<Long> {
        return try {
            val started = System.nanoTime()
            db.collection("appSettings").document("mobile").get(Source.SERVER).await()
            val elapsedMs = (System.nanoTime() - started) / 1_000_000L
            Result.success(elapsedMs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "appSettings/mobile")
            Result.failure(e)
        }
    }

    /**
     * Reads the AI brain's runtime config from appSettings/supportConfig
     * ({ aiEnabled, geminiApiKey, geminiModel }). Returns null when the
     * doc is missing or the read fails — the caller treats every null /
     * disabled / keyless result the same way: prepared answers only,
     * silently.
     */
    suspend fun getSupportAiConfig(): SupportAiConfig? {
        return try {
            val snap = db.collection("appSettings").document("supportConfig").get().await()
            if (!snap.exists()) return null
            SupportAiConfig(
                enabled = snap.getBoolean("aiEnabled") ?: false,
                apiKey = snap.getString("geminiApiKey")?.trim().orEmpty(),
                model = snap.getString("geminiModel")?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: GeminiSupportBrain.DEFAULT_MODEL
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "appSettings/supportConfig")
            null
        }
    }

    companion object {
        /** Sender guard kept next to the writes that use it. */
        val WRITABLE_SENDERS = setOf(SupportSenders.USER, SupportSenders.BOT)
    }
}
