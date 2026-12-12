package io.github.dipu69_star.kairox.data

/**
 * Owner-configured video sources. Add your own HLS/MP4 links per AniList
 * anime id, e.g.  21 to "https://example.com/one-piece.m3u8"
 * Player logic: own source / Internet Archive -> ExoPlayer,
 * YouTube id -> YouTube embed, otherwise "Watch on" buttons.
 */
object VideoSources {
    val ownStreams: Map<Int, String> = mapOf(
        // 21 to "https://your-server.example/one-piece.m3u8",
    )

    /** Official free YouTube channels: name to example video ids to feature. */
    val officialYouTube: List<Pair<String, List<String>>> = listOf(
        "Muse Asia" to listOf(
            // "VIDEO_ID",
        ),
        "Ani-One Asia" to listOf(
            // "VIDEO_ID",
        )
    )

    fun ownStream(anilistId: Int): String? = ownStreams[anilistId]
}
