package io.github.dipu69_star.kairox.data.remote

import io.github.dipu69_star.kairox.data.model.Anime
import io.github.dipu69_star.kairox.data.model.CommentVote
import io.github.dipu69_star.kairox.data.model.CommunityPost
import io.github.dipu69_star.kairox.data.model.EpisodeComment
import io.github.dipu69_star.kairox.data.model.PollVote
import io.github.dipu69_star.kairox.data.model.PostComment
import io.github.dipu69_star.kairox.data.model.PostVote
import io.github.dipu69_star.kairox.data.model.TierRow
import io.github.dipu69_star.kairox.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class AuthorIdentity(
    val name: String,
    val photoUrl: String
)

/** What a post-vote tap actually did (drives the notification rules). */
enum class PostVoteChange {
    /** No vote before, upvote now — the vote doc was newly created. */
    ADDED_UP,

    /** Downvote switched to upvote — the vote doc was updated. */
    SWITCHED_TO_UP,

    /** Anything else: downvote added/switched, or a vote removed. */
    OTHER
}

/** What a poll/matchup vote tap actually did. */
enum class BuilderVoteChange {
    /** The vote doc was newly created by this tap. */
    CREATED,

    /** An existing vote moved to another choice. */
    CHANGED,

    /** The vote was removed (tapped the current choice again). */
    REMOVED
}

/**
 * Community data layer: posts, comments and votes.
 *
 * Collections (see the Firestore rules contract):
 *  - posts/{postId} (+ posts/{postId}/comments/{commentId})
 *  - postVotes/{postId}_{uid} — one doc per user per post
 *
 * Reads are public (guests included); writes require sign-in and are done by
 * the signed-in user's own identity. Vote/comment counts are kept exact with
 * transactions/batches using FieldValue.increment.
 */
class CommunityRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {

