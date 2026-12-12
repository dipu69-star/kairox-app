package io.github.dipu69_star.kairox.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

data class ArchiveItem(
    val identifier: String, val title: String, val description: String,
    val licenseUrl: String
) {
    val thumbnailUrl: String get() = "https://archive.org/services/img/$identifier"
}

data class ArchiveFile(val name: String, val sizeBytes: Long?) {
    fun url(identifier: String): String =
        "https://archive.org/download/$identifier/" +
            name.split("/").joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
}

/**
 * Internet Archive free-to-watch videos. Only public-domain / Creative
 * Commons licensed items are surfaced. No API key needed.
 */
object InternetArchiveRepository {
    private const val CACHE_MS = 30 * 60 * 1000L
    private val json = Json { ignoreUnknownKeys = true }
    private val cache = ConcurrentHashMap<String, Pair<Long, String>>()

    suspend fun freeToWatch(page: Int = 1, rows: Int = 50): Result<List<ArchiveItem>> =
        runCatchingIO {
            val q = URLEncoder.encode(
                "collection:animationandcartoons AND mediatype:movies", "UTF-8")
            val url = "https://archive.org/advancedsearch.php?q=$q" +
                "&fl[]=identifier&fl[]=title&fl[]=description&fl[]=licenseurl" +
                "&rows=$rows&page=$page&output=json"
            val docs = json.parseToJsonElement(get(url)).jsonObject["response"]?.jsonObject
                ?.get("docs")?.jsonArray.orEmpty()
            docs.mapNotNull {
                val o = it.jsonObject
                val license = o["licenseurl"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val lower = license.lowercase()
                if (!lower.contains("publicdomain") && !lower.contains("creativecommons"))
                    return@mapNotNull null
                val id = o["identifier"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                ArchiveItem(
                    id,
                    o["title"]?.jsonPrimitive?.contentOrNull ?: id,
                    o["description"]?.jsonPrimitive?.contentOrNull ?: "",
                    license
                )
            }
        }

    /** Playable .mp4/.m3u8 files of an item, smallest first (phone-friendly). */
    suspend fun playableFiles(identifier: String): Result<List<ArchiveFile>> = runCatchingIO {
        val files = json.parseToJsonElement(
            get("https://archive.org/metadata/$identifier")
        ).jsonObject["files"]?.jsonArray.orEmpty()
        files.mapNotNull {
            val o = it.jsonObject
            val name = o["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val lower = name.lowercase()
            if (!lower.endsWith(".mp4") && !lower.endsWith(".m3u8")) return@mapNotNull null
            ArchiveFile(name, o["size"]?.jsonPrimitive?.longOrNull
                ?: o["size"]?.jsonPrimitive?.contentOrNull?.toLongOrNull())
        }.sortedWith(compareBy({ it.name.lowercase().endsWith(".m3u8") }, { it.sizeBytes ?: Long.MAX_VALUE }))
    }

    private suspend fun <T> runCatchingIO(block: suspend () -> T): Result<T> =
        withContext(Dispatchers.IO) {
            var last: Exception? = null
            repeat(3) { attempt ->
                try { return@withContext Result.success(block()) }
                catch (e: Exception) { last = e; if (attempt < 2) delay(600L * (attempt + 1)) }
            }
            Result.failure(last ?: IOException("Internet Archive request failed"))
        }

    private fun get(url: String): String {
        cache[url]?.let { (at, text) ->
            if (System.currentTimeMillis() - at < CACHE_MS) return text
        }
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000; readTimeout = 20_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "KaiRox Android app")
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IOException("Archive HTTP $code")
            cache[url] = System.currentTimeMillis() to text
            return text
        } finally { conn.disconnect() }
    }
}
