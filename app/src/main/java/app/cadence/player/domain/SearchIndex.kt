package app.cadence.player.domain

/**
 * Precomputed, accent-insensitive keys so typing filters a large library
 * without normalizing every title on each keystroke.
 */
data class SearchIndex(
    val songs: List<Pair<Track, String>> = emptyList(),
) {
    fun filterSongs(normalizedQuery: String): List<Track> {
        if (normalizedQuery.isEmpty()) return songs.map { it.first }
        return songs.mapNotNull { (track, key) ->
            track.takeIf { ListSearch.matchesNormalized(normalizedQuery, key) }
        }
    }

    companion object {
        fun songs(tracks: List<Track>): SearchIndex = SearchIndex(
            songs = tracks.map { track ->
                track to ListSearch.normalize(
                    "${track.title} ${track.artist} ${track.album} ${track.albumArtist} ${track.genre} ${track.folderName} ${track.composer}",
                )
            },
        )

        fun <T> keys(items: List<T>, text: (T) -> String): List<Pair<T, String>> =
            items.map { it to ListSearch.nameKey(text(it)) }

        fun <T> filter(items: List<Pair<T, String>>, normalizedQuery: String): List<T> {
            if (normalizedQuery.isEmpty()) return items.map { it.first }
            return items.mapNotNull { (item, key) ->
                item.takeIf { ListSearch.matchesNormalized(normalizedQuery, key) }
            }
        }
    }
}

object QueryDebounce {
    const val DELAY_MS = 140L
}
