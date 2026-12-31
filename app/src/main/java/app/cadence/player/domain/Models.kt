package app.cadence.player.domain

enum class RepeatMode { OFF, ALL, ONE }

enum class ThemeMode { SYSTEM, LIGHT, DARK, AMOLED }

enum class HeadsetAction { NONE, PLAY_PAUSE, NEXT, PREVIOUS, FAST_FORWARD, REWIND }

enum class FolderBrowseMode { FLAT, TREE }

enum class LibraryBrowseLayout { GRID, LIST }

enum class LibraryTabPosition { TOP, BOTTOM }

data class Track(
    val id: Long,
    val uri: String,
    val path: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumArtist: String,
    val genre: String,
    val durationMs: Long,
    val trackNumber: Int,
    val discNumber: Int,
    val year: Int,
    val dateAddedSec: Long,
    val dateModifiedSec: Long = 0L,
    val sizeBytes: Long,
    val mimeType: String,
    val folderPath: String,
    val folderName: String,
    val albumId: Long,
    val artistId: Long,
    val composer: String = "",
    val bitrate: Int = 0,
)

data class AlbumGroup(
    val albumId: Long,
    val name: String,
    val artist: String,
    val year: Int,
    val trackCount: Int,
    val durationMs: Long,
)

data class ArtistGroup(
    val name: String,
    val trackCount: Int,
    val albumCount: Int,
    val artworkAlbumId: Long = 0L,
)

data class GenreGroup(
    val name: String,
    val trackCount: Int,
)

data class FolderGroup(
    val path: String,
    val name: String,
    val trackCount: Int,
    val parentPath: String,
)

data class FolderNode(
    val path: String,
    val name: String,
    val children: List<FolderNode>,
    val trackCount: Int,
)

data class Playlist(
    val id: Long,
    val name: String,
    val trackIds: List<Long>,
    val createdAt: Long,
    val updatedAt: Long,
)

data class QueueSnapshot(
    val id: Long,
    val name: String,
    val trackIds: List<Long>,
    val currentIndex: Int,
    val positionMs: Long,
    val shuffleEnabled: Boolean,
    val repeatMode: RepeatMode,
    val shuffleOrder: List<Int>,
    val sortOrder: Int,
)

data class PlayStats(
    val trackId: Long,
    val playCount: Int,
    val lastPlayedAt: Long,
)

data class EqPreset(
    val id: Long,
    val name: String,
    val bandLevels: List<Int>,
    val bassBoost: Int,
    val virtualizer: Int,
    val reverb: Int,
    val builtIn: Boolean,
)

data class ReplayGainInfo(
    val trackGainDb: Float? = null,
    val albumGainDb: Float? = null,
    val trackPeak: Float? = null,
    val albumPeak: Float? = null,
) {
    val hasAny: Boolean
        get() = trackGainDb != null || albumGainDb != null
}

data class TagFields(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val albumArtist: String = "",
    val genre: String = "",
    val year: String = "",
    val trackNumber: String = "",
    val discNumber: String = "",
    val composer: String = "",
    val comment: String = "",
    val lyrics: String = "",
)

data class LyricLine(
    val timeMs: Long,
    val text: String,
)

data class LrcDocument(
    val lines: List<LyricLine>,
    val offsetMs: Long = 0L,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val synced: Boolean = true,
    val raw: String = "",
)

data class M3uEntry(
    val path: String,
    val title: String? = null,
    val durationSec: Int? = null,
)

data class SearchResults(
    val songs: List<Track> = emptyList(),
    val albums: List<AlbumGroup> = emptyList(),
    val artists: List<ArtistGroup> = emptyList(),
    val folders: List<FolderGroup> = emptyList(),
    val genres: List<GenreGroup> = emptyList(),
)

data class SleepTimerState(
    val active: Boolean = false,
    val remainingMs: Long = 0L,
    val tracksRemaining: Int? = null,
    val endOfTrack: Boolean = false,
    val fadeOut: Boolean = true,
)

data class AbRepeatState(
    val pointAMs: Long? = null,
    val pointBMs: Long? = null,
) {
    val enabled: Boolean get() = pointAMs != null && pointBMs != null && pointBMs > pointAMs
}

enum class SmartPlaylistKind {
    FAVORITES,
    RECENTLY_ADDED,
    MOST_PLAYED,
    RECENTLY_PLAYED,
    NEVER_PLAYED,
}

data class LibraryFilters(
    val minDurationMs: Long = 30_000L,
    val includedFolders: Set<String> = emptySet(),
    val excludedFolders: Set<String> = emptySet(),
)
