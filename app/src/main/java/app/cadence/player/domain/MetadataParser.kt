package app.cadence.player.domain

/**
 * Lightweight helpers for interpreting common tag maps without Android APIs.
 */
object MetadataParser {
    fun tagsFromPairs(pairs: Iterable<Pair<String, String>>): Map<String, String> {
        val map = linkedMapOf<String, String>()
        pairs.forEach { (key, value) ->
            if (key.isNotBlank() && value.isNotBlank()) {
                map[key.trim()] = value.trim()
            }
        }
        return map
    }

    fun replayGainFromTags(tags: Map<String, String>): ReplayGainInfo = ReplayGainParser.parse(tags)

    fun lyricsFromTags(tags: Map<String, String>): String? {
        val keys = listOf("LYRICS", "UNSYNCEDLYRICS", "USLT", "SYNCEDLYRICS", "LYRICSENG")
        val normalized = tags.mapKeys { it.key.uppercase().replace(" ", "") }
        keys.forEach { key ->
            normalized[key]?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return tags.entries.firstOrNull { it.key.contains("lyric", ignoreCase = true) }?.value
    }

    fun parseTrackNumber(raw: String?): Int {
        if (raw.isNullOrBlank()) return 0
        return raw.substringBefore('/').trim().toIntOrNull() ?: 0
    }

    fun parseYear(raw: String?): Int {
        if (raw.isNullOrBlank()) return 0
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.length >= 4 -> digits.take(4).toInt()
            else -> raw.toIntOrNull() ?: 0
        }
    }
}
