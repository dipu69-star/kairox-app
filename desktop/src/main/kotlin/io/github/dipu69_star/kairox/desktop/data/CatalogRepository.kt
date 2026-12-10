package io.github.dipu69_star.kairox.desktop.data

/**
 * Catalog reads over Firestore REST. Every query carries the same
 * `published == true` constraint the Android app uses — the rules only let
 * guests read published documents, and unpublished drafts must never leak
 * into the app.
 */
class CatalogRepository(private val firestore: FirestoreClient) {

    /** The whole published catalog (the Android app loads it uncapped too). */
    suspend fun loadPublishedAnime(): List<Anime> {
        val docs = firestore.runQuery(
            collectionId = "anime",
            filters = listOf("published" to fsBool(true)),
            limit = 3000
        )
        return docs.map { doc ->
            val f = doc.docFields()
            Anime(
                id = doc.docId(),
                title = f.str("title"),
                alternateTitle = f.str("alternateTitle"),
                synopsis = f.str("synopsis"),
                posterUrl = f.str("posterUrl"),
                bannerUrl = f.str("bannerUrl"),
                releaseYear = f.long("releaseYear"),
                status = f.str("status", "ongoing"),
                type = f.str("type"),
                ageRating = f.str("ageRating"),
                rating = f.dbl("rating"),
                popularityScore = f.long("popularityScore"),
                episodeCount = f.long("episodeCount"),
                featured = f.bool("featured"),
                trending = f.bool("trending"),
                popular = f.bool("popular"),
                genreNames = f.strList("genreNames"),
                createdAtMs = f.timestampMs("createdAt")
            )
        }.sortedBy { it.title.lowercase() }
    }

    suspend fun loadSeasons(animeId: String): List<Season> {
        val docs = firestore.runQuery(
            collectionId = "seasons",
            filters = listOf(
                "animeId" to fsString(animeId),
                "published" to fsBool(true)
            ),
            limit = 200
        )
        return docs.map { doc ->
            val f = doc.docFields()
            Season(
                id = doc.docId(),
                animeId = f.str("animeId", animeId),
                seasonNumber = f.long("seasonNumber", 1L),
                title = f.str("title"),
                episodeCount = f.long("episodeCount")
            )
        }.sortedBy { it.seasonNumber }
    }

    /** All published episodes of one anime, in season/episode order. */
    suspend fun loadEpisodes(animeId: String): List<Episode> {
        val docs = firestore.runQuery(
            collectionId = "episodes",
            filters = listOf(
                "animeId" to fsString(animeId),
                "published" to fsBool(true)
            ),
            limit = 3000
        )
        return docs.map { doc ->
            val f = doc.docFields()
            Episode(
                id = doc.docId(),
                animeId = f.str("animeId", animeId),
                seasonId = f.str("seasonId"),
                seasonNumber = f.long("seasonNumber", 1L),
                episodeNumber = f.long("episodeNumber", 1L),
                title = f.str("title"),
                thumbnailUrl = f.str("thumbnailUrl"),
                hlsUrl = f.str("hlsUrl"),
                videoUrl = f.str("videoUrl"),
                audioType = f.str("audioType"),
                audioLanguages = f.strList("audioLanguages"),
                subtitleType = f.str("subtitleType"),
                durationSeconds = f.long("durationSeconds")
            )
        }.sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
    }
}
