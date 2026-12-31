package app.cadence.player.domain

data class ArtistAlbumSection(
    val albumId: Long,
    val name: String,
    val year: Int,
    val tracks: List<Track>,
) {
    val artworkAlbumId: Long get() = albumId
}

object ArtistAlbumGrouping {
    fun sections(tracks: List<Track>): List<ArtistAlbumSection> {
        return tracks
            .groupBy { it.albumId to it.album.ifBlank { "Unknown album" } }
            .map { (key, items) ->
                ArtistAlbumSection(
                    albumId = key.first,
                    name = key.second,
                    year = items.maxOf { it.year },
                    tracks = items.sortedWith(trackOrder),
                )
            }
            .sortedWith(albumOrder)
    }

    fun playbackOrder(tracks: List<Track>): List<Track> =
        sections(tracks).flatMap { it.tracks }

    private val trackOrder = compareBy<Track>(
        { it.discNumber },
        { it.trackNumber },
        { it.title.lowercase() },
    )

    private val albumOrder = compareBy<ArtistAlbumSection>(
        { if (it.year > 0) 0 else 1 },
        { if (it.year > 0) it.year else Int.MAX_VALUE },
        { it.name.lowercase() },
    )
}
