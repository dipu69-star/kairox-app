package io.github.dipu69_star.kairox.data

import com.google.firebase.Timestamp
import io.github.dipu69_star.kairox.data.model.CommunityPost
import io.github.dipu69_star.kairox.data.model.TierRow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import io.github.dipu69_star.kairox.data.model.Anime as FsAnime
import io.github.dipu69_star.kairox.data.model.Episode as FsEpisode

/**
 * UI-facing models for the KaiRox (AnimeX-theme) screens. These replace the
 * theme preview's SampleData: every instance is mapped from a real Firestore
 * document by the mappers below, so the screens render the live catalog on
 * project kairox-782bb. IDs are Firestore document IDs (String).
 */

data class Anime(
    val id: String,
    val title: String,
    val jpTitle: String,
    val year: Int,
    val rating: Double,
    val genres: List<String>,
    val type: String, // TV / Movie / …
    val status: String, // Ongoing / Completed / …
    val studio: String,
    val season: String,
    val episodes: Int,
    val synopsis: String,
    val sub: Boolean = true,
    val dub: Boolean = false,
    val hueA: Long,
    val hueB: Long,
    val posterUrl: String = "",
    val bannerUrl: String = "",
    val featured: Boolean = false,
    val trending: Boolean = false,
    val popular: Boolean = false,
    val popularity: Double = 0.0,
    val ageRating: String = "",
    val airDay: Int? = null, // 0 = Sunday … 6 = Saturday
    val airTime: String = "",
    val createdAtSec: Long = 0L,
)

data class Episode(
    val id: String,
    val number: Int,
    val seasonNumber: Int,
    val seasonId: String,
    val title: String,
    val durationMin: Int,
    val filler: Boolean = false,
    val sub: Boolean = true,
    val dub: Boolean = false,
    val thumbnailUrl: String = "",
    val streamUrl: String = "",
    val audioLanguages: List<String> = emptyList(),
    val introStartSec: Long = 0L,
    val introEndSec: Long = 0L,
    val outroStartSec: Long = 0L,
)

/** Gradient palettes used when a title has no poster art (or while it loads). */
private val HuePalettes: List<Pair<Long, Long>> = listOf(
    0xFF7C2D12L to 0xFF0F172AL,
    0xFF134E4AL to 0xFF7F1D1DL,
    0xFF312E81L to 0xFF831843L,
    0xFF0369A1L to 0xFFF59E0BL,
    0xFFF97316L to 0xFF1E3A8AL,
    0xFF111827L to 0xFF991B1BL,
    0xFFB45309L to 0xFF374151L,
    0xFF065F46L to 0xFFF9A8D4L,
    0xFF9A3412L to 0xFF111827L,
    0xFF4C1D95L to 0xFF0EA5E9L,
    0xFF0F766EL to 0xFFE7E5E4L,
    0xFF1E40AFL to 0xFF78716CL,
    0xFF2563EBL to 0xFFF472B6L,
    0xFF16A34AL to 0xFFFACC15L,
    0xFF7C3AEDL to 0xFF22D3EEL,
    0xFF334155L to 0xFF38BDF8L,
)

fun huesFor(title: String): Pair<Long, Long> =
    HuePalettes[abs(title.hashCode()) % HuePalettes.size]

private fun displayStatus(raw: String): String = when (raw.trim().lowercase()) {
    "ongoing", "airing" -> "Ongoing"
    "completed", "finished" -> "Completed"
    "upcoming" -> "Upcoming"
    "" -> "Ongoing"
    else -> raw.trim().replaceFirstChar { it.uppercase() }
}

fun FsAnime.toUiAnime(): Anime {
    val (ha, hb) = huesFor(title)
    return Anime(
        id = id,
        title = title.ifBlank { "Untitled" },
        jpTitle = alternateTitle,
        year = releaseYear.toInt(),
        rating = rating,
        genres = genreNames,
        type = type.ifBlank { "TV" },
        status = displayStatus(status),
        studio = "",
        season = "",
        episodes = episodeCount.toInt(),
        synopsis = synopsis,
        sub = true,
        dub = false,
        hueA = ha,
        hueB = hb,
        posterUrl = posterUrl,
        bannerUrl = bannerUrl,
        featured = featured,
        trending = trending,
        popular = popular,
        popularity = popularityScore.toDouble(),
        ageRating = ageRating,
        airDay = airDay?.toInt(),
        airTime = airTime,
        createdAtSec = createdAt?.seconds ?: 0L,
    )
}

fun FsEpisode.toUiEpisode(): Episode {
    val langs = audioLanguages.map { it.lowercase() }
    val dub = langs.any { it.startsWith("en") } ||
        audioType.contains("dub", ignoreCase = true)
    val sub = subtitleType.isNotBlank() &&
        !subtitleType.equals("none", ignoreCase = true) &&
        !subtitleType.equals("off", ignoreCase = true) ||
        langs.any { it.startsWith("ja") }
    return Episode(
        id = id,
        number = episodeNumber.toInt(),
        seasonNumber = seasonNumber.toInt(),
        seasonId = seasonId,
        title = title.ifBlank { "Episode ${episodeNumber}" },
        durationMin = if (durationSeconds > 0) (durationSeconds / 60).toInt() else 24,
        filler = false,
        sub = sub,
        dub = dub,
        thumbnailUrl = thumbnailUrl,
        streamUrl = bestStreamUrl,
        audioLanguages = audioLanguages,
        introStartSec = introStartSec ?: 0L,
        introEndSec = introEndSec ?: 0L,
        outroStartSec = outroStartSec ?: 0L,
    )
}

