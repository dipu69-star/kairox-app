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

/**
 * Saved placement of the floating "Need Help" pill (1.7.6, extended
 * in 1.7.7). When [docked] is true the pill rests half-off the [side]
 * edge (-1 = left, +1 = right) at [yFraction]. When it is false the
 * pill rests fully visible at ([xFraction], [yFraction]) — where the
 * user dropped it. Both fractions are relative to the free area above
 * the bottom navigation chrome (0 = start/top, 1 = end/bottom), so
 * the spot survives rotation and different screen sizes. Positions
 * saved by 1.7.6 have no x fraction; they were always docked, so the
 * missing value is never consulted for them.
 */
data class HelpPillPosition(
    val docked: Boolean = false,
    val side: Int = 1,
    val xFraction: Float = 1f,
    val yFraction: Float = 1f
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
        // Guest support identity (1.7.5): guests have no Firebase auth,
        // so their support tickets carry a device-generated token, and
        // the ids of the tickets they created are kept here so the
        // Support screen can read those tickets back by document id.
        val GUEST_SUPPORT_TOKEN = stringPreferencesKey("guest_support_token")
        val GUEST_TICKET_IDS = stringSetPreferencesKey("guest_ticket_ids")
        // Draggable "Need Help" pill placement (1.7.6, extended in
        // 1.7.7): whether it rests docked half-off an edge, which
        // edge, and its horizontal/vertical position as fractions.
        val HELP_PILL_DOCKED = booleanPreferencesKey("help_pill_docked")
        val HELP_PILL_SIDE = stringPreferencesKey("help_pill_side")
        val HELP_PILL_X_FRACTION = floatPreferencesKey("help_pill_x_fraction")
        val HELP_PILL_Y_FRACTION = floatPreferencesKey("help_pill_y_fraction")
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

    suspend fun guestSupportToken(): String? = dataStore.data.first()[Keys.GUEST_SUPPORT_TOKEN]

    suspend fun setGuestSupportToken(token: String) {
        dataStore.edit { it[Keys.GUEST_SUPPORT_TOKEN] = token }
    }

    suspend fun guestTicketIds(): List<String> =
        (dataStore.data.first()[Keys.GUEST_TICKET_IDS] ?: emptySet()).toList()

    suspend fun addGuestTicketId(ticketId: String) {
        if (ticketId.isBlank()) return
        dataStore.edit { prefs ->
            val updated = (prefs[Keys.GUEST_TICKET_IDS] ?: emptySet()).toMutableSet()
            updated.add(ticketId)
            prefs[Keys.GUEST_TICKET_IDS] = updated
        }
    }

    /** The saved "Need Help" pill placement, or null if the user has
     *  never dragged the pill (the shell then uses the 1.7.5 default:
     *  full pill, bottom-end corner). */
    suspend fun helpPillPosition(): HelpPillPosition? {
        val prefs = dataStore.data.first()
        if (!prefs.contains(Keys.HELP_PILL_DOCKED)) return null
        return HelpPillPosition(
            docked = prefs[Keys.HELP_PILL_DOCKED] ?: false,
            side = if (prefs[Keys.HELP_PILL_SIDE] == "left") -1 else 1,
            xFraction = (prefs[Keys.HELP_PILL_X_FRACTION] ?: 1f).coerceIn(0f, 1f),
            yFraction = (prefs[Keys.HELP_PILL_Y_FRACTION] ?: 1f).coerceIn(0f, 1f)
        )
    }

    suspend fun setHelpPillPosition(position: HelpPillPosition) {
        dataStore.edit { prefs ->
            prefs[Keys.HELP_PILL_DOCKED] = position.docked
            prefs[Keys.HELP_PILL_SIDE] = if (position.side < 0) "left" else "right"
            prefs[Keys.HELP_PILL_X_FRACTION] = position.xFraction.coerceIn(0f, 1f)
            prefs[Keys.HELP_PILL_Y_FRACTION] = position.yFraction.coerceIn(0f, 1f)
        }
    }
}
