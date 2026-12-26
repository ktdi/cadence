package app.cadence.player.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cadence.player.domain.Track
import app.cadence.player.ui.components.AlbumArt
import app.cadence.player.ui.components.TrackRow
import app.cadence.player.ui.screens.EqualizerScreen
import app.cadence.player.ui.screens.LibraryScreen
import app.cadence.player.ui.screens.LyricsScreen
import app.cadence.player.ui.screens.NowPlayingScreen
import app.cadence.player.ui.screens.QueuesScreen
import app.cadence.player.ui.screens.SettingsScreen
import app.cadence.player.ui.screens.TagEditorScreen

private enum class Overlay { NONE, NOW_PLAYING, LYRICS, QUEUES, EQ, TAGS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CadenceRoot(
    state: LibraryUiState,
    viewModel: MainViewModel,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    var overlay by remember { mutableStateOf(Overlay.NONE) }
    var tagTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    val snackbar = remember { SnackbarHostState() }
    val exportM3u = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/x-mpegurl")) { uri ->
        uri?.let { viewModel.exportM3u(it, viewModel.tracksByIds(state.activeQueue?.trackIds.orEmpty())) }
    }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                TopAppBar(
                    title = { Text("Cadence") },
                    actions = {
                        if (state.selectionMode) {
                            TextButton(onClick = { viewModel.playNext(viewModel.selectedTracks()) }) { Text("Next") }
                            TextButton(onClick = { viewModel.addToQueue(viewModel.selectedTracks()) }) { Text("Queue") }
                            TextButton(onClick = {
                                tagTracks = viewModel.selectedTracks()
                                overlay = Overlay.TAGS
                            }) { Text("Tags") }
                            TextButton(onClick = viewModel::clearSelection) { Text("Done") }
                        } else {
                            TextButton(onClick = { exportM3u.launch("cadence-queue.m3u8") }) { Text("Export") }
                        }
                    },
                )
            },
            bottomBar = {
                Column {
                    if (state.nowPlaying.hasMedia) {
                        MiniPlayer(state, viewModel, onExpand = { overlay = Overlay.NOW_PLAYING })
                    }
                    NavigationBar {
                        NavigationBarItem(tab == 0, { tab = 0 }, { Icon(Icons.Rounded.LibraryMusic, null) }, label = { Text("Library") })
                        NavigationBarItem(tab == 1, { tab = 1 }, { Icon(Icons.Rounded.Search, null) }, label = { Text("Search") })
                        NavigationBarItem(tab == 2, { tab = 2; overlay = Overlay.QUEUES }, { Icon(Icons.Rounded.QueueMusic, null) }, label = { Text("Queues") })
                        NavigationBarItem(tab == 3, { tab = 3 }, { Icon(Icons.Rounded.Settings, null) }, label = { Text("Settings") })
                    }
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                if (!hasPermission) {
                    Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Cadence needs access to the music on this device. Everything stays offline.")
                        Button(onClick = onRequestPermission, modifier = Modifier.padding(top = 16.dp)) { Text("Grant access") }
                    }
                } else {
                    when (tab) {
                        0 -> LibraryScreen(state, viewModel) { tracks ->
                            tagTracks = tracks
                            overlay = Overlay.TAGS
                        }
                        1 -> SearchPane(state, viewModel) { tracks ->
                            tagTracks = tracks
                            overlay = Overlay.TAGS
                        }
                        3 -> SettingsScreen(state, viewModel)
                        else -> LibraryScreen(state, viewModel) { tracks ->
                            tagTracks = tracks
                            overlay = Overlay.TAGS
                        }
                    }
                }
            }
        }

        AnimatedVisibility(overlay == Overlay.NOW_PLAYING, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
            NowPlayingScreen(
                state = state,
                track = viewModel.currentTrack(),
                viewModel = viewModel,
                onClose = { overlay = Overlay.NONE },
                onOpenLyrics = { overlay = Overlay.LYRICS },
                onOpenQueue = { overlay = Overlay.QUEUES },
                onOpenEq = { overlay = Overlay.EQ },
                onOpenTags = {
                    viewModel.currentTrack()?.let {
                        tagTracks = listOf(it)
                        overlay = Overlay.TAGS
                    }
                },
            )
        }
        if (overlay == Overlay.LYRICS) LyricsScreen(state, viewModel) { overlay = Overlay.NOW_PLAYING }
        if (overlay == Overlay.QUEUES) QueuesScreen(state, viewModel) { overlay = Overlay.NONE; tab = 0 }
        if (overlay == Overlay.EQ) EqualizerScreen(state, viewModel) { overlay = Overlay.NOW_PLAYING }
        if (overlay == Overlay.TAGS) TagEditorScreen(tagTracks, viewModel) { overlay = Overlay.NONE }
    }
}

@Composable
private fun MiniPlayer(state: LibraryUiState, viewModel: MainViewModel, onExpand: () -> Unit) {
    var dx by remember { mutableFloatStateOf(0f) }
    var dy by remember { mutableFloatStateOf(0f) }
    Surface(tonalElevation = 6.dp, shadowElevation = 8.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (dx > 80) viewModel.previous()
                            if (dx < -80) viewModel.next()
                            dx = 0f
                        },
                        onHorizontalDrag = { _, amount -> dx += amount },
                    )
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (dy < -60) onExpand()
                            dy = 0f
                        },
                        onVerticalDrag = { _, amount -> dy += amount },
                    )
                }
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AlbumArt(viewModel.currentTrack(), Modifier.size(48.dp), corner = 12.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f).padding(end = 8.dp).clickable(onClick = onExpand)) {
                Text(state.nowPlaying.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                Text(state.nowPlaying.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = viewModel::playPause) {
                Icon(if (state.nowPlaying.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play")
            }
            IconButton(onClick = viewModel::next) { Icon(Icons.Rounded.SkipNext, "Next") }
            TextButton(onClick = onExpand) { Text("Open") }
        }
    }
}

@Composable
private fun SearchPane(
    state: LibraryUiState,
    viewModel: MainViewModel,
    onEditTags: (List<Track>) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = viewModel::setSearch,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            label = { Text("Search songs, albums, artists, folders, genres") },
            singleLine = true,
        )
        val songs = state.searchResults.songs
        androidx.compose.foundation.lazy.LazyColumn {
            items(songs.size) { index ->
                val track = songs[index]
                TrackRow(
                    track = track,
                    selected = track.id in state.selectedIds,
                    selectionMode = state.selectionMode,
                    favorite = track.id in state.favorites,
                    queues = state.queues,
                    onClick = { viewModel.playTracks(songs, index) },
                    onLongClick = { viewModel.enterSelection(track.id) },
                    onPlayNext = { viewModel.playNext(listOf(track)) },
                    onAddToQueue = { viewModel.addToQueue(listOf(track)) },
                    onSendToQueue = { viewModel.sendToQueue(it, listOf(track)) },
                    onFavorite = { viewModel.toggleFavorite(track.id) },
                    onEditTags = { onEditTags(listOf(track)) },
                )
            }
        }
    }
}