// ---------------------------------------------------------------------------
// Community
// ---------------------------------------------------------------------------

data class MatchupSide(val id: String, val title: String, val posterUrl: String)

data class TierRowUi(val label: String, val ids: List<String>, val titles: List<String>, val posters: List<String>)

data class Post(
    val id: String,
    val author: String,
    val authorId: String,
    val authorPhotoUrl: String = "",
    val handle: String,
    val time: String,
    val type: String = "general",
    val title: String,
    val text: String,
    val animeId: String? = null,
    val animeTitle: String = "",
    val posterUrl: String = "",
    val kind: String = "text", // text / image / poll / matchup / tier_list
    val likes: Int = 0,
    val dislikes: Int = 0,
    val comments: Int = 0,
    val pinned: Boolean = false,
    val pollOptions: List<String> = emptyList(),
    val pollVotes: List<Int> = emptyList(),
    val sideA: MatchupSide? = null,
    val sideB: MatchupSide? = null,
    val votesA: Int = 0,
    val votesB: Int = 0,
    val tierRows: List<TierRowUi> = emptyList(),
)

fun relTime(ts: Timestamp?): String {
    if (ts == null) return ""
    val diffMs = System.currentTimeMillis() - ts.toDate().time
    if (diffMs < 60_000) return "now"
    val mins = diffMs / 60_000
    if (mins < 60) return "${mins}m"
    val hours = mins / 60
    if (hours < 24) return "${hours}h"
    val days = hours / 24
    if (days < 7) return "${days}d"
    return SimpleDateFormat("d MMM", Locale.US).format(Date(ts.toDate().time))
}

fun CommunityPost.toUiPost(): Post {
    val kind = when (type) {
        "poll" -> "poll"
        "matchup" -> "matchup"
        "tier_list" -> "tier_list"
        else -> if (animeId.isNotBlank()) "image" else "text"
    }
    val text = when {
        title.isNotBlank() && body.isNotBlank() -> "$title\n$body"
        title.isNotBlank() -> title
        else -> body
    }
    return Post(
        id = id,
        author = authorName.ifBlank { "Anime Fan" },
        authorId = authorId,
        authorPhotoUrl = authorPhotoUrl,
        handle = "",
        time = relTime(createdAt),
        title = title,
        type = type,
        text = text,
        animeId = animeId.ifBlank { null },
        animeTitle = animeTitle,
        posterUrl = posterUrl,
        kind = kind,
        likes = upCount.toInt(),
        dislikes = downCount.toInt(),
        comments = commentCount.toInt(),
        pinned = pinned,
        pollOptions = pollOptions,
        pollVotes = pollCounts.map { it.toInt() },
        sideA = if (animeAId.isNotBlank()) MatchupSide(animeAId, animeATitle, animeAPoster) else null,
        sideB = if (animeBId.isNotBlank()) MatchupSide(animeBId, animeBTitle, animeBPoster) else null,
        votesA = votesA.toInt(),
        votesB = votesB.toInt(),
        tierRows = tierRows.map { TierRowUi(it.label, it.animeIds, it.animeTitles, it.animePosters) },
    )
}

fun TierRow.toUiTierRow(): TierRowUi = TierRowUi(label, animeIds, animeTitles, animePosters)

// ---------------------------------------------------------------------------
// Chat / rooms / shop / notifications
// ---------------------------------------------------------------------------

data class ChatMsg(
    val id: String,
    val author: String,
    val authorId: String = "",
    val text: String,
    val time: String,
    val mine: Boolean = false,
    val gif: Boolean = false,
    val replyTo: String? = null,
)

data class Room(
    val id: String,
    val name: String,
    val animeId: String,
    val animeTitle: String,
    val posterUrl: String,
    val members: Int,
    val isPrivate: Boolean,
    val host: String,
    val hostId: String,
    val code: String,
    val episodeId: String,
    val episodeNumber: Int,
    val isPlaying: Boolean,
)

data class ShopItem(
    val id: String,
    val name: String,
    val kind: String,
    val price: Int,
    val hueA: Long,
    val hueB: Long,
)

data class AppNotification(
    val id: String,
    val kind: String,
    val title: String,
    val body: String,
    val time: String,
    val postId: String = "",
    val read: Boolean = false,
)

fun io.github.dipu69_star.kairox.data.model.AppNotification.toUiNotification(): AppNotification {
    val (t, b) = when (type) {
        "post_upvote" -> "Your post got an upvote" to (preview.ifBlank { "$actorName upvoted your post." })
        "post_comment" -> "New comment on your post" to (preview.ifBlank { "$actorName commented on your post." })
        "comment_reply" -> "New reply to your comment" to (preview.ifBlank { "$actorName replied to your comment." })
        "comment_like" -> "Your comment got a like" to (preview.ifBlank { "$actorName liked your comment." })
        "poll_vote" -> "New vote on your poll" to (preview.ifBlank { "$actorName voted in your poll." })
        else -> "Notification" to preview.ifBlank { actorName }
    }
    return AppNotification(
        id = id,
        kind = type,
        title = t,
        body = b,
        time = relTime(createdAt),
        postId = postId,
        read = read,
    )
}
