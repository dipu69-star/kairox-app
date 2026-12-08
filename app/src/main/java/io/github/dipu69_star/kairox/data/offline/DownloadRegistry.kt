package io.github.dipu69_star.kairox.data.offline

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Display metadata for one episode download. The episode id doubles as the
 * Media3 download request id. streamUrl is kept so a failed download can be
 * retried without another catalog fetch.
 */
data class DownloadMeta(
    val episodeId: String,
    val animeId: String,
    val animeTitle: String,
    val episodeNumber: Long,
    val episodeTitle: String,
    val posterUrl: String,
    val thumbnailUrl: String,
    val streamUrl: String
)

/**
 * Tiny SharedPreferences-backed store for [DownloadMeta], keyed by episode id.
 * Media3's own download index tracks state and bytes; this registry only
 * remembers the human-readable titles and artwork so the Downloads screen can
 * render rows even before (or without) the index being read.
 */
object DownloadRegistry {

    private const val PREFS_NAME = "kairox_download_registry"
    private const val KEY_ENTRIES = "entries"

    private var entriesFlow: MutableStateFlow<List<DownloadMeta>>? = null

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun entries(context: Context): StateFlow<List<DownloadMeta>> {
        return entriesFlow ?: MutableStateFlow(load(context)).also { entriesFlow = it }
    }

    fun find(context: Context, episodeId: String): DownloadMeta? =
        entries(context).value.firstOrNull { it.episodeId == episodeId }

    @Synchronized
    fun put(context: Context, meta: DownloadMeta) {
        val current = entries(context).value
        val updated = current.filterNot { it.episodeId == meta.episodeId } + meta
        entriesFlow?.value = updated
        persist(context, updated)
    }

    @Synchronized
    fun remove(context: Context, episodeId: String) {
        val updated = entries(context).value.filterNot { it.episodeId == episodeId }
        entriesFlow?.value = updated
        persist(context, updated)
    }

    private fun load(context: Context): List<DownloadMeta> {
        val raw = prefs(context).getString(KEY_ENTRIES, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val episodeId = obj.optString("episodeId")
                    if (episodeId.isBlank()) continue
                    add(
                        DownloadMeta(
                            episodeId = episodeId,
                            animeId = obj.optString("animeId"),
                            animeTitle = obj.optString("animeTitle"),
                            episodeNumber = obj.optLong("episodeNumber", 0L),
                            episodeTitle = obj.optString("episodeTitle"),
                            posterUrl = obj.optString("posterUrl"),
                            thumbnailUrl = obj.optString("thumbnailUrl"),
                            streamUrl = obj.optString("streamUrl")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persist(context: Context, entries: List<DownloadMeta>) {
        val array = JSONArray()
        entries.forEach { meta ->
            array.put(
                JSONObject()
                    .put("episodeId", meta.episodeId)
                    .put("animeId", meta.animeId)
                    .put("animeTitle", meta.animeTitle)
                    .put("episodeNumber", meta.episodeNumber)
                    .put("episodeTitle", meta.episodeTitle)
                    .put("posterUrl", meta.posterUrl)
                    .put("thumbnailUrl", meta.thumbnailUrl)
                    .put("streamUrl", meta.streamUrl)
            )
        }
        prefs(context).edit().putString(KEY_ENTRIES, array.toString()).apply()
    }
}
