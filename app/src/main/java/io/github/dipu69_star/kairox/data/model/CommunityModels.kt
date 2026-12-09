package io.github.dipu69_star.kairox.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/** The ten Community post types: seven text types plus the poll / matchup / tier-list builders. */
val COMMUNITY_POST_TYPES: List<Pair<String, String>> = listOf(
    "general" to "General",
    "question" to "Question",
    "discussion" to "Discussion",
    "suggestion" to "Suggestion",
    "feedback" to "Feedback",
    "seasonal" to "Seasonal",
    "recommend" to "Recommend",
    "poll" to "Poll",
    "matchup" to "Matchup",
    "tier_list" to "Tier list"
)

/** Post types whose content is built by a dedicated composer mode (not free text + one attachment). */
val COMMUNITY_BUILDER_TYPES: Set<String> = setOf("poll", "matchup", "tier_list")

/** Body length cap for comments — mirrors isValidComment in the rules (body 1..1000 chars). */
const val COMMENT_BODY_MAX_CHARS = 1000
/** One row of a tier-list post: parallel arrays (ids / titles / posters in the same order). */
@Keep
@IgnoreExtraProperties
data class TierRow(
    val label: String = "",
    val animeIds: List<String> = emptyList(),
    val animeTitles: List<String> = emptyList(),
    val animePosters: List<String> = emptyList()
)

/** Maps a builder-vote choice to the counter field on the post doc. */
fun CommunityPost.builderFieldMap(): Map<String, String> = when (type) {
    "poll" -> pollOptions.indices.associate { index -> index.toString() to "pollCount$index" }
    "matchup" -> mapOf("a" to "votesA", "b" to "votesB")
    else -> emptyMap()
}

fun communityPostTypeLabel(type: String): String =
    COMMUNITY_POST_TYPES.firstOrNull { it.first == type }?.second ?: "General"

@Keep
@IgnoreExtraProperties
data class CommunityPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorPhotoUrl: String = "",
    val authorRole: String = "user",
    val type: String = "general",
    val title: String = "",
    val body: String = "",
    val animeId: String = "",
    val animeTitle: String = "",
    val posterUrl: String = "",
    // Poll builder fields (type == "poll"): the options plus one counter per
    // option. Only pollCount0..pollCount{n-1} are written, for n options.
    val pollOptions: List<String> = emptyList(),
    val pollCount0: Long = 0L,
    val pollCount1: Long = 0L,
    val pollCount2: Long = 0L,
    val pollCount3: Long = 0L,
    // Matchup builder fields (type == "matchup"): two catalog titles going head to head.
    val animeAId: String = "",
    val animeATitle: String = "",
    val animeAPoster: String = "",
    val animeBId: String = "",
    val animeBTitle: String = "",
    val animeBPoster: String = "",
    val votesA: Long = 0L,
    val votesB: Long = 0L,
    // Tier-list builder field (type == "tier_list"): S/A/B/C/D rows of catalog titles.
    val tierRows: List<TierRow> = emptyList(),
    val pinned: Boolean = false,
    val upCount: Long = 0L,
    val downCount: Long = 0L,
    val commentCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val score: Long get() = upCount - downCount

    /** Vote counter per poll option, trimmed to the options that exist. */
    val pollCounts: List<Long>
        get() = listOf(pollCount0, pollCount1, pollCount2, pollCount3).take(pollOptions.size)

    val pollTotalVotes: Long get() = pollCounts.sum()

    val matchupTotalVotes: Long get() = votesA + votesB
}

@Keep
@IgnoreExtraProperties
data class PostComment(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorPhotoUrl: String = "",
    val body: String = "",
    // Rules v6: replies are ONE level — parentId holds the TOP-LEVEL
    // comment's id; blank = top-level comment. likeCount starts at 0 and
    // only ever moves via the counter-only like/unlike transactions.
    val parentId: String = "",
    val likeCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

/**
 * A comment on one episode (1.4.7): episodes/{episodeId}/comments/{commentId}.
 * Same field shape as [PostComment] — rules v12 mirrors the posts comments
 * block inside episodes. Likes ride the shared commentVotes collection with
 * the EPISODE id in the postId slot (doc id {episodeId}_{commentId}_{uid}).
 */
@Keep
@IgnoreExtraProperties
data class EpisodeComment(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorPhotoUrl: String = "",
    val body: String = "",
    // parentId is written for future one-level replies (same convention as
    // post comments); the 1.4.7 UI renders a flat newest-first list.
    val parentId: String = "",
    val likeCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

/** One doc per user per comment: commentVotes/{postId}_{commentId}_{uid}, value always 1. */
@Keep
@IgnoreExtraProperties
data class CommentVote(
    @DocumentId val id: String = "",
    val postId: String = "",
    val commentId: String = "",
    val userId: String = "",
    val value: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/** One doc per user per post: postVotes/{postId}_{uid}. */
@Keep
@IgnoreExtraProperties
data class PostVote(
    @DocumentId val id: String = "",
    val postId: String = "",
    val userId: String = "",
    val value: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * One doc per user per post: pollVotes/{postId}_{uid}.
 * choice is "0".."3" for polls and "a"/"b" for matchups.
 */
@Keep
@IgnoreExtraProperties
data class PollVote(
    @DocumentId val id: String = "",
    val postId: String = "",
    val userId: String = "",
    val choice: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
