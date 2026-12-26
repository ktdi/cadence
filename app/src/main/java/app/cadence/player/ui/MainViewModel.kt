package app.cadence.player.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.cadence.player.CadenceApp
import app.cadence.player.data.prefs.CadenceSettings
import app.cadence.player.data.tags.TagWriteResult
import app.cadence.player.domain.AbRepeatState
import app.cadence.player.domain.FolderBrowseMode
import app.cadence.player.domain.LibraryOrganizer
import app.cadence.player.domain.LrcDocument
import app.cadence.player.domain.M3uCodec
import app.cadence.player.domain.QueueSnapshot
import app.cadence.player.domain.RepeatMode
import app.cadence.player.domain.SearchResults
import app.cadence.player.domain.SmartPlaylistKind
import app.cadence.player.domain.TagFields
import app.cadence.player.domain.ThemeMode
import app.cadence.player.domain.Track
import app.cadence.player.playback.NowPlayingState
import app.cadence.player.playback.PlaybackService
import app.cadence.player.widget.PlaybackWidgetProvider
import app.cadence.player.widget.WidgetState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class LibraryUiState(
    val tracks: List<Track> = emptyList(),
    val scanning: Boolean = false,
    val favorites: Set<Long> = emptySet(),
    val queues: List<QueueSnapshot> = emptyList(),
    val activeQueue: QueueSnapshot? = null,
    val nowPlaying: NowPlayingState = NowPlayingState(),
    val settings: CadenceSettings = CadenceSettings(),
    val searchQuery: String = "",
    val searchResults: SearchResults = SearchResults(),
    val lyrics: LrcDocument = LrcDocument(emptyList(), synced = false),
    val lyricsOffsetMs: Long = 0L,
    val selectedIds: Set<Long> = emptySet(),
    val selectionMode: Boolean = false,
    val message: String? = null,
    val pendingWrite: TagWriteResult.NeedsPermission? = null,
    val abRepeat: AbRepeatState = AbRepeatState(),
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as CadenceApp
    private val container = app.container

    private val searchQuery = MutableStateFlow("")
    private val lyrics = MutableStateFlow(LrcDocument(emptyList(), synced = false))
    private val lyricsOffset = MutableStateFlow(0L)
    private val selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    private val selectionMode = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)
    private val pendingWrite = MutableStateFlow<TagWriteResult.NeedsPermission?>(null)
    private val abRepeat = MutableStateFlow(AbRepeatState())
    private val settingsState = MutableStateFlow(CadenceSettings())

    val uiState: StateFlow<LibraryUiState> = combine(
        combine(container.library.tracks, container.library.scanning, container.library.favorites) { t, s, f -> Triple(t, s, f) },
        combine(container.queues.queues, container.queues.active, container.playback.state) { q, a, n -> Triple(q, a, n) },
        combine(searchQuery, lyrics, lyricsOffset) { q, l, o -> Triple(q, l, o) },
        combine(selectedIds, selectionMode, message) { s, m, msg -> Triple(s, m, msg) },
        combine(settingsState, pendingWrite, abRepeat) { set, pending, ab -> Triple(set, pending, ab) },
    ) { library, playback, search, selection, extra ->
        val query = search.first
        LibraryUiState(
            tracks = library.first,
            scanning = library.second,
            favorites = library.third,
            queues = playback.first,
            activeQueue = playback.second,
            nowPlaying = playback.third,
            settings = extra.first,
            searchQuery = query,
            searchResults = if (query.isBlank()) SearchResults() else container.library.search(query),
            lyrics = search.second,
            lyricsOffsetMs = search.third,
            selectedIds = selection.first,
            selectionMode = selection.second,
            message = selection.third,
            pendingWrite = extra.second,
            abRepeat = extra.third,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    init {
        container.playback.connect()
        viewModelScope.launch { container.prefs.settings.collect { settingsState.value = it } }
        viewModelScope.launch {
            while (isActive) {
                container.playback.refreshPosition()
                val now = container.playback.state.value
                WidgetState.title = now.title.ifBlank { "Cadence" }
                WidgetState.artist = now.artist.ifBlank { "Nothing playing" }
                WidgetState.playing = now.isPlaying
                delay(400)
            }
        }
        viewModelScope.launch {
            container.playback.state.collect { now ->
                val id = now.trackId ?: return@collect
                val track = container.library.track(id) ?: return@collect
                lyrics.value = container.lyrics.load(track)
            }
        }
    }

    fun onPermissionGranted() {
        viewModelScope.launch {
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

    fun playPause() = container.playback.playPause()
    fun next() = container.playback.next()
    fun previous() = container.playback.previous()
    fun seekTo(position: Long) = container.playback.seekTo(position)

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
    fun albums() = LibraryOrganizer.albums(container.library.tracks.value)
    fun artists() = LibraryOrganizer.artists(container.library.tracks.value)
    fun albumArtists() = LibraryOrganizer.albumArtists(container.library.tracks.value)
    fun genres() = LibraryOrganizer.genres(container.library.tracks.value)
    fun folders() = LibraryOrganizer.folders(container.library.tracks.value)
    fun folderTree() = LibraryOrganizer.folderTree(container.library.tracks.value)
    fun playlists() = container.library.playlists.value
    fun tracksInFolder(path: String) = container.library.tracks.value.filter { it.folderPath == path || it.folderPath.startsWith("$path/") }
    fun tracksInAlbum(albumId: Long) = container.library.tracks.value.filter { it.albumId == albumId }.sortedBy { it.trackNumber }
    fun tracksByArtist(name: String) = container.library.tracks.value.filter { it.artist == name }
    fun tracksByAlbumArtist(name: String) = container.library.tracks.value.filter { it.albumArtist.ifBlank { it.artist } == name }
    fun tracksByGenre(name: String) = container.library.tracks.value.filter { it.genre.ifBlank { "Unknown genre" } == name }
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
            val text = getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: return@launch
            val entries = M3uCodec.parse(text)
            val matched = M3uCodec.matchTracks(entries, container.library.tracks.value)
            val name = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Imported playlist"
            container.library.createPlaylist(name, matched.map { it.id })
            message.value = "Imported ${matched.size} tracks"
        }
    }

    fun exportM3u(uri: Uri, tracks: List<Track>) {
        viewModelScope.launch {
            val content = M3uCodec.export(tracks)
            getApplication<Application>().contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }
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
        abRepeat.value = abRepeat.value.copy(pointAMs = container.playback.state.value.positionMs)
    }

    fun setAbB() {
        container.playback.send(PlaybackService.ACTION_AB_SET_B)
        abRepeat.value = abRepeat.value.copy(pointBMs = container.playback.state.value.positionMs)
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
