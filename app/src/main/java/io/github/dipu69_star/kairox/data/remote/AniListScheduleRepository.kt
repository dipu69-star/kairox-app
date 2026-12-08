package io.github.dipu69_star.kairox.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar

/** One scheduled episode airing, as reported by AniList. */
data class AiringEntry(
    val mediaId: Int,
    /** Epoch seconds at which this episode airs. */
    val airingAt: Long,
    val episode: Int,
    val title: String,
    val coverUrl: String?,
    val format: String?,
    val durationMinutes: Int?,
    val averageScore: Int?
)

/**
 * Live airing schedule from the AniList GraphQL API, fetched at runtime on
 * the device. No API key is required. Uses HttpURLConnection so the app
 * gains no new dependencies.
 */
object AniListScheduleRepository {

    private const val ENDPOINT = "https://graphql.anilist.co"
    private const val MAX_PAGES = 6

    private val json = Json { ignoreUnknownKeys = true }

    private const val QUERY =
        "query (\$weekStart: Int, \$weekEnd: Int, \$page: Int) { " +
            "Page(page: \$page, perPage: 50) { " +
            "pageInfo { hasNextPage } " +
            "airingSchedules(airingAt_greater: \$weekStart, airingAt_lesser: \$weekEnd, sort: TIME) { " +
            "airingAt episode media { id title { romaji english native } " +
            "coverImage { large } averageScore format duration } } } }"

    /**
     * Epoch-second [start, end) range covering the device's local calendar
     * day that is [dayOffset] days from today (0 = today).
     */
    fun localDayRangeEpochSeconds(dayOffset: Int): Pair<Long, Long> {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, dayOffset)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val start = cal.timeInMillis / 1000L
        cal.add(Calendar.DAY_OF_YEAR, 1)
        val end = cal.timeInMillis / 1000L
        return start to end
    }

    /**
     * Fetches every airing in [rangeStartSec, rangeEndSec), sorted by airing
     * time, following pagination up to [MAX_PAGES] pages.
     */
    suspend fun fetchAiringForRange(
        rangeStartSec: Long,
        rangeEndSec: Long
    ): Result<List<AiringEntry>> = withContext(Dispatchers.IO) {
        try {
            val all = mutableListOf<AiringEntry>()
            var page = 1
            var hasNext = true
            while (hasNext && page <= MAX_PAGES) {
                val response = postGraphQl(rangeStartSec, rangeEndSec, page)
                val pageObj = response["data"]?.jsonObject?.get("Page")?.jsonObject
                    ?: throw IOException("Unexpected response from AniList")
                val schedules = pageObj["airingSchedules"]?.jsonArray.orEmpty()
                for (item in schedules) {
                    parseEntry(item.jsonObject)?.let { all.add(it) }
                }
                hasNext = pageObj["pageInfo"]?.jsonObject
                    ?.get("hasNextPage")?.jsonPrimitive?.contentOrNull == "true"
                page++
            }
            Result.success(all.sortedBy { it.airingAt })
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun postGraphQl(rangeStartSec: Long, rangeEndSec: Long, page: Int): JsonObject {
        val body = buildJsonObject {
            put("query", QUERY)
            putJsonObject("variables") {
                put("weekStart", rangeStartSec)
                put("weekEnd", rangeEndSec)
                put("page", page)
            }
        }
        val connection = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "KaiRox Android app")
        }
        try {
            connection.outputStream.use { out ->
                out.write(body.toString().toByteArray(Charsets.UTF_8))
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IOException("AniList returned HTTP $code")
            }
            return json.parseToJsonElement(text).jsonObject
        } finally {
            connection.disconnect()
        }
    }

    private fun parseEntry(obj: JsonObject): AiringEntry? {
        val media = obj["media"]?.jsonObject ?: return null
        val mediaId = media["id"]?.jsonPrimitive?.intOrNull ?: return null
        val airingAt = obj["airingAt"]?.jsonPrimitive?.longOrNull ?: return null
        val episode = obj["episode"]?.jsonPrimitive?.intOrNull ?: return null
        val titles = media["title"]?.jsonObject
        val title = titles?.get("english")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: titles?.get("romaji")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: titles?.get("native")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: return null
        return AiringEntry(
            mediaId = mediaId,
            airingAt = airingAt,
            episode = episode,
            title = title,
            coverUrl = media["coverImage"]?.jsonObject
                ?.get("large")?.jsonPrimitive?.contentOrNull,
            format = media["format"]?.jsonPrimitive?.contentOrNull,
            durationMinutes = media["duration"]?.jsonPrimitive?.intOrNull,
            averageScore = media["averageScore"]?.jsonPrimitive?.intOrNull
        )
    }
}