    private fun <T> Flow<T>.reportErrors(path: String, op: OperationType): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            handleFirestoreError(firestoreError ?: error, op, path)
            throw error
        }

    /**
     * Feed: pinned first, then newest — filtering by type happens
     * client-side. The server query orders by createdAt ONLY: a
     * two-field orderBy (pinned + createdAt) needs a composite index,
     * and when that index is missing the whole query fails — the feed
     * (and Profile's My Posts, which reads the same flow) then stays
     * empty forever. The pinned-first part is applied client-side
     * instead, which keeps the exact same order with only the
     * automatic single-field index.
     */
    fun observePosts(): Flow<List<CommunityPost>> = flow {
        emitAll(
            db.collection("posts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CommunityPost::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<CommunityPost> { it.pinned }
                            .thenByDescending { it.createdAt?.seconds ?: 0L }
                            .thenByDescending { it.createdAt?.nanoseconds ?: 0 }
                    )
                }
                .reportErrors("posts", OperationType.LIST)
        )
    }

    fun observePost(postId: String): Flow<CommunityPost?> = flow {
        emitAll(
            db.collection("posts").document(postId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            CommunityPost::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .reportErrors("posts/$postId", OperationType.GET)
        )
    }

    fun observeComments(postId: String): Flow<List<PostComment>> = flow {
        emitAll(
            db.collection("posts").document(postId).collection("comments")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PostComment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .reportErrors("posts/$postId/comments", OperationType.LIST)
        )
    }

    /**
     * The user's post votes over [postIds] as postId -> value (1 / -1).
     *
     * AUDIT FIX (1.4.4): this used to run a whereEqualTo("userId", uid)
     * QUERY over postVotes — but the rules have `allow list: if false` on
     * postVotes in every published version, so the query was always
     * PERMISSION_DENIED, the flow died, and the UI never showed the user's
     * own votes (arrows never highlighted, votes looked uncounted). The
     * rules only allow GET of the user's own vote doc, so — exactly like
     * commentVotes below — this keeps one snapshot listener per vote doc.
     */
    fun observeUserVotes(uid: String, postIds: List<String>): Flow<Map<String, Long>> =
        callbackFlow {
            if (uid.isBlank() || postIds.isEmpty()) {
                trySend(emptyMap())
                close()
                return@callbackFlow
            }
            val votes = mutableMapOf<String, Long>()
            val registrations = postIds.map { postId ->
                db.collection("postVotes").document("${postId}_$uid")
                    .addSnapshotListener { snap, _ ->
                        if (snap != null && snap.exists()) {
                            votes[postId] = snap.getLong("value") ?: 0L
                        } else {
                            votes.remove(postId)
                        }
                        trySend(votes.toMap())
                    }
            }
            awaitClose { registrations.forEach { it.remove() } }
        }

    /** The user's own vote on one post (1 / -1 / 0), via the vote doc itself. */
    fun observeUserVote(postId: String, uid: String): Flow<Long> = flow {
        if (uid.isBlank()) {
            emit(0L)
            return@flow
        }
        emitAll(
            db.collection("postVotes").document("${postId}_$uid")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.getLong("value") ?: 0L else 0L
                }
                .reportErrors("postVotes/${postId}_$uid", OperationType.GET)
        )
    }

    /** True when an admins/{uid} doc exists (readable by its owner). */
    suspend fun isAdmin(uid: String): Boolean {
        if (uid.isBlank()) return false
        return try {
            db.collection("admins").document(uid).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Display identity for new posts/comments: the users/{uid} profile doc
     * first, then the Firebase Auth profile, then a generic fallback —
     * never blank.
     */
    suspend fun authorIdentity(uid: String): AuthorIdentity {
        val profile = try {
            db.collection("users").document(uid).get().await()
                .toObject(UserProfile::class.java)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        val authUser = auth.currentUser?.takeIf { it.uid == uid }
        val name = profile?.displayName?.takeIf { it.isNotBlank() }
            ?: authUser?.displayName?.takeIf { it.isNotBlank() }
            ?: "KaiRox User"
        val photo = profile?.photoUrl?.takeIf { it.isNotBlank() }
            ?: authUser?.photoUrl?.toString().orEmpty()
        return AuthorIdentity(name, photo)
    }

    /**
     * The user's poll/matchup votes over [postIds] as postId -> choice.
     * Same audit fix as [observeUserVotes]: pollVotes list is denied by
     * the rules (`allow list: if false`), so this listens to each own
     * vote doc directly instead of querying the collection.
     */
    fun observeUserPollVotes(uid: String, postIds: List<String>): Flow<Map<String, String>> =
        callbackFlow {
            if (uid.isBlank() || postIds.isEmpty()) {
                trySend(emptyMap())
                close()
                return@callbackFlow
            }
            val votes = mutableMapOf<String, String>()
            val registrations = postIds.map { postId ->
                db.collection("pollVotes").document("${postId}_$uid")
                    .addSnapshotListener { snap, _ ->
                        val choice = if (snap != null && snap.exists()) {
                            snap.getString("choice")?.takeIf { it.isNotBlank() }
                        } else {
                            null
                        }
                        if (choice != null) votes[postId] = choice else votes.remove(postId)
                        trySend(votes.toMap())
                    }
            }
            awaitClose { registrations.forEach { it.remove() } }
        }

    /** The user's own poll/matchup choice on one post, or null. */
    fun observeUserPollVote(postId: String, uid: String): Flow<String?> = flow {
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        emitAll(
            db.collection("pollVotes").document("${postId}_$uid")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.getString("choice")?.takeIf { it.isNotBlank() }
                    } else {
                        null
                    }
                }
                .reportErrors("pollVotes/${postId}_$uid", OperationType.GET)
        )
    }

    /**
     * Creates a post. Base fields are written exactly as before; builder
     * payloads are added per type:
     *  - poll: pollOptions + pollCount0..pollCount{n-1} = 0 (only for the
     *    options that exist),
     *  - matchup: the animeA / animeB field pairs + votesA/votesB = 0,
     *  - tier_list: tierRows (label + parallel id/title/poster arrays).
     */
    suspend fun createPost(
        uid: String,
        type: String,
        title: String,
        body: String,
        anime: Anime?,
        pollOptions: List<String> = emptyList(),
        matchupA: Anime? = null,
        matchupB: Anime? = null,
        tierRows: List<TierRow> = emptyList()
    ): Result<String> {
        return try {
            val identity = authorIdentity(uid)
            val data = hashMapOf<String, Any>(
                "authorId" to uid,
                "authorName" to identity.name,
                "authorPhotoUrl" to identity.photoUrl,
                "authorRole" to if (isAdmin(uid)) "admin" else "user",
                "type" to type,
                "title" to title.trim(),
                "body" to body.trim(),
                "pinned" to false,
                "upCount" to 0L,
                "downCount" to 0L,
                "commentCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            // Attached-anime fields are only written when an anime is really
            // attached: the rules validator requires animeId to be a valid
            // id (size >= 1) whenever the field is present, so writing an
            // empty string for "no attachment" gets the create denied.
            if (anime != null) {
                data["animeId"] = anime.id
                data["animeTitle"] = anime.title
                data["posterUrl"] = anime.posterUrl
            }
            when (type) {
                "poll" -> {
                    val options = pollOptions.map { it.trim() }.filter { it.isNotBlank() }
                    data["pollOptions"] = options
                    options.indices.forEach { index -> data["pollCount$index"] = 0L }
                }

                "matchup" -> {
                    // Same absent-field rule as the attached anime above:
                    // only write a side's fields when that side was picked.
                    if (matchupA != null) {
                        data["animeAId"] = matchupA.id
                        data["animeATitle"] = matchupA.title
                        data["animeAPoster"] = matchupA.posterUrl
                    }
                    if (matchupB != null) {
                        data["animeBId"] = matchupB.id
                        data["animeBTitle"] = matchupB.title
                        data["animeBPoster"] = matchupB.posterUrl
                    }
                    data["votesA"] = 0L
                    data["votesB"] = 0L
                }

                "tier_list" -> {
                    data["tierRows"] = tierRows.map { row ->
                        hashMapOf<String, Any>(
                            "label" to row.label,
                            "animeIds" to row.animeIds,
                            "animeTitles" to row.animeTitles,
                            "animePosters" to row.animePosters
                        )
                    }
                }
            }
            val ref = db.collection("posts").add(data).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "posts")
            Result.failure(e)
        }
    }

    /**
     * Author edit of an existing post (1.4.2). The rules' author branch
     * allows changing ONLY title/body/type/animeId/animeTitle/posterUrl/
     * tierRows/pollOptions/updatedAt with every counter frozen — so this
     * writes exactly those fields and never touches upCount, downCount,
     * commentCount or the builder counters. Matchup sides are NOT in the
     * allowed set, so they stay immutable. [clearAttachment] removes the
     * attached-anime fields from a text post.
     */
    suspend fun updatePost(
        postId: String,
        type: String,
        title: String,
        body: String,
        anime: Anime?,
        clearAttachment: Boolean,
        pollOptions: List<String> = emptyList(),
        tierRows: List<TierRow> = emptyList()
    ): Result<Unit> {
        return try {
            val updates = hashMapOf<String, Any>(
                "title" to title.trim(),
                "body" to body.trim(),
                "type" to type,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            when (type) {
                "poll" -> {
                    updates["pollOptions"] = pollOptions
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                }

                "tier_list" -> {
                    updates["tierRows"] = tierRows.map { row ->
                        hashMapOf<String, Any>(
                            "label" to row.label,
                            "animeIds" to row.animeIds,
                            "animeTitles" to row.animeTitles,
                            "animePosters" to row.animePosters
                        )
                    }
                }

                "matchup" -> Unit // sides are immutable under the rules

                else -> {
                    if (anime != null) {
                        updates["animeId"] = anime.id
                        updates["animeTitle"] = anime.title
                        updates["posterUrl"] = anime.posterUrl
                    } else if (clearAttachment) {
                        updates["animeId"] = FieldValue.delete()
                        updates["animeTitle"] = FieldValue.delete()
                        updates["posterUrl"] = FieldValue.delete()
                    }
                }
            }
            db.collection("posts").document(postId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "posts/$postId")
            Result.failure(e)
        }
    }

    /**
     * Poll / matchup voting. Tapping the current choice again removes the
     * vote; tapping another choice moves it.
     *
     * READ-FREE BY NECESSITY (2.0.3): this used to run a transaction that
     * first READ the pollVotes doc — but the rules' `allow get` on the
     * vote collections checks `existing().userId == request.auth.uid`,
     * and for a vote doc that does not exist yet `existing()` is null, so
     * the read is PERMISSION_DENIED (verified live via REST: an owner's
     * GET of their own missing vote doc returns 403 in postVotes,
     * pollVotes and commentVotes alike). The transaction therefore
     * failed for every first-time voter and NO poll/matchup vote ever
     * landed. The current choice is now supplied by the caller from the
     * per-doc snapshot listeners ([observeUserPollVotes] — the only read
     * path the rules leave open) and the vote is applied as one atomic
     * batch of writes, each of which the rules evaluate on its own doc:
     * create/update/delete of the caller's own vote doc plus the post's
     * counter-only ±1 update branch. If the caller's state is stale the
     * batch is denied atomically (counters never drift) and the next
     * listener refresh resyncs the caller.
     */
    suspend fun castBuilderVote(
        postId: String,
        uid: String,
        choice: String,
        fieldForChoice: Map<String, String>,
        currentChoice: String?
    ): Result<BuilderVoteChange> {
        return try {
            val voteRef = db.collection("pollVotes").document("${postId}_$uid")
            val postRef = db.collection("posts").document(postId)
            val target = if (currentChoice == choice) null else choice
            val targetField = target?.let {
                fieldForChoice[it]
                    ?: throw IllegalArgumentException("Unknown builder vote choice: $it")
            }
            val batch = db.batch()
            if (currentChoice != null) {
                fieldForChoice[currentChoice]?.let { field ->
                    batch.update(postRef, field, FieldValue.increment(-1L))
                }
            }
            if (targetField != null) {
                batch.update(postRef, targetField, FieldValue.increment(1L))
            }
            val change = when {
                target == null -> {
                    batch.delete(voteRef)
                    BuilderVoteChange.REMOVED
                }
                currentChoice == null -> {
                    batch.set(
                        voteRef,
                        PollVote(postId = postId, userId = uid, choice = target)
                    )
                    BuilderVoteChange.CREATED
                }
                else -> {
                    // Rules update branch: only {choice, updatedAt} may
                    // change and createdAt must stay — a fresh set()
                    // would move createdAt and be denied.
                    batch.update(
                        voteRef,
                        mapOf(
                            "choice" to target,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    BuilderVoteChange.CHANGED
                }
            }
            batch.commit().await()
            Result.success(change)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "pollVotes")
            Result.failure(e)
        }
    }

    /**
     * Tapping an arrow: same direction again removes the vote, the opposite
     * direction switches it. Counts move in the same atomic batch.
     *
     * READ-FREE BY NECESSITY (2.0.3): like [castBuilderVote], this used to
     * open a transaction by reading the postVotes doc — and the rules deny
     * GET of a not-yet-existing vote doc (their get rule reads
     * `existing().userId` on a null resource; verified live: 403 for the
     * owner's own missing doc). Every first vote therefore failed and no
     * post ever accumulated a single up/down vote. [currentValue] is the
     * caller's listener-known vote (see [observeUserVotes]); the batch
     * writes only docs whose rules evaluate standalone — the caller's own
     * vote doc and the post's counter-only ±1 branch — so a stale
     * [currentValue] can only get the batch denied atomically, never
     * corrupt the counters.
     */
    suspend fun castVote(
        postId: String,
        uid: String,
        direction: Int,
        currentValue: Int
    ): Result<PostVoteChange> {
        return try {
            val voteRef = db.collection("postVotes").document("${postId}_$uid")
            val postRef = db.collection("posts").document(postId)
            val current = currentValue
            val target = if (current == direction) 0 else direction
            var upDelta = 0L
            var downDelta = 0L
            if (current == 1) upDelta -= 1
            if (current == -1) downDelta -= 1
            if (target == 1) upDelta += 1
            if (target == -1) downDelta += 1
            val batch = db.batch()
            if (upDelta != 0L) {
                batch.update(postRef, "upCount", FieldValue.increment(upDelta))
            }
            if (downDelta != 0L) {
                batch.update(postRef, "downCount", FieldValue.increment(downDelta))
            }
            when {
                target == 0 -> batch.delete(voteRef)
                current == 0 -> batch.set(
                    voteRef,
                    PostVote(postId = postId, userId = uid, value = target.toLong())
                )
                else -> {
                    // Rules update branch: only {value, updatedAt} may
                    // change and createdAt must stay — a fresh set()
                    // would move createdAt and be denied.
                    batch.update(
                        voteRef,
                        mapOf(
                            "value" to target.toLong(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            val change = when {
                target == 1 && current == 0 -> PostVoteChange.ADDED_UP
                target == 1 && current == -1 -> PostVoteChange.SWITCHED_TO_UP
                else -> PostVoteChange.OTHER
            }
            Result.success(change)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "postVotes")
            Result.failure(e)
        }
    }

    /**
     * Adds a comment, or a one-level reply when [parentId] is the id of a
     * top-level comment (rules v6). Written as a field map so parentId is
     * only present on replies (a null/blank parentId key would fail the
     * validator); likeCount always starts at 0. The post's commentCount
     * moves in the same batch, for replies too.
     */
    /** Returns the new comment's id on success. */
    suspend fun addComment(
        postId: String,
        uid: String,
        body: String,
        parentId: String? = null
    ): Result<String> {
        return try {
            val identity = authorIdentity(uid)
            val postRef = db.collection("posts").document(postId)
            val commentRef = postRef.collection("comments").document()
            val data = hashMapOf<String, Any>(
                "authorId" to uid,
                "authorName" to identity.name,
                "authorPhotoUrl" to identity.photoUrl,
                "body" to body.trim(),
                "likeCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (!parentId.isNullOrBlank()) {
                data["parentId"] = parentId
            }
            val batch = db.batch()
            batch.set(commentRef, data)
            batch.update(postRef, "commentCount", FieldValue.increment(1))
            batch.commit().await()
            Result.success(commentRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "posts/$postId/comments")
            Result.failure(e)
        }
    }

    /**
     * Deletes a comment. Deleting a TOP-LEVEL comment also deletes its
     * replies (they would otherwise be orphaned — replies are one level,
     * so a single parentId query finds them all).
     *
     * AUDIT FIX (1.4.4): this batch used to also decrement the post's
     * commentCount — but the rules' counter-update branch only allows a
     * commentCount delta of 0..+1 (decreases are denied) and the author
     * branch freezes counters, so the whole atomic batch was denied for
     * non-admins and the comment was never deleted at all. The batch now
     * only deletes; the post's commentCount can drift high after deletes
     * until the rules allow a negative delta (rules-side constraint,
     * flagged to the project owner). The detail screen counts the real
     * comments list, so its header stays exact.
     */
    suspend fun deleteComment(postId: String, commentId: String): Result<Unit> {
        return try {
            val postRef = db.collection("posts").document(postId)
            val commentsRef = postRef.collection("comments")
            val target = commentsRef.document(commentId).get().await()
            val isTopLevel = target.exists() &&
                target.getString("parentId").isNullOrBlank()
            val replies = if (isTopLevel) {
                commentsRef.whereEqualTo("parentId", commentId).get().await().documents
            } else {
                emptyList()
            }
            val batch = db.batch()
            batch.delete(commentsRef.document(commentId))
            replies.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "posts/$postId/comments")
            Result.failure(e)
        }
    }

    /**
     * Comment like toggle (rules v6): liking creates the
     * commentVotes/{postId}_{commentId}_{uid} doc (value 1) and increments
     * the comment's likeCount in the same atomic batch; unliking deletes
     * the doc and decrements. The counter-only ±1 comment update branch is
     * exactly what this batch performs.
     *
     * READ-FREE BY NECESSITY (2.0.3): the old transaction first read the
     * commentVotes doc, and the rules deny GET of a not-yet-existing vote
     * doc (see [castVote]) — so no comment could ever be liked.
     * [currentlyLiked] comes from the caller's per-doc listeners
     * ([observeLikedComments]).
     */
    /** Returns true when the comment is now liked, false when unliked. */
    suspend fun toggleCommentLike(
        postId: String,
        commentId: String,
        uid: String,
        currentlyLiked: Boolean
    ): Result<Boolean> {
        return try {
            val voteRef = db.collection("commentVotes")
                .document("${postId}_${commentId}_$uid")
            val commentRef = db.collection("posts").document(postId)
                .collection("comments").document(commentId)
            val batch = db.batch()
            if (currentlyLiked) {
                batch.delete(voteRef)
                batch.update(commentRef, "likeCount", FieldValue.increment(-1L))
            } else {
                batch.set(
                    voteRef,
                    CommentVote(
                        postId = postId,
                        commentId = commentId,
                        userId = uid,
                        value = 1L
                    )
                )
                batch.update(commentRef, "likeCount", FieldValue.increment(1L))
            }
            batch.commit().await()
            Result.success(!currentlyLiked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "commentVotes")
            Result.failure(e)
        }
    }

    /**
     * Which of [commentIds] the user has liked. The rules deny LIST on
     * commentVotes (own-doc GET only), so this keeps one snapshot listener
     * per visible comment's vote doc and emits the liked id set.
     */
    fun observeLikedComments(
        postId: String,
        uid: String,
        commentIds: List<String>
    ): Flow<Set<String>> = callbackFlow {
        if (uid.isBlank() || commentIds.isEmpty()) {
            trySend(emptySet())
            close()
            return@callbackFlow
        }
        val liked = mutableSetOf<String>()
        val registrations = commentIds.map { commentId ->
            db.collection("commentVotes")
                .document("${postId}_${commentId}_$uid")
                .addSnapshotListener { snap, _ ->
                    if (snap != null && snap.exists()) {
                        liked.add(commentId)
                    } else {
                        liked.remove(commentId)
                    }
                    trySend(liked.toSet())
                }
        }
        awaitClose { registrations.forEach { it.remove() } }
    }

    // ---------------------------------------------------------------
    // Episode comments (1.4.7): episodes/{episodeId}/comments/{id}.
    // Same contract as post comments — rules v12 mirrors the posts
    // comments block inside episodes. Like votes reuse the shared
    // commentVotes collection with the EPISODE id in the postId slot
    // (doc id {episodeId}_{commentId}_{uid}), so no new collection or
    // rules block is needed for them. Unlike post comments there is
    // NO counter to maintain on the parent doc: episode docs are
    // admin-write-only, and the player header counts the loaded list.
    // ---------------------------------------------------------------

    /** Newest first (the player shows the latest opinions at the top). */
    fun observeEpisodeComments(episodeId: String): Flow<List<EpisodeComment>> = flow {
        emitAll(
            db.collection("episodes").document(episodeId).collection("comments")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        EpisodeComment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .reportErrors("episodes/$episodeId/comments", OperationType.LIST)
        )
    }

    /**
     * Adds an episode comment, or a one-level reply when [parentId] is
     * the id of a top-level comment. Field map mirrors [addComment]:
     * parentId is only present on replies, likeCount always starts at 0.
     */
    /** Returns the new comment's id on success. */
    suspend fun addEpisodeComment(
        episodeId: String,
        uid: String,
        body: String,
        parentId: String? = null
    ): Result<String> {
        return try {
            val identity = authorIdentity(uid)
            val commentRef = db.collection("episodes").document(episodeId)
                .collection("comments").document()
            val data = hashMapOf<String, Any>(
                "authorId" to uid,
                "authorName" to identity.name,
                "authorPhotoUrl" to identity.photoUrl,
                "body" to body.trim(),
                "likeCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (!parentId.isNullOrBlank()) {
                data["parentId"] = parentId
            }
            commentRef.set(data).await()
            Result.success(commentRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "episodes/$episodeId/comments")
            Result.failure(e)
        }
    }

    /**
     * Deletes an episode comment. Deleting a TOP-LEVEL comment also
     * deletes its replies — the same cascade as [deleteComment].
     */
    suspend fun deleteEpisodeComment(episodeId: String, commentId: String): Result<Unit> {
        return try {
            val commentsRef = db.collection("episodes").document(episodeId)
                .collection("comments")
            val target = commentsRef.document(commentId).get().await()
            val isTopLevel = target.exists() &&
                target.getString("parentId").isNullOrBlank()
            val replies = if (isTopLevel) {
                commentsRef.whereEqualTo("parentId", commentId).get().await().documents
            } else {
                emptyList()
            }
            val batch = db.batch()
            batch.delete(commentsRef.document(commentId))
            replies.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "episodes/$episodeId/comments")
            Result.failure(e)
        }
    }

    /**
     * Episode-comment like toggle: the same read-free batch as
     * [toggleCommentLike] — the vote doc is created/deleted and the
     * comment's likeCount moves ±1 in the same atomic batch. The vote
     * doc's postId field carries the episode id here. [currentlyLiked]
     * comes from the caller's per-doc listeners
     * ([observeLikedEpisodeComments]); reading the vote doc first would
     * be denied for a first-time liker (see [castVote]).
     */
    /** Returns true when the comment is now liked, false when unliked. */
    suspend fun toggleEpisodeCommentLike(
        episodeId: String,
        commentId: String,
        uid: String,
        currentlyLiked: Boolean
    ): Result<Boolean> {
        return try {
            val voteRef = db.collection("commentVotes")
                .document("${episodeId}_${commentId}_$uid")
            val commentRef = db.collection("episodes").document(episodeId)
                .collection("comments").document(commentId)
            val batch = db.batch()
            if (currentlyLiked) {
                batch.delete(voteRef)
                batch.update(commentRef, "likeCount", FieldValue.increment(-1L))
            } else {
                batch.set(
                    voteRef,
                    CommentVote(
                        postId = episodeId,
                        commentId = commentId,
                        userId = uid,
                        value = 1L
                    )
                )
                batch.update(commentRef, "likeCount", FieldValue.increment(1L))
            }
            batch.commit().await()
            Result.success(!currentlyLiked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "commentVotes")
            Result.failure(e)
        }
    }

    /**
     * Which of [commentIds] on this episode the user has liked. Same
     * constraint as [observeLikedComments]: the rules deny LIST on
     * commentVotes, so this listens to each own vote doc directly.
     */
    fun observeLikedEpisodeComments(
        episodeId: String,
        uid: String,
        commentIds: List<String>
    ): Flow<Set<String>> = callbackFlow {
        if (uid.isBlank() || commentIds.isEmpty()) {
            trySend(emptySet())
            close()
            return@callbackFlow
        }
        val liked = mutableSetOf<String>()
        val registrations = commentIds.map { commentId ->
            db.collection("commentVotes")
                .document("${episodeId}_${commentId}_$uid")
                .addSnapshotListener { snap, _ ->
                    if (snap != null && snap.exists()) {
                        liked.add(commentId)
                    } else {
                        liked.remove(commentId)
                    }
                    trySend(liked.toSet())
                }
        }
        awaitClose { registrations.forEach { it.remove() } }
    }

    suspend fun setPinned(postId: String, pinned: Boolean): Result<Unit> {
        return try {
            db.collection("posts").document(postId)
                .update(
                    mapOf(
                        "pinned" to pinned,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "posts/$postId")
            Result.failure(e)
        }
    }

    /**
     * Deletes the post together with its comments.
     *
     * FIX (2.0.3): this used to also query postVotes/pollVotes by postId
     * to delete the vote docs — but the rules set `allow list: if false`
     * on both collections with no exceptions, so those queries were
     * PERMISSION_DENIED and the whole delete failed: authors and admins
     * could not delete any post at all. Vote docs are now left orphaned
     * (they are keyed by the deleted post's id, are only ever read back
     * per-doc for posts that exist, and can never collide with a future
     * post's auto-id). Removing them would need a rules change or an
     * admin-side cleanup job.
     */
    suspend fun deletePost(postId: String): Result<Unit> {
        return try {
            val postRef = db.collection("posts").document(postId)
            val comments = postRef.collection("comments").get().await()
            val refs = comments.documents.map { it.reference }
            refs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }
            postRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "posts/$postId")
            Result.failure(e)
        }
    }
}
