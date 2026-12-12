package io.github.dipu69_star.kairox.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

data class AniListAnime(
    val id: Int, val title: String, val romaji: String, val coverUrl: String?,
    val bannerUrl: String?, val description: String, val genres: List<String>,
    val averageScore: Int?, val episodes: Int?, val status: String?,
    val format: String?, val seasonYear: Int?, val popularity: Int?
)

data class AniListStreamingEpisode(val title: String, val thumbnail: String?, val url: String, val site: String)
data class AniListDetail(
    val anime: AniListAnime, val trailerId: String?, val trailerSite: String?,
    val streamingEpisodes: List<AniListStreamingEpisode>,
    val recommendations: List<AniListAnime>
)

/**
 * AniList GraphQL (free, no API key). HttpURLConnection + kotlinx.serialization
 * to match the existing stack (no Retrofit/Apollo dependency added).
 * In-memory cache (30 min) + retry with backoff; pagination via page params.
 */
object AniListRepository {
    private const val ENDPOINT = "https://graphql.anilist.co"
    private const val CACHE_MS = 30 * 60 * 1000L
    private val json = Json { ignoreUnknownKeys = true }
    private val cache = ConcurrentHashMap<String, Pair<Long, String>>()

    private const val MEDIA_FIELDS =
        "id title { romaji english } coverImage { extraLarge large } bannerImage " +
            "description(asHtml: false) genres averageScore episodes status format seasonYear popularity"

    suspend fun trending(page: Int = 1, perPage: Int = 20) = sorted("TRENDING_DESC", page, perPage)
    suspend fun popular(page: Int = 1, perPage: Int = 20) = sorted("POPULARITY_DESC", page, perPage)
    suspend fun topRated(page: Int = 1, perPage: Int = 20) = sorted("SCORE_DESC", page, perPage)

    private suspend fun sorted(sort: String, page: Int, perPage: Int): Result<List<AniListAnime>> =
        runCatchingIO {
            val q = "query (\$page: Int, \$perPage: Int) { Page(page: \$page, perPage: \$perPage) " +
                "{ media(type: ANIME, sort: $sort) { $MEDIA_FIELDS } } }"
            parseMediaList(post(q, buildJsonObject { put("page", page); put("perPage", perPage) }))
        }

    suspend fun search(
        query: String, genre: String? = null, year: Int? = null,
        status: String? = null, format: String? = null, page: Int = 1, perPage: Int = 20
    ): Result<List<AniListAnime>> = runCatchingIO {
        val q = "query (\$q: String, \$genre: String, \$year: Int, \$status: MediaStatus, " +
            "\$format: MediaFormat, \$page: Int, \$perPage: Int) { Page(page: \$page, perPage: \$perPage) " +
            "{ media(search: \$q, type: ANIME, genre: \$genre, seasonYear: \$year, status: \$status, " +
            "format: \$format, sort: SEARCH_MATCH) { $MEDIA_FIELDS } } }"
        parseMediaList(post(q, buildJsonObject {
            put("q", query); genre?.let { put("genre", it) }; year?.let { put("year", it) }
            status?.let { put("status", it) }; format?.let { put("format", it) }
            put("page", page); put("perPage", perPage)
        }))
    }

