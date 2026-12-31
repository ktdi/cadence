package app.cadence.player.domain

import java.text.Normalizer

/**
 * Case- and accent-insensitive matching for in-list library search.
 * Keys can be precomputed so large libraries stay cheap to filter.
 */
object ListSearch {
    fun normalize(value: String): String {
        val decomposed = Normalizer.normalize(value.trim(), Normalizer.Form.NFD)
        val stripped = buildString(decomposed.length) {
            decomposed.forEach { ch ->
                if (Character.getType(ch) != Character.NON_SPACING_MARK.toInt()) append(ch)
            }
        }
        return stripped.lowercase()
    }

    fun songKey(track: Track): String =
        normalize("${track.title} ${track.artist} ${track.album}")

    fun nameKey(name: String): String = normalize(name)

    fun matchesNormalized(normalizedQuery: String, normalizedHaystack: String): Boolean =
        normalizedQuery.isEmpty() || normalizedHaystack.contains(normalizedQuery)

    fun matchesSong(normalizedQuery: String, track: Track): Boolean =
        matchesNormalized(normalizedQuery, songKey(track))

    fun matchesName(normalizedQuery: String, name: String): Boolean =
        matchesNormalized(normalizedQuery, nameKey(name))

    fun <T> filterByKey(
        items: List<T>,
        normalizedQuery: String,
        key: (T) -> String,
    ): List<T> {
        if (normalizedQuery.isEmpty()) return items
        return items.filter { matchesNormalized(normalizedQuery, key(it)) }
    }
}
