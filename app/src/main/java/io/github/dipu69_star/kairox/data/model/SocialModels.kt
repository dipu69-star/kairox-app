package io.github.dipu69_star.kairox.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Social layer models for the AnimeX-theme features added in 1.9.0:
 * live community chat, Watch Together rooms and the points wallet.
 * Collections (rules v14):
 *  - communityChat/{messageId}
 *  - watchRooms/{roomId} (+ watchRooms/{roomId}/messages/{id},
 *    watchRooms/{roomId}/members/{uid})
 *  - points live on the users/{uid} doc itself (points, inventory,
 *    lastDailyClaim fields), read/written only by their owner.
 */

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorPhotoUrl: String = "",
    val text: String = "",
    val gif: Boolean = false,
    val replyToText: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchRoom(
    @DocumentId val id: String = "",
    val name: String = "",
    /** Short join code (also the doc's share handle). */
    val code: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val animeId: String = "",
    val animeTitle: String = "",
    val posterUrl: String = "",
    val episodeId: String = "",
    val episodeNumber: Long = 1L,
    val isPrivate: Boolean = false,
    /** Host-controlled shared playback state. Guests read it live and
     *  mirror it in their own player header; the host writes it. */
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomMessage(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomMember(
    @DocumentId val id: String = "",
    val name: String = "",
    val photoUrl: String = "",
    @ServerTimestamp val lastSeenAt: Timestamp? = null
)

/** Points wallet, stored as fields on users/{uid} (not a nested doc). */
data class PointsWallet(
    val points: Long = 0L,
    val inventory: List<String> = emptyList(),
    val lastDailyClaim: String = ""
) {
    /** AnimeX level ladder: a new level every 500 points. */
    val level: Int get() = (points / 500L).toInt() + 1
}

/** Shop catalogue — fixed client-side list (same items/prices as the
 *  AnimeX theme). Purchases are validated server-side by the wallet
 *  transaction in SocialRepository. */
data class ShopItemDef(
    val id: String,
    val name: String,
    val kind: String,
    val price: Long,
    val hueA: Long,
    val hueB: Long
)

val SHOP_ITEMS: List<ShopItemDef> = listOf(
    ShopItemDef("sky_crystal_frame", "Sky Crystal Frame", "Avatar Frame", 450, 0xFF38BDF8, 0xFF1E3A8A),
    ShopItemDef("sakura_frame", "Sakura Frame", "Avatar Frame", 300, 0xFFF9A8D4, 0xFF831843),
    ShopItemDef("dragon_avatar", "Dragon Avatar", "Avatar", 600, 0xFF7C3AED, 0xFF111827),
    ShopItemDef("chibi_cat_avatar", "Chibi Cat Avatar", "Avatar", 250, 0xFFFBBF24, 0xFF92400E),
    ShopItemDef("galaxy_banner", "Galaxy Banner", "Profile Banner", 800, 0xFF312E81, 0xFF0EA5E9),
    ShopItemDef("sunset_banner", "Sunset Banner", "Profile Banner", 500, 0xFFF97316, 0xFF7F1D1D),
    ShopItemDef("neon_nameplate", "Neon Nameplate", "Nameplate", 350, 0xFF22D3EE, 0xFF164E63),
    ShopItemDef("golden_crown_badge", "Golden Crown Badge", "Badge", 1200, 0xFFFACC15, 0xFF713F12)
)

val LEVEL_BADGES: List<String> = listOf("Newbie", "Otaku", "Senpai", "Shogun", "Legend")

const val DAILY_REWARD_POINTS: Long = 50L