    suspend fun details(id: Int): Result<AniListDetail> = runCatchingIO {
        val q = "query (\$id: Int) { Media(id: \$id, type: ANIME) { $MEDIA_FIELDS " +
            "trailer { id site } streamingEpisodes { title thumbnail url site } " +
            "recommendations { nodes { mediaRecommendation { $MEDIA_FIELDS } } } } }"
        val media = post(q, buildJsonObject { put("id", id) })["data"]?.jsonObject
            ?.get("Media")?.jsonObject ?: throw IOException("AniList: no media")
        val trailer = media["trailer"]?.jsonObject
        AniListDetail(
            anime = parseMedia(media) ?: throw IOException("AniList: bad media"),
            trailerId = trailer?.get("id")?.jsonPrimitive?.contentOrNull,
            trailerSite = trailer?.get("site")?.jsonPrimitive?.contentOrNull,
            streamingEpisodes = media["streamingEpisodes"]?.jsonArray.orEmpty().mapNotNull {
                val o = it.jsonObject
                val url = o["url"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                AniListStreamingEpisode(
                    o["title"]?.jsonPrimitive?.contentOrNull ?: "Episode",
                    o["thumbnail"]?.jsonPrimitive?.contentOrNull, url,
                    o["site"]?.jsonPrimitive?.contentOrNull ?: "Watch"
                )
            },
            recommendations = media["recommendations"]?.jsonObject?.get("nodes")?.jsonArray
                .orEmpty().mapNotNull {
                    it.jsonObject["mediaRecommendation"]?.jsonObject?.let(::parseMedia)
                }
        )
    }

    /** Airing schedule delegates to the existing schedule repository. */
    suspend fun airing(dayOffset: Int = 0): Result<List<AiringEntry>> {
        val (start, end) = AniListScheduleRepository.localDayRangeEpochSeconds(dayOffset)
        return AniListScheduleRepository.fetchAiringForRange(start, end)
    }

    private fun parseMediaList(root: JsonObject): List<AniListAnime> =
        root["data"]?.jsonObject?.get("Page")?.jsonObject?.get("media")?.jsonArray
            .orEmpty().mapNotNull { parseMedia(it.jsonObject) }

    private fun parseMedia(o: JsonObject): AniListAnime? {
        val id = o["id"]?.jsonPrimitive?.intOrNull ?: return null
        val t = o["title"]?.jsonObject
        val romaji = t?.get("romaji")?.jsonPrimitive?.contentOrNull ?: ""
        val english = t?.get("english")?.jsonPrimitive?.contentOrNull
        return AniListAnime(
            id, english?.takeIf { it.isNotBlank() } ?: romaji, romaji,
            o["coverImage"]?.jsonObject?.let {
                it["extraLarge"]?.jsonPrimitive?.contentOrNull
                    ?: it["large"]?.jsonPrimitive?.contentOrNull
            },
            o["bannerImage"]?.jsonPrimitive?.contentOrNull,
            o["description"]?.jsonPrimitive?.contentOrNull?.replace(Regex("<[^>]+>"), "") ?: "",
            o["genres"]?.jsonArray.orEmpty().mapNotNull { it.jsonPrimitive.contentOrNull },
            o["averageScore"]?.jsonPrimitive?.intOrNull,
            o["episodes"]?.jsonPrimitive?.intOrNull,
            o["status"]?.jsonPrimitive?.contentOrNull,
            o["format"]?.jsonPrimitive?.contentOrNull,
            o["seasonYear"]?.jsonPrimitive?.intOrNull,
            o["popularity"]?.jsonPrimitive?.intOrNull
        )
    }

    private suspend fun <T> runCatchingIO(block: suspend () -> T): Result<T> =
        withContext(Dispatchers.IO) {
            var last: Exception? = null
            repeat(3) { attempt ->
                try { return@withContext Result.success(block()) }
                catch (e: Exception) { last = e; if (attempt < 2) delay(600L * (attempt + 1)) }
            }
            Result.failure(last ?: IOException("AniList request failed"))
        }

    private fun post(query: String, variables: JsonObject): JsonObject {
        val body = buildJsonObject { put("query", query); put("variables", variables) }.toString()
        cache[body]?.let { (at, text) ->
            if (System.currentTimeMillis() - at < CACHE_MS)
                return json.parseToJsonElement(text).jsonObject
        }
        val conn = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true
            connectTimeout = 15_000; readTimeout = 20_000
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "KaiRox Android app")
        }
        try {
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IOException("AniList HTTP $code")
            cache[body] = System.currentTimeMillis() to text
            return json.parseToJsonElement(text).jsonObject
        } finally { conn.disconnect() }
    }
}
