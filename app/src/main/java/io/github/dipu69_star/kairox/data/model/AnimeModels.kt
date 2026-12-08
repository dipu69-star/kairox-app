package io.github.dipu69_star.kairox.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ThemeMode(val serialized: String, val label: String) {
    DARK("dark", "Dark (KaiRox Obsidian)"),
    LIGHT("light", "Light"),
    SYSTEM("system", "System Default");

    companion object {
        fun fromSerialized(raw: String?): ThemeMode =
            entries.firstOrNull { it.serialized.equals(raw, ignoreCase = true) } ?: DARK
    }
}

enum class WatchlistStatus(val serialized: String, val label: String) {
    WATCHING("watching", "Watching"),
    PLAN_TO_WATCH("plan_to_watch", "Plan to Watch"),
    COMPLETED("completed", "Completed");

    companion object {
        fun fromSerialized(raw: String?): WatchlistStatus =
            entries.firstOrNull { it.serialized.equals(raw, ignoreCase = true) } ?: PLAN_TO_WATCH
    }
}

@Keep
@IgnoreExtraProperties
data class Anime(
    @DocumentId val id: String = "",
    val title: String = "",
    val alternateTitle: String = "",
    val synopsis: String = "",
    val posterUrl: String = "",
    val bannerUrl: String = "",
    val releaseYear: Long = 0L,
    val status: String = "ongoing",
    // Optional catalog metadata written by the admin panel (Phase 3). Blank = not set;
    // badges render only when these are populated. Never derived from other fields.
    val type: String = "",
    val ageRating: String = "",
    // Optional weekly simulcast slot written by the admin panel (Schedule
    // screen). airDay follows the panel convention 0 = Sunday .. 6 = Saturday;
    // null = not set. airTime is a free-text "HH:mm"-style label, blank = none.
    val airDay: Int? = null,
    val airTime: String = "",
    val rating: Double = 0.0,
    val popularityScore: Long = 0L,
    val episodeCount: Long = 0L,
    val featured: Boolean = false,
    val trending: Boolean = false,
    val popular: Boolean = false,
    val published: Boolean = true,
    val genreIds: List<String> = emptyList(),
    val genreNames: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Genre(
    @DocumentId val id: String = "",
    val name: String = "",
    val slug: String = "",
    val description: String = "",
    val imageUrl: String = "",
    val accentColor: String = "",
    val sortOrder: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Season(
    @DocumentId val id: String = "",
    val animeId: String = "",
    val seasonNumber: Long = 1L,
    val title: String = "",
    val episodeCount: Long = 0L,
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Episode(
    @DocumentId val id: String = "",
    val animeId: String = "",
    val seasonId: String = "",
    val animeTitle: String = "",
    val seasonNumber: Long = 1L,
    val episodeNumber: Long = 1L,
    val title: String = "",
    val synopsis: String = "",
    val thumbnailUrl: String = "",
    val hlsUrl: String = "",
    val videoUrl: String = "",
    // Catalog programme metadata (written per episode since the expansion
    // waves): "dub"/"sub" audio classification and subtitle kind
    // ("embedded"/"hardsub"/"none"). Blank = not recorded. Used by the
    // details screen's language/subtitle availability rows — never derived.
    val audioType: String = "",
    // Real audio language codes probed from the file itself (e.g.
    // ["hin","eng","jpn"]), written by the catalog programme for
    // multi-audio episodes. Empty = not probed. The details screen lists
    // these languages in its Audio availability row.
    val audioLanguages: List<String> = emptyList(),
    val subtitleType: String = "",
    val durationSeconds: Long = 0L,
    val introStartSec: Long? = null,
    val introEndSec: Long? = null,
    val outroStartSec: Long? = null,
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val bestStreamUrl: String
        get() = hlsUrl.ifBlank { videoUrl }
}

@Keep
@IgnoreExtraProperties
data class VideoAsset(
    @DocumentId val id: String = "",
    val episodeId: String = "",
    val animeId: String = "",
    val qualityLabel: String = "",
    val resolutionHeight: Long = 0L,
    val hlsUrl: String = "",
    val streamUrl: String = "",
    val mimeType: String = "application/x-mpegURL",
    val status: String = "ready",
    val bitrateKbps: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val bestUrl: String
        get() = hlsUrl.ifBlank { streamUrl }
}

@Keep
@IgnoreExtraProperties
data class SubtitleTrack(
    @DocumentId val id: String = "",
    val episodeId: String = "",
    val languageCode: String = "",
    val label: String = "",
    val url: String = "",
    val mimeType: String = "text/vtt",
    val defaultTrack: Boolean = false,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val role: String = "user",
    val preferredQuality: String = "Auto",
    val preferredSubtitleLang: String = "off",
    val autoPlayNext: Boolean = true,
    val themeMode: String = "dark",
    // Profile customization (rules v5+): all optional, blank = not set.
    // accentKey picks one of the preset gradients in ProfileAccents.
    val bio: String = "",
    val bannerUrl: String = "",
    val accentKey: String = "",
    // Gallery-picked profile images (1.4.4, rules v8): Base64 JPEG stored
    // on the profile doc itself (no Firebase Storage in this project).
    // photoData is capped at 160000 chars and bannerData at 400000 chars
    // by the rules; the picker encodes well under those caps. Display
    // priority is data > URL > initial/accent fallback. These must NEVER
    // be copied into Community authorPhotoUrl (capped at 1000 chars).
    val photoData: String = "",
    val bannerData: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchHistoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val animeId: String = "",
    val episodeId: String = "",
    val animeTitle: String = "",
    val episodeTitle: String = "",
    val episodeNumber: Long = 1L,
    val seasonNumber: Long = 1L,
    val posterUrl: String = "",
    val thumbnailUrl: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val progressPercent: Long = 0L,
    val completed: Boolean = false,
    @ServerTimestamp val lastWatchedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchlistEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val animeId: String = "",
    val animeTitle: String = "",
    val posterUrl: String = "",
    val status: String = "plan_to_watch",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FavoriteEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val animeId: String = "",
    val animeTitle: String = "",
    val posterUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * In-app update info, read manually from the Firestore doc
 * appSettings/mobile. All five fields must be present in the doc; if any is
 * missing the app treats it as "no update info" and shows nothing.
 */
@Keep
data class AppUpdateInfo(
    val latestVersionCode: Long,
    val latestVersionName: String,
    val updateApkUrl: String,
    val updateNotes: String,
    val forceUpdate: Boolean,
    // Optional integrity fields (1.4.8+): when the doc carries them, the
    // in-app downloader verifies the finished file against them before
    // offering the install; when absent, the probed content length is
    // the verification gate.
    val expectedSizeBytes: Long? = null,
    val expectedSha256: String? = null
)

@Keep
@IgnoreExtraProperties
data class AppSettings(
    @DocumentId val id: String = "",
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "",
    val featuredBannerTitle: String = "",
    val minAndroidVersion: Long = 1L,
    val supportEmail: String = "",
    val announcement: String = "",
    // Home announcement banner (1.4.5+, written from the admin panel's
    // ঘোষণা / Banner section into appSettings/mobile). The banner shows
    // only when bannerActive is true and announcement is non-blank.
    val bannerActive: Boolean = false,
    // "info" (cyan) or "warning" (amber); anything else renders as info.
    val bannerType: String = "info",
    // Optional tap target for the banner; blank = banner is not tappable.
    val bannerLink: String = "",
    val bannerLinkText: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)
