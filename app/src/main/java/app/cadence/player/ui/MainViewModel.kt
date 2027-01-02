package app.cadence.player.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.cadence.player.CadenceApp
import app.cadence.player.data.media.StorageVolumeCatalog
import app.cadence.player.data.prefs.CadenceSettings
import app.cadence.player.data.tags.TagWriteResult
import app.cadence.player.data.db.AudiobookProgressEntity
import app.cadence.player.domain.Audiobook
import app.cadence.player.domain.AudiobookCatalog
import app.cadence.player.domain.AudiobookProgress
import app.cadence.player.domain.AbRepeatState
import app.cadence.player.domain.Destination
import app.cadence.player.domain.DestinationOrder
import app.cadence.player.domain.EverythingResults
import app.cadence.player.domain.FolderBrowseMode
import app.cadence.player.domain.FolderPaths
import app.cadence.player.domain.LibraryIndex
import app.cadence.player.domain.LibraryOrganizer
import app.cadence.player.domain.LibraryTab
import app.cadence.player.domain.LibraryTabLayout
import app.cadence.player.domain.ListSearch
import app.cadence.player.domain.NavBarOrder
import app.cadence.player.domain.LrcDocument
import app.cadence.player.domain.M3uCodec
import app.cadence.player.domain.PlaybackUiPolicy
import app.cadence.player.domain.QueueSnapshot
import app.cadence.player.domain.RepeatMode
import app.cadence.player.domain.QueryDebounce
import app.cadence.player.domain.SearchIndex
import app.cadence.player.domain.SearchResults
import app.cadence.player.domain.SmartPlaylistKind
import app.cadence.player.domain.StorageLabels
import app.cadence.player.domain.StorageVolumeLabel
import app.cadence.player.domain.TagFields
import app.cadence.player.domain.ThemeMode
import app.cadence.player.domain.Track
import app.cadence.player.playback.NowPlayingState
import app.cadence.player.playback.PlaybackService
import app.cadence.player.ui.components.AlbumArtLoader
import app.cadence.player.widget.PlaybackWidgetProvider
import app.cadence.player.widget.WidgetState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class LibraryUiState(
    val tracks: List<Track> = emptyList(),
    val musicTracks: List<Track> = emptyList(),
    val audiobooks: List<app.cadence.player.domain.Audiobook> = emptyList(),
    val audiobookProgress: Map<String, app.cadence.player.domain.AudiobookProgress> = emptyMap(),
    val scanning: Boolean = false,
    val favorites: Set<Long> = emptySet(),
    val queues: List<QueueSnapshot> = emptyList(),
    val activeQueue: QueueSnapshot? = null,
    val nowPlaying: NowPlayingState = NowPlayingState(),
    val settings: CadenceSettings = CadenceSettings(),
    val searchQuery: String = "",
    val searchResults: SearchResults = SearchResults(),
    val everything: EverythingResults = EverythingResults(),
    val lyrics: LrcDocument = LrcDocument(emptyList(), synced = false),
    val lyricsOffsetMs: Long = 0L,
    val selectedIds: Set<Long> = emptySet(),
    val selectionMode: Boolean = false,
    val message: String? = null,
    val pendingWrite: TagWriteResult.NeedsPermission? = null,
    val abRepeat: AbRepeatState = AbRepeatState(),
    val albums: List<app.cadence.player.domain.AlbumGroup> = emptyList(),
    val artists: List<app.cadence.player.domain.ArtistGroup> = emptyList(),
    val albumArtists: List<app.cadence.player.domain.ArtistGroup> = emptyList(),
    val genres: List<app.cadence.player.domain.GenreGroup> = emptyList(),
    val folders: List<app.cadence.player.domain.FolderGroup> = emptyList(),
    val folderTree: app.cadence.player.domain.FolderNode = LibraryIndex.EMPTY.folderTree,
    val playlists: List<app.cadence.player.domain.Playlist> = emptyList(),
    val selectedLibraryTab: LibraryTab = LibraryTab.FOLDERS,
    val storageVolumes: List<StorageVolumeLabel> = emptyList(),
)

