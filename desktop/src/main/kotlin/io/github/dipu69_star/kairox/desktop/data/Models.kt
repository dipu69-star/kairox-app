package io.github.dipu69_star.kairox.desktop.data

/**
 * Desktop mirrors of the Android app's catalog models
 * (app/src/main/java/io/github/dipu69_star/kairox/data/model/AnimeModels.kt).
 * Field names match the Firestore documents exactly — the catalog programme
 * writes these fields and both apps read them.
 */
data class Anime(
    val id: String = "",
    val title: String = "",
    val alternateTitle: String = "",
    val synopsis: String = "",
    val posterUrl: String = "",
    val bannerUrl: String = "",
    val releaseYear: Long = 0L,
    val status: String = "ongoing",
    val type: String = "",
    val ageRating: String = "",
    val rating: Double = 0.0,
    val popularityScore: Long = 0L,
    val episodeCount: Long = 0L,
    val featured: Boolean = false,
    val trending: Boolean = false,
    val popular: Boolean = false,
    val genreNames: List<String> = emptyList(),
    val createdAtMs: Long = 0L
)

data class Season(
    val id: String = "",
    val animeId: String = "",
    val seasonNumber: Long = 1L,
    val title: String = "",
    val episodeCount: Long = 0L
)

data class Episode(
    val id: String = "",
    val animeId: String = "",
    val seasonId: String = "",
    val seasonNumber: Long = 1L,
    val episodeNumber: Long = 1L,
    val title: String = "",
    val thumbnailUrl: String = "",
    val hlsUrl: String = "",
    val videoUrl: String = "",
    /** "dub" / "sub" classification written by the catalog programme; blank = not recorded. */
    val audioType: String = "",
    /** Real audio language codes probed from the file, e.g. ["hin","eng","jpn"]. */
    val audioLanguages: List<String> = emptyList(),
    /** "embedded" / "hardsub" / "none"; blank = not recorded. */
    val subtitleType: String = "",
    val durationSeconds: Long = 0L
) {
    /** Same rule as the Android app: HLS master wins when present. */
    val bestStreamUrl: String
        get() = hlsUrl.ifBlank { videoUrl }
}

/** Catalog load state shared by Home / Library / Search. */
sealed interface LoadState {
    data object Loading : LoadState
    data class Success(val items: List<Anime>) : LoadState
    data class Error(val message: String) : LoadState
}
