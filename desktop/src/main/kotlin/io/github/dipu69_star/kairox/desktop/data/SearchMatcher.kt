package io.github.dipu69_star.kairox.desktop.data

/**
 * Forgiving title matching for catalog search.
 *
 * Direct port of the Android app's SearchMatcher
 * (app/src/main/java/io/github/dipu69_star/kairox/data/SearchMatcher.kt) —
 * same semantics, so a title is findable the same way on both apps:
 *  - case-insensitive; punctuation and repeated spaces are normalized away;
 *  - the whole normalized query appearing verbatim in a field matches;
 *  - otherwise EVERY query word must appear inside at least one word of the
 *    searched fields (word order does not matter, partial words count, so
 *    "solo lev" and "leveling solo" both find "Solo Leveling");
 *  - as a last pass, spaces are ignored entirely, so "sololeveling" also
 *    finds "Solo Leveling".
 *
 * Pure Kotlin (no platform types) so it can be exercised standalone.
 */
object SearchMatcher {

    private val NON_WORD = Regex("[^\\p{L}\\p{N}]+")

    fun normalize(text: String): String =
        text.lowercase().replace(NON_WORD, " ").split(' ')
            .filter { it.isNotEmpty() }.joinToString(" ")

    fun matches(query: String, vararg fields: String): Boolean {
        val q = normalize(query)
        if (q.isEmpty()) return true
        val haystacks = fields.map { normalize(it) }.filter { it.isNotEmpty() }
        if (haystacks.isEmpty()) return false
        // Whole-phrase hit in any single field (title or alternate title).
        if (haystacks.any { it.contains(q) }) return true
        // Every query word must appear inside some word of some field.
        val hayTokens = haystacks.flatMap { it.split(' ') }
        val allWordsHit = q.split(' ').all { qt ->
            hayTokens.any { ht -> ht.contains(qt) }
        }
        if (allWordsHit) return true
        // Spaces ignored entirely: "sololeveling" ~ "Solo Leveling".
        val qSquashed = q.replace(" ", "")
        return haystacks.any { it.replace(" ", "").contains(qSquashed) }
    }
}