@OptIn(kotlinx.coroutines.FlowPreview::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as CadenceApp
    private val container = app.container

    private val searchQuery = MutableStateFlow("")
    private val songSearchIndex = MutableStateFlow(SearchIndex())
    private val searchResults = MutableStateFlow(SearchResults())
    private val everything = MutableStateFlow(EverythingResults())
    private val lyrics = MutableStateFlow(LrcDocument(emptyList(), synced = false))
    private val lyricsOffset = MutableStateFlow(0L)
    private val selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    private val selectionMode = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)
    private val pendingWrite = MutableStateFlow<TagWriteResult.NeedsPermission?>(null)
    private val abRepeat = MutableStateFlow(AbRepeatState())
    private val settingsState = MutableStateFlow(CadenceSettings())
    private val libraryIndex = MutableStateFlow(LibraryIndex.EMPTY)
    private val selectedLibraryTab = MutableStateFlow(LibraryTab.FOLDERS)
    private val storageVolumes = MutableStateFlow(StorageVolumeCatalog.load(application))
    private val audiobookProgress = MutableStateFlow<Map<String, app.cadence.player.domain.AudiobookProgress>>(emptyMap())
    private var playingBookId: String? = null

    val positionMs: StateFlow<Long> = container.playback.positionMs
    val seekStatus = container.playback.seekStatus
    val mp3Indexing = container.mp3Indexes.indexing

    fun ensureMp3Index(track: Track?) {
        if (track != null) container.mp3Indexes.request(track)
    }

    fun mp3IndexDurationMs(track: Track?): Long {
        if (track == null || !container.mp3Indexes.isMp3(track)) return 0L
        val durationUs = container.mp3Indexes.indexFor(track.uri)?.durationUs ?: return 0L
        return if (durationUs > 0L) durationUs / 1000L else 0L
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        combine(
            combine(container.library.tracks, container.library.scanning, container.library.favorites) { t, s, f -> Triple(t, s, f) },
            combine(container.queues.queues, container.queues.active, container.playback.state) { q, a, n -> Triple(q, a, n) },
            combine(searchQuery, searchResults, everything, lyrics, lyricsOffset) { q, results, all, l, o ->
                SearchBundle(q, results, all, l, o)
            },
            combine(selectedIds, selectionMode, message) { s, m, msg -> Triple(s, m, msg) },
            combine(settingsState, pendingWrite, abRepeat, libraryIndex, container.library.playlists) { set, pending, ab, index, lists ->
                ExtraUi(set, pending, ab, index, lists)
            },
        ) { library, playback, search, selection, extra ->
            LibraryUiState(
                tracks = library.first,
                musicTracks = AudiobookCatalog.musicTracks(
                    library.first,
                    extra.settings.audiobookFolders,
                    extra.settings.hideAudiobooksFromLibrary,
                    extra.settings.audiobookFiles,
                ),
                audiobooks = AudiobookCatalog.books(
                    library.first,
                    extra.settings.audiobookFolders,
                    extra.settings.audiobookFiles,
                ),
                audiobookProgress = audiobookProgress.value,
                scanning = library.second,
                favorites = library.third,
                queues = playback.first,
                activeQueue = playback.second,
                nowPlaying = playback.third,
                settings = extra.settings,
                searchQuery = search.query,
                searchResults = search.results,
                everything = search.everything,
                lyrics = search.lyrics,
                lyricsOffsetMs = search.offset,
                selectedIds = selection.first,
                selectionMode = selection.second,
                message = selection.third,
                pendingWrite = extra.pending,
                abRepeat = extra.abRepeat,
                albums = extra.index.albums,
                artists = extra.index.artists,
                albumArtists = extra.index.albumArtists,
                genres = extra.index.genres,
                folders = extra.index.folders,
                folderTree = extra.index.folderTree,
                playlists = extra.playlists,
            )
        },
        combine(selectedLibraryTab, storageVolumes, audiobookProgress) { tab, volumes, progress ->
            Triple(tab, volumes, progress)
        },
    ) { state, tabAndVolumes ->
        state.copy(
            selectedLibraryTab = state.settings.libraryTabs.resolveActive(tabAndVolumes.first),
            storageVolumes = tabAndVolumes.second,
            audiobookProgress = tabAndVolumes.third,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    init {
        viewModelScope.launch {
            container.prefs.settings.collect { settings ->
                val previous = settingsState.value
                settingsState.value = settings
                selectedLibraryTab.value = settings.libraryTabs.resolveActive(selectedLibraryTab.value)
                if (previous.audiobookFolders != settings.audiobookFolders ||
                    previous.audiobookFiles != settings.audiobookFiles ||
                    previous.hideAudiobooksFromLibrary != settings.hideAudiobooksFromLibrary
                ) {
                    rebuildIndex(container.library.tracks.value)
                }
            }
        }
        viewModelScope.launch {
            audiobookProgress.value = container.db.audiobookProgressDao().getAll().associate {
                it.bookId to AudiobookProgress(it.bookId, it.trackId, it.positionMs)
            }
        }
        viewModelScope.launch {
            var wasPlaying = false
            while (isActive) {
                val playing = container.playback.state.value.isPlaying
                if (playing || wasPlaying) saveAudiobookProgress()
                wasPlaying = playing
                delay(if (playing) 8_000 else 1_000)
            }
        }
        viewModelScope.launch {
            container.library.tracks.collectLatest { tracks ->
                storageVolumes.value = StorageLabels.merge(
                    StorageVolumeCatalog.load(getApplication()),
                    tracks.map { it.folderPath },
                )
                val previousTabs = libraryIndex.value.indexedTabs
                val active = settingsState.value.libraryTabs.resolveActive(selectedLibraryTab.value)
                val seeded = withContext(Dispatchers.Default) {
                    val music = musicTracksFor(tracks)
                    var index = LibraryIndex.skeleton(tracks, music)
                    (previousTabs + active).forEach { tab -> index = index.withTab(tab, music) }
                    index
                }
                libraryIndex.value = seeded
                indexAllTabs()
            }
        }
        viewModelScope.launch {
            combine(container.library.tracks, settingsState) { tracks, settings -> tracks to settings }
                .collectLatest { (tracks, settings) ->
                    val music = AudiobookCatalog.musicTracks(
                        tracks,
                        settings.audiobookFolders,
                        settings.hideAudiobooksFromLibrary,
                        settings.audiobookFiles,
                    )
                    songSearchIndex.value = withContext(Dispatchers.Default) { SearchIndex.songs(music) }
                }
        }
        viewModelScope.launch {
            searchQuery.collectLatest { query ->
                    if (query.isBlank()) {
                        searchResults.value = SearchResults()
                        everything.value = EverythingResults()
                    } else {
                        val index = songSearchIndex.value
                        val library = libraryIndex.value
                        val settings = settingsState.value
                        val built = withContext(Dispatchers.Default) {
                            val normalized = ListSearch.normalize(query)
                            val songs = index.filterSongs(normalized)
                            val indexed = library.withAllTabs()
                            val books = AudiobookCatalog.books(
                                container.library.tracks.value,
                                settings.audiobookFolders,
                                settings.audiobookFiles,
                            )
                            songs to EverythingResults.build(
                                normalizedQuery = normalized,
                                songs = songs,
                                albums = indexed.albums,
                                artists = indexed.artists,
                                albumArtists = indexed.albumArtists,
                                folders = indexed.folders,
                                playlists = container.library.playlists.value,
                                audiobooks = books,
                            )
                        }
                        searchResults.value = SearchResults(songs = built.first)
                        everything.value = built.second
                    }
                }
        }
        viewModelScope.launch {
            while (isActive) {
                container.playback.refreshPosition()
                val now = container.playback.state.value
                val title = now.title.ifBlank { "Cadence" }
                val artist = now.artist.ifBlank { "Nothing playing" }
                if (WidgetState.title != title || WidgetState.artist != artist || WidgetState.playing != now.isPlaying) {
                    WidgetState.title = title
                    WidgetState.artist = artist
                    WidgetState.playing = now.isPlaying
                }
                val keepTicking = now.isPlaying || container.playback.seekStatus.value.playWhenReady
                delay(if (keepTicking) 250 else 1_000)
            }
        }
        viewModelScope.launch {
            var loadedTrackId: Long? = Long.MIN_VALUE
            combine(
                container.playback.state.map { it.trackId }.distinctUntilChanged(),
                container.library.tracks,
            ) { id, tracks -> id to tracks.size }
                .collectLatest { (id, _) ->
                    val track = id?.let { container.library.track(it) }
                    if (id != null && track == null) return@collectLatest
                    if (!PlaybackUiPolicy.shouldReloadLyrics(loadedTrackId, id) && track != null) {
                        return@collectLatest
                    }
                    loadedTrackId = id
                    if (track == null) {
                        lyrics.value = LrcDocument(emptyList(), synced = false)
                        lyricsOffset.value = 0L
                        return@collectLatest
                    }
                    val document = container.lyrics.load(track)
                    lyrics.value = document
                    lyricsOffset.value = document.offsetMs
                }
        }
    }

    fun onFirstFrame() {
        container.playback.connect()
    }

    fun onPermissionGranted() {
        viewModelScope.launch {
            container.library.loadCached()
            container.playback.reloadQueue(play = false)
            container.library.refresh()
            container.playback.reloadQueue(play = false)
        }
    }

    fun rescan() {
        viewModelScope.launch { container.library.refresh() }
    }

    fun setSearch(query: String) {
        searchQuery.value = query
    }

    fun playTracks(tracks: List<Track>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        container.playback.playTracks(tracks.map { it.id }, startIndex)
    }

    fun shuffleTracks(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        playTracks(tracks.shuffled())
    }

    fun playPause() {
        container.playback.playPause()
        viewModelScope.launch { saveAudiobookProgress() }
    }
    fun next() = container.playback.next()
    fun previous() = container.playback.previous()
    fun seekTo(position: Long) = container.playback.seekTo(position, caller = "now-playing")

    fun playNext(tracks: List<Track>) {
        viewModelScope.launch {
            container.queues.mutate { playNext(tracks.map { it.id }) }
            container.playback.reloadQueue(play = container.playback.state.value.isPlaying)
            message.value = "Playing next"
        }
    }

    fun addToQueue(tracks: List<Track>) {
        viewModelScope.launch {
            container.queues.mutate { addToQueue(tracks.map { it.id }) }
            container.playback.reloadQueue(play = container.playback.state.value.isPlaying)
            message.value = "Added to queue"
        }
    }

    fun sendToQueue(queueId: Long, tracks: List<Track>) {
        viewModelScope.launch {
            container.queues.mutate { sendToQueue(queueId, tracks.map { it.id }) }
            message.value = "Sent to another queue"
        }
    }

    fun createQueue(name: String) {
        viewModelScope.launch {
            runCatching { container.queues.mutate { createQueue(name) } }
                .onFailure { message.value = it.message }
        }
    }

    fun renameQueue(id: Long, name: String) {
        viewModelScope.launch { container.queues.mutate { renameQueue(id, name) } }
    }

    fun duplicateQueue(id: Long) {
        viewModelScope.launch {
            runCatching { container.queues.mutate { duplicateQueue(id) } }
                .onFailure { message.value = it.message }
        }
    }

    fun deleteQueue(id: Long) {
        viewModelScope.launch {
            runCatching {
                container.queues.mutate { deleteQueue(id) }
                container.playback.reloadQueue(play = false)
            }.onFailure { message.value = it.message }
        }
    }

    fun clearQueue(id: Long) {
        viewModelScope.launch {
            container.queues.mutate { clearQueue(id) }
            if (container.queues.snapshot().id == id) container.playback.reloadQueue(play = false)
        }
    }

    fun switchQueue(id: Long) {
        viewModelScope.launch {
            container.queues.mutate { switchQueue(id) }
            container.playback.reloadQueue(play = true)
        }
    }

    fun reorderQueues(from: Int, to: Int) {
        viewModelScope.launch { container.queues.mutate { reorderQueues(from, to) } }
    }

    fun moveQueueTrack(from: Int, to: Int) {
        viewModelScope.launch {
            container.queues.mutate { moveTrack(from, to) }
            container.playback.reloadQueue(play = container.playback.state.value.isPlaying)
        }
    }

    fun removeQueueTrack(index: Int) {
        viewModelScope.launch {
            container.queues.mutate { removeAt(index) }
            container.playback.reloadQueue(play = container.playback.state.value.isPlaying)
        }
    }

    fun toggleShuffle() {
        viewModelScope.launch {
            val enabled = !(container.queues.snapshot().shuffleEnabled)
            container.queues.mutate { setShuffle(enabled) }
            container.playback.reloadQueue(play = container.playback.state.value.isPlaying)
        }
    }

    fun cycleRepeat() {
        viewModelScope.launch {
            val snapshot = container.queues.mutate { cycleRepeat() }
            val playerMode = when (snapshot.repeatMode) {
                RepeatMode.OFF -> androidx.media3.common.Player.REPEAT_MODE_OFF
                RepeatMode.ALL -> androidx.media3.common.Player.REPEAT_MODE_ALL
                RepeatMode.ONE -> androidx.media3.common.Player.REPEAT_MODE_ONE
            }
            container.playback.setRepeat(playerMode)
        }
    }

    fun toggleFavorite(trackId: Long) {
        viewModelScope.launch { container.library.toggleFavorite(trackId) }
    }

    fun smart(kind: SmartPlaylistKind) = container.library.smart(kind)
    fun albums() = libraryIndex.value.albums
    fun artists() = libraryIndex.value.artists
    fun albumArtists() = libraryIndex.value.albumArtists
    fun genres() = libraryIndex.value.genres
    fun folders() = libraryIndex.value.folders
    fun folderTree() = libraryIndex.value.folderTree
    fun playlists() = container.library.playlists.value
    fun tracksInFolder(path: String) = libraryIndex.value.tracksInFolder(path)
    fun tracksDirectlyInFolder(path: String) = libraryIndex.value.tracksDirectlyInFolder(path)
    fun tracksForFolderPlayback(path: String, includeSubfolders: Boolean) =
        libraryIndex.value.tracksForFolderPlayback(path, includeSubfolders)
    fun tracksInAlbum(albumId: Long) = libraryIndex.value.tracksInAlbum(albumId)
    fun tracksByArtist(name: String) = libraryIndex.value.tracksByArtist(name)
    fun tracksByAlbumArtist(name: String) = libraryIndex.value.tracksByAlbumArtist(name)
    fun tracksByGenre(name: String) = libraryIndex.value.tracksByGenre(name)
    fun tracksByIds(ids: List<Long>) = container.library.tracksByIds(ids)
    fun currentTrack(): Track? = container.playback.state.value.trackId?.let { container.library.track(it) }

    fun enterSelection(id: Long) {
        selectionMode.value = true
        selectedIds.value = setOf(id)
    }

    fun toggleSelected(id: Long) {
        selectedIds.value = selectedIds.value.toMutableSet().also {
            if (!it.add(id)) it.remove(id)
        }
        if (selectedIds.value.isEmpty()) selectionMode.value = false
    }

    fun clearSelection() {
        selectedIds.value = emptySet()
        selectionMode.value = false
    }

    fun selectedTracks(): List<Track> = container.library.tracksByIds(selectedIds.value.toList())

    fun createPlaylist(name: String, tracks: List<Track>) {
        viewModelScope.launch { container.library.createPlaylist(name, tracks.map { it.id }) }
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch { container.library.deletePlaylist(id) }
    }

    fun addToPlaylist(id: Long, tracks: List<Track>) {
        viewModelScope.launch { container.library.addToPlaylist(id, tracks.map { it.id }) }
    }

    fun importM3u(uri: Uri) {
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            } ?: return@launch
            val matched = withContext(Dispatchers.Default) {
                val entries = M3uCodec.parse(text)
                M3uCodec.matchTracks(entries, container.library.tracks.value)
            }
            val name = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Imported playlist"
            container.library.createPlaylist(name, matched.map { it.id })
            message.value = "Imported ${matched.size} tracks"
        }
    }

    fun exportM3u(uri: Uri, tracks: List<Track>) {
        viewModelScope.launch {
            val content = withContext(Dispatchers.Default) { M3uCodec.export(tracks) }
            withContext(Dispatchers.IO) {
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }
            }
            message.value = "Playlist exported"
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            container.backup.exportTo(uri)
                .onSuccess { message.value = "Backup saved" }
                .onFailure { message.value = it.message }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            container.backup.importFrom(uri)
                .onSuccess {
                    container.queues.load()
                    container.library.refresh()
                    message.value = "Backup restored"
                }
                .onFailure { message.value = it.message }
        }
    }

    fun updateSettings(transform: (CadenceSettings) -> CadenceSettings) {
        viewModelScope.launch { container.prefs.update(transform) }
    }

    fun setTheme(mode: ThemeMode) = updateSettings { it.copy(themeMode = mode) }
    fun setFolderMode(mode: FolderBrowseMode) = updateSettings { it.copy(folderBrowseMode = mode) }

    fun selectLibraryTab(tab: LibraryTab) {
        val resolved = settingsState.value.libraryTabs.resolveActive(tab)
        selectedLibraryTab.value = resolved
        if (!libraryIndex.value.isIndexed(resolved)) {
            viewModelScope.launch { indexTab(resolved) }
        }
    }

    private suspend fun indexTab(tab: LibraryTab) {
        while (true) {
            val current = libraryIndex.value
            if (current.isIndexed(tab)) return
            val next = withContext(Dispatchers.Default) { current.withTab(tab, current.musicTracks) }
            if (libraryIndex.compareAndSet(current, next)) return
        }
    }

    private suspend fun indexAllTabs() {
        while (true) {
            val current = libraryIndex.value
            if (LibraryTab.DEFAULT_ORDER.all { current.isIndexed(it) }) return
            val next = withContext(Dispatchers.Default) { current.withAllTabs() }
            if (libraryIndex.compareAndSet(current, next)) return
        }
    }

    fun setLibraryTabVisible(tab: LibraryTab, visible: Boolean) {
        updateLibraryTabs { it.setVisible(tab, visible) }
    }

    fun moveLibraryTab(tab: LibraryTab, delta: Int) {
        updateLibraryTabs { it.move(tab, delta) }
    }

    fun setVisibleLibraryTabOrder(visibleOrder: List<LibraryTab>) {
        updateLibraryTabs { it.withVisibleOrder(visibleOrder) }
    }

    fun setDestinationOrder(order: List<Destination>) {
        updateSettings { settings ->
            settings.copy(destinationOrder = settings.destinationOrder.reorderVisible(order))
        }
    }

    fun setNavBarOrder(visibleOrder: List<String>) {
        updateSettings { settings ->
            settings.copy(
                navBarOrder = settings.navBarOrder.reorderShown(
                    visibleOrder,
                    visibleOrder.toSet(),
                    settings.libraryTabs,
                    settings.destinationOrder,
                ),
            )
        }
    }

    fun setAudiobookFile(track: Track, enabled: Boolean) {
        val key = AudiobookCatalog.fileKey(track)
        if (key.isBlank()) return
        updateSettings { settings ->
            val next = if (enabled) settings.audiobookFiles + key else settings.audiobookFiles - key - track.id.toString()
            settings.copy(audiobookFiles = next)
        }
    }

    fun setAudiobookFolder(path: String, enabled: Boolean) {
        val normalized = FolderPaths.normalize(path)
        if (normalized.isEmpty()) return
        updateSettings { settings ->
            val next = if (enabled) settings.audiobookFolders + normalized else settings.audiobookFolders - normalized
            settings.copy(audiobookFolders = next)
        }
    }

    fun playAudiobook(book: Audiobook, resume: Boolean, startIndex: Int? = null) {
        if (book.chapters.isEmpty()) return
        viewModelScope.launch {
            val progress = audiobookProgress.value[book.id]
            val (resumeIndex, resumePosition) = if (startIndex != null) {
                startIndex.coerceIn(0, book.chapters.lastIndex) to 0L
            } else if (resume) {
                AudiobookCatalog.resume(book.chapters, progress)
            } else {
                0 to 0L
            }
            playingBookId = book.id
            container.queues.mutate {
                val queue = ensureAudiobookQueue()
                switchQueue(queue.id)
                replace(queue.id, book.chapters.map { it.id }, resumeIndex, resumePosition)
                setShuffle(false)
            }
            container.playback.reloadQueue(play = true)
            container.mp3Indexes.requestAll(book.chapters)
            saveAudiobookProgress()
        }
    }

    fun seekBy(deltaMs: Long) {
        val now = container.playback.state.value
        val target = (container.playback.positionMs.value + deltaMs).coerceIn(0L, now.durationMs.coerceAtLeast(0L))
        container.playback.seekTo(target, caller = "seek-by")
    }

    fun playPauseAndSave() {
        container.playback.playPause()
        viewModelScope.launch { saveAudiobookProgress() }
    }

    private fun musicTracksFor(tracks: List<Track>): List<Track> {
        val settings = settingsState.value
        return AudiobookCatalog.musicTracks(
            tracks,
            settings.audiobookFolders,
            settings.hideAudiobooksFromLibrary,
            settings.audiobookFiles,
        )
    }

    private suspend fun rebuildIndex(tracks: List<Track>) {
        val music = musicTracksFor(tracks)
        val seeded = withContext(Dispatchers.Default) {
            LibraryIndex.skeleton(tracks, music).withAllTabs()
        }
        libraryIndex.value = seeded
    }

    private suspend fun saveAudiobookProgress() {
        val bookId = playingBookId ?: return
        if (container.queues.snapshot().name != AudiobookCatalog.QUEUE_NAME) return
        val trackId = container.playback.state.value.trackId ?: return
        val position = container.playback.positionMs.value
        val progress = AudiobookProgress(bookId, trackId, position)
        audiobookProgress.value = audiobookProgress.value + (bookId to progress)
        withContext(Dispatchers.IO) {
            container.db.audiobookProgressDao().upsert(
                AudiobookProgressEntity(bookId, trackId, position, System.currentTimeMillis()),
            )
        }
    }

    fun playExistingQueue(id: Long, startIndex: Int = 0, shuffle: Boolean = false) {
        viewModelScope.launch {
            container.queues.mutate {
                switchQueue(id)
                if (shuffle && !active().shuffleEnabled) setShuffle(true)
                setCurrentIndex(startIndex)
            }
            val empty = container.queues.snapshot().trackIds.isEmpty()
            container.playback.reloadQueue(play = !empty)
        }
    }

    fun setDestinationVisible(destination: Destination, visible: Boolean) {
        updateSettings { settings ->
            settings.copy(destinationOrder = settings.destinationOrder.setVisible(destination, visible))
        }
    }

    fun resetLibraryTabs() {
        updateLibraryTabs { it.reset() }
        updateSettings { settings ->
            settings.copy(destinationOrder = DestinationOrder(), navBarOrder = NavBarOrder())
        }
    }

    private fun updateLibraryTabs(transform: (LibraryTabLayout) -> LibraryTabLayout) {
        updateSettings { settings ->
            val next = transform(settings.libraryTabs).normalized()
            selectedLibraryTab.value = next.resolveActive(selectedLibraryTab.value)
            settings.copy(libraryTabs = next)
        }
    }

    fun setLyricsOffset(offset: Long) {
        lyricsOffset.value = offset
        currentTrack()?.let { track ->
            viewModelScope.launch { container.lyrics.saveOffset(track.id, offset) }
        }
    }

    fun saveLyrics(content: String) {
        val track = currentTrack() ?: return
        viewModelScope.launch {
            container.lyrics.saveSidecar(track, content)
            lyrics.value = container.lyrics.load(track)
            message.value = "Lyrics saved"
        }
    }

    fun sleepMinutes(minutes: Int) {
        container.playback.send(PlaybackService.ACTION_SLEEP_MINUTES, android.os.Bundle().apply { putInt("minutes", minutes) })
        message.value = "Sleep timer set for $minutes min"
    }

    fun sleepTracks(count: Int) {
        container.playback.send(PlaybackService.ACTION_SLEEP_TRACKS, android.os.Bundle().apply { putInt("count", count) })
    }

    fun sleepEndOfTrack() {
        container.playback.send(PlaybackService.ACTION_SLEEP_END)
    }

    fun cancelSleep() = container.playback.send(PlaybackService.ACTION_SLEEP_CANCEL)

    fun setAbA() {
        container.playback.send(PlaybackService.ACTION_AB_SET_A)
        abRepeat.value = abRepeat.value.copy(pointAMs = container.playback.positionMs.value)
    }

    fun setAbB() {
        container.playback.send(PlaybackService.ACTION_AB_SET_B)
        abRepeat.value = abRepeat.value.copy(pointBMs = container.playback.positionMs.value)
    }

    fun clearAb() {
        container.playback.send(PlaybackService.ACTION_AB_CLEAR)
        abRepeat.value = AbRepeatState()
    }

    fun applySpeed(speed: Float, pitch: Float) {
        updateSettings { it.copy(playbackSpeed = speed, playbackPitch = pitch) }
        container.playback.send(
            PlaybackService.ACTION_APPLY_SPEED,
            android.os.Bundle().apply {
                putFloat("speed", speed)
                putFloat("pitch", pitch)
            },
        )
    }

    suspend fun loadTags(track: Track): TagFields = container.tagEditor.read(track)

    fun saveTags(track: Track, fields: TagFields, artwork: ByteArray?) {
        viewModelScope.launch {
            when (val result = container.tagEditor.write(track, fields, artwork)) {
                TagWriteResult.Success -> {
                    AlbumArtLoader.invalidate()
                    container.library.refresh()
                    message.value = "Tags saved"
                }
                is TagWriteResult.NeedsPermission -> pendingWrite.value = result
                is TagWriteResult.Failed -> message.value = result.message
            }
        }
    }

    fun saveBatchTags(fields: TagFields) {
        viewModelScope.launch {
            when (val result = container.tagEditor.writeBatch(selectedTracks(), fields)) {
                TagWriteResult.Success -> {
                    AlbumArtLoader.invalidate()
                    container.library.refresh()
                    clearSelection()
                    message.value = "Batch tags saved"
                }
                is TagWriteResult.NeedsPermission -> pendingWrite.value = result
                is TagWriteResult.Failed -> message.value = result.message
            }
        }
    }

    fun retryPendingWrite() {
        val pending = pendingWrite.value ?: return
        viewModelScope.launch {
            when (val result = pending.retry()) {
                TagWriteResult.Success -> {
                    pendingWrite.value = null
                    AlbumArtLoader.invalidate()
                    container.library.refresh()
                    message.value = "Tags saved"
                }
                is TagWriteResult.NeedsPermission -> pendingWrite.value = result
                is TagWriteResult.Failed -> {
                    pendingWrite.value = null
                    message.value = result.message
                }
            }
        }
    }

    fun consumeMessage() {
        message.value = null
    }

    fun handleWidgetAction(action: String?) {
        when (action) {
            PlaybackWidgetProvider.ACTION_PLAY_PAUSE -> playPause()
            PlaybackWidgetProvider.ACTION_NEXT -> next()
            PlaybackWidgetProvider.ACTION_PREV -> previous()
        }
    }

    override fun onCleared() {
        container.playback.release()
        super.onCleared()
    }
}

private data class SearchBundle(
    val query: String,
    val results: SearchResults,
    val everything: EverythingResults,
    val lyrics: LrcDocument,
    val offset: Long,
)

private data class ExtraUi(
    val settings: CadenceSettings,
    val pending: TagWriteResult.NeedsPermission?,
    val abRepeat: AbRepeatState,
    val index: LibraryIndex,
    val playlists: List<app.cadence.player.domain.Playlist>,
)
