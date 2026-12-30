package app.cadence.player.data

import app.cadence.player.data.db.CadenceDatabase
import app.cadence.player.data.db.FavoriteEntity
import app.cadence.player.data.db.PlayStatsEntity
import app.cadence.player.data.db.PlaylistEntity
import app.cadence.player.data.db.PlaylistItemEntity
import app.cadence.player.data.db.TrackEntity
import app.cadence.player.data.media.MediaStoreScanner
import app.cadence.player.data.prefs.UserPreferences
import app.cadence.player.domain.FolderPaths
import app.cadence.player.domain.LibraryFilters
import app.cadence.player.domain.LibraryOrganizer
import app.cadence.player.domain.LibraryScanDiff
import app.cadence.player.domain.PlayStats
import app.cadence.player.domain.Playlist
import app.cadence.player.domain.SearchResults
import app.cadence.player.domain.SmartPlaylistEngine
import app.cadence.player.domain.SmartPlaylistKind
import app.cadence.player.domain.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class LibraryRepository(
    private val scanner: MediaStoreScanner,
    private val db: CadenceDatabase,
    private val prefs: UserPreferences,
) {
    private val mutex = Mutex()
    private val _tracks = MutableStateFlow<List<Track>>(emptyList())
    val tracks: StateFlow<List<Track>> = _tracks.asStateFlow()
    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()
    private val _favorites = MutableStateFlow<Set<Long>>(emptySet())
    val favorites: StateFlow<Set<Long>> = _favorites.asStateFlow()
    private val _stats = MutableStateFlow<Map<Long, PlayStats>>(emptyMap())
    val stats: StateFlow<Map<Long, PlayStats>> = _stats.asStateFlow()
    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList())
    val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()
    @Volatile
    private var trackMap: Map<Long, Track> = emptyMap()
    @Volatile
    private var cachedLoaded = false

    suspend fun loadCached() = mutex.withLock {
        if (cachedLoaded && _tracks.value.isNotEmpty()) return
        withContext(Dispatchers.IO) {
            val cached = db.trackDao().getAll().map { it.toTrack() }
            if (cached.isNotEmpty()) {
                publishFiltered(cached, currentFilters())
            }
            loadSidecarState()
            cachedLoaded = true
        }
    }

    suspend fun refresh() = mutex.withLock {
        _scanning.value = true
        try {
            withContext(Dispatchers.IO) {
                if (!cachedLoaded) {
                    val cached = db.trackDao().getAll().map { it.toTrack() }
                    if (cached.isNotEmpty()) publishFiltered(cached, currentFilters())
                    cachedLoaded = true
                }
                val filters = currentFilters()
                val cachedEntities = db.trackDao().getAll()
                val live = scanner.scanFingerprints()
                val diff = LibraryScanDiff.diff(cachedEntities.map { it.fingerprint() }, live)
                val merged = if (!diff.hasChanges && cachedEntities.isNotEmpty()) {
                    cachedEntities.map { it.toTrack() }
                } else {
                    val next = if (cachedEntities.isEmpty() || diff.dirtyIds.size > cachedEntities.size / 2) {
                        scanner.scanAll()
                    } else {
                        val unchanged = cachedEntities
                            .filter { it.id in diff.unchanged }
                            .map { it.toTrack() }
                        unchanged + scanner.scanIds(diff.dirtyIds)
                    }.sortedBy { it.title.lowercase() }
                    db.trackDao().applyDiff(
                        upserts = next.filter { cachedEntities.isEmpty() || it.id in diff.dirtyIds }
                            .map { TrackEntity.from(it) },
                        removedIds = diff.removed.toList(),
                    )
                    next
                }
                publishFiltered(merged, filters)
                loadSidecarState()
            }
        } finally {
            _scanning.value = false
        }
    }

    fun track(id: Long): Track? = trackMap[id] ?: _tracks.value.firstOrNull { it.id == id }

    fun tracksByIds(ids: List<Long>): List<Track> = ids.mapNotNull { track(it) }

    fun search(query: String): SearchResults = LibraryOrganizer.search(_tracks.value, query)

    fun smart(kind: SmartPlaylistKind): List<Track> =
        SmartPlaylistEngine.resolve(kind, _tracks.value, _favorites.value, _stats.value)

    suspend fun toggleFavorite(trackId: Long) {
        if (trackId in _favorites.value) {
            db.favoriteDao().remove(trackId)
            _favorites.value = _favorites.value - trackId
        } else {
            db.favoriteDao().add(FavoriteEntity(trackId, System.currentTimeMillis()))
            _favorites.value = _favorites.value + trackId
        }
    }

    suspend fun recordPlay(trackId: Long) {
        val current = db.playStatsDao().get(trackId)
        val next = PlayStatsEntity(
            trackId = trackId,
            playCount = (current?.playCount ?: 0) + 1,
            lastPlayedAt = System.currentTimeMillis(),
        )
        db.playStatsDao().upsert(next)
        _stats.value = _stats.value + (trackId to PlayStats(trackId, next.playCount, next.lastPlayedAt))
    }

    suspend fun createPlaylist(name: String, trackIds: List<Long> = emptyList()): Long {
        val now = System.currentTimeMillis()
        val id = db.playlistDao().insertPlaylist(PlaylistEntity(name = name, createdAt = now, updatedAt = now))
        if (trackIds.isNotEmpty()) {
            db.playlistDao().replaceItems(id, trackIds.mapIndexed { i, trackId -> PlaylistItemEntity(id, i, trackId) })
        }
        reloadPlaylists()
        return id
    }

    suspend fun renamePlaylist(id: Long, name: String) {
        db.playlistDao().rename(id, name, System.currentTimeMillis())
        reloadPlaylists()
    }

    suspend fun deletePlaylist(id: Long) {
        db.playlistDao().deleteItems(id)
        db.playlistDao().deletePlaylist(id)
        reloadPlaylists()
    }

    suspend fun addToPlaylist(id: Long, trackIds: List<Long>) {
        val existing = db.playlistDao().getItems(id).map { it.trackId }
        val merged = existing + trackIds
        db.playlistDao().replaceItems(id, merged.mapIndexed { i, trackId -> PlaylistItemEntity(id, i, trackId) })
        reloadPlaylists()
    }

    suspend fun replacePlaylistTracks(id: Long, trackIds: List<Long>) {
        db.playlistDao().replaceItems(id, trackIds.mapIndexed { i, trackId -> PlaylistItemEntity(id, i, trackId) })
        reloadPlaylists()
    }

    private suspend fun currentFilters(): LibraryFilters {
        val settings = prefs.settings.first()
        return LibraryFilters(
            minDurationMs = settings.minDurationMs,
            includedFolders = settings.includedFolders,
            excludedFolders = settings.excludedFolders,
        )
    }

    private fun publishFiltered(tracks: List<Track>, filters: LibraryFilters) {
        val canonical = tracks.map(FolderPaths::canonicalize)
        val filtered = LibraryOrganizer.applyFilters(canonical, filters)
        trackMap = filtered.associateBy { it.id }
        _tracks.value = filtered
    }

    private suspend fun loadSidecarState() {
        _favorites.value = db.favoriteDao().getIds().toSet()
        _stats.value = db.playStatsDao().getAll().associate {
            it.trackId to PlayStats(it.trackId, it.playCount, it.lastPlayedAt)
        }
        reloadPlaylists()
    }

    private suspend fun reloadPlaylists() {
        _playlists.value = db.playlistDao().getPlaylists().map { entity ->
            Playlist(
                id = entity.id,
                name = entity.name,
                trackIds = db.playlistDao().getItems(entity.id).map { it.trackId },
                createdAt = entity.createdAt,
                updatedAt = entity.updatedAt,
            )
        }
    }
}
