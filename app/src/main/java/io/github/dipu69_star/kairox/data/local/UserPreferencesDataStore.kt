package io.github.dipu69_star.kairox.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.dipu69_star.kairox.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.anifamDataStore: DataStore<Preferences> by preferencesDataStore(name = "anifam_prefs")

/** One locally-shelved library entry (1.7.0): the On Hold / Dropped shelves.
 *  Firestore rules only permit the three watchlist statuses
 *  (watching / plan_to_watch / completed), so these two shelves live in
 *  DataStore on the device — real, persisted, and shown in Library merged
 *  with the Firestore lists. */
data class LocalShelfEntry(
    val animeId: String = "",
    val status: String = "",
    val animeTitle: String = "",
    val posterUrl: String = ""
)

data class LocalPreferences(
    val onboardingCompleted: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
    // User-chosen app accent (1.5.1), stored as an ARGB Long.
    // 0L = never chosen -> the default electric violet applies (1.6.0).
    val accentColorArgb: Long = 0L,
    val preferredQuality: String = "Auto",
    val preferredSubtitleLang: String = "off",
    val autoPlayNext: Boolean = true,
    val recentSearches: List<String> = emptyList(),
    val localShelves: List<LocalShelfEntry> = emptyList()
)

class UserPreferencesDataStore(context: Context) {
    private val dataStore = context.applicationContext.anifamDataStore

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_COLOR_ARGB = longPreferencesKey("accent_color_argb")
        val PREFERRED_QUALITY = stringPreferencesKey("preferred_quality")
        val PREFERRED_SUBTITLE_LANG = stringPreferencesKey("preferred_subtitle_lang")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
        val RECENT_SEARCHES = stringSetPreferencesKey("recent_searches")
        // Audience heartbeat (1.4.2): anonymous install id + last ping time.
        val INSTALL_ID = stringPreferencesKey("install_id")
        val LAST_HEARTBEAT_MS = longPreferencesKey("last_heartbeat_ms")
        // Local library shelves (1.7.0): entries encoded as
        // "animeIdstatustitleposterUrl" in a string set.
        val LOCAL_SHELVES = stringSetPreferencesKey("local_shelves")
    }

    private fun decodeShelf(raw: String): LocalShelfEntry? {
        val parts = raw.split("\u0001")
        if (parts.size != 4) return null
        return LocalShelfEntry(parts[0], parts[1], parts[2], parts[3])
    }

    private fun encodeShelf(entry: LocalShelfEntry): String =
        listOf(entry.animeId, entry.status, entry.animeTitle, entry.posterUrl)
            .joinToString("\u0001") { it.replace("\u0001", " ") }

    val preferencesFlow: Flow<LocalPreferences> = dataStore.data.map { prefs ->
        LocalPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            themeMode = ThemeMode.fromSerialized(prefs[Keys.THEME_MODE]),
            accentColorArgb = prefs[Keys.ACCENT_COLOR_ARGB] ?: 0L,
            preferredQuality = prefs[Keys.PREFERRED_QUALITY] ?: "Auto",
            preferredSubtitleLang = prefs[Keys.PREFERRED_SUBTITLE_LANG] ?: "off",
            autoPlayNext = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
            recentSearches = (prefs[Keys.RECENT_SEARCHES] ?: emptySet()).toList().sorted(),
            localShelves = (prefs[Keys.LOCAL_SHELVES] ?: emptySet())
                .mapNotNull { decodeShelf(it) }
                .sortedBy { it.animeTitle.lowercase() }
        )
    }

    /** Adds/replaces the local shelf entry for [animeId] (status on_hold / dropped). */
    suspend fun setLocalShelf(animeId: String, status: String, animeTitle: String, posterUrl: String) {
        dataStore.edit { prefs ->
            val kept = (prefs[Keys.LOCAL_SHELVES] ?: emptySet())
                .filter { decodeShelf(it)?.animeId != animeId }
            prefs[Keys.LOCAL_SHELVES] = kept.toSet() +
                encodeShelf(LocalShelfEntry(animeId, status, animeTitle, posterUrl))
        }
    }

    suspend fun removeLocalShelf(animeId: String) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.LOCAL_SHELVES] ?: return@edit
            prefs[Keys.LOCAL_SHELVES] = current
                .filter { decodeShelf(it)?.animeId != animeId }
                .toSet()
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.serialized }
    }

    suspend fun setAccentColorArgb(argb: Long) {
        dataStore.edit { it[Keys.ACCENT_COLOR_ARGB] = argb }
    }

    suspend fun setPreferredQuality(quality: String) {
        dataStore.edit { it[Keys.PREFERRED_QUALITY] = quality }
    }

    suspend fun setPreferredSubtitleLang(lang: String) {
        dataStore.edit { it[Keys.PREFERRED_SUBTITLE_LANG] = lang }
    }

    suspend fun setAutoPlayNext(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_PLAY_NEXT] = enabled }
    }

    suspend fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.isBlank()) return
        dataStore.edit { prefs ->
            val updated = (prefs[Keys.RECENT_SEARCHES] ?: emptySet()).toMutableSet()
            updated.add(clean)
            while (updated.size > 10) {
                updated.remove(updated.first())
            }
            prefs[Keys.RECENT_SEARCHES] = updated
        }
    }

    suspend fun clearRecentSearches() {
        dataStore.edit { it.remove(Keys.RECENT_SEARCHES) }
    }

    suspend fun installId(): String? = dataStore.data.first()[Keys.INSTALL_ID]

    suspend fun setInstallId(id: String) {
        dataStore.edit { it[Keys.INSTALL_ID] = id }
    }

    suspend fun lastHeartbeatMs(): Long =
        dataStore.data.first()[Keys.LAST_HEARTBEAT_MS] ?: 0L

    suspend fun setLastHeartbeatMs(ms: Long) {
        dataStore.edit { it[Keys.LAST_HEARTBEAT_MS] = ms }
    }
}
