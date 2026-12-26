package app.cadence.player.domain

object SmartPlaylistEngine {
    fun favorites(tracks: List<Track>, favoriteIds: Set<Long>): List<Track> =
        tracks.filter { it.id in favoriteIds }

    fun recentlyAdded(tracks: List<Track>, limit: Int = 100): List<Track> =
        tracks.sortedByDescending { it.dateAddedSec }.take(limit)

    fun mostPlayed(tracks: List<Track>, stats: Map<Long, PlayStats>, limit: Int = 100): List<Track> =
        tracks
            .filter { (stats[it.id]?.playCount ?: 0) > 0 }
            .sortedWith(
                compareByDescending<Track> { stats[it.id]?.playCount ?: 0 }
                    .thenByDescending { stats[it.id]?.lastPlayedAt ?: 0L },
            )
            .take(limit)

    fun recentlyPlayed(tracks: List<Track>, stats: Map<Long, PlayStats>, limit: Int = 100): List<Track> =
        tracks
            .filter { (stats[it.id]?.lastPlayedAt ?: 0L) > 0L }
            .sortedByDescending { stats[it.id]?.lastPlayedAt ?: 0L }
            .take(limit)

    fun neverPlayed(tracks: List<Track>, stats: Map<Long, PlayStats>): List<Track> =
        tracks.filter { (stats[it.id]?.playCount ?: 0) == 0 }

    fun resolve(
        kind: SmartPlaylistKind,
        tracks: List<Track>,
        favoriteIds: Set<Long>,
        stats: Map<Long, PlayStats>,
    ): List<Track> = when (kind) {
        SmartPlaylistKind.FAVORITES -> favorites(tracks, favoriteIds)
        SmartPlaylistKind.RECENTLY_ADDED -> recentlyAdded(tracks)
        SmartPlaylistKind.MOST_PLAYED -> mostPlayed(tracks, stats)
        SmartPlaylistKind.RECENTLY_PLAYED -> recentlyPlayed(tracks, stats)
        SmartPlaylistKind.NEVER_PLAYED -> neverPlayed(tracks, stats)
    }
}
