package io.github.dipu69_star.kairox.desktop.data

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap

/**
 * Poster/banner loading over plain HTTP (the catalog's images live on
 * archive.org and poster hosts). Decoded bitmaps are cached in memory for
 * the session; failures return null and the UI shows a placeholder.
 */
object ImageLoader {

    private val cache = ConcurrentHashMap<String, ImageBitmap>()

    private val http: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build()

    suspend fun load(url: String): ImageBitmap? {
        if (url.isBlank()) return null
        cache[url]?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(25))
                    .header("User-Agent", "KaiRoxDesktop/1.0 (+https://github.com/dipu69-star/kairox-app)")
                    .GET()
                    .build()
                val bytes = http.send(request, HttpResponse.BodyHandlers.ofByteArray()).body()
                if (bytes.isEmpty()) return@runCatching null
                Image.makeFromEncoded(bytes).toComposeImageBitmap()
            }.getOrNull()?.also { cache[url] = it }
        }
    }
}
