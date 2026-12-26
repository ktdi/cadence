package app.cadence.player.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.cadence.player.domain.FolderBrowseMode
import app.cadence.player.domain.FolderNode
import app.cadence.player.domain.SmartPlaylistKind
import app.cadence.player.domain.Track
import app.cadence.player.ui.LibraryUiState
import app.cadence.player.ui.MainViewModel
import app.cadence.player.ui.components.TrackRow

private val tabs = listOf("Songs", "Folders", "Albums", "Artists", "Album artists", "Genres", "Playlists")

@Composable
fun LibraryScreen(
    state: LibraryUiState,
    viewModel: MainViewModel,
    onEditTags: (List<Track>) -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    var detailTitle by remember { mutableStateOf<String?>(null) }
    var detailTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var folderPath by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize()) {
        if (detailTitle != null) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = { detailTitle = null }) { Text("Back") }
                Text(detailTitle.orEmpty(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(12.dp))
                TextButton(onClick = { viewModel.playTracks(detailTracks) }) { Text("Play") }
            }
            TrackList(detailTracks, state, viewModel, onEditTags)
            return
        }
        ScrollableTabRow(selectedTabIndex = tab, edgePadding = 12.dp) {
            tabs.forEachIndexed { index, title ->
                Tab(selected = tab == index, onClick = { tab = index }, text = { Text(title) })
            }
        }
        when (tab) {
            0 -> TrackList(state.tracks, state, viewModel, onEditTags)
            1 -> FolderPane(state, viewModel, folderPath, { folderPath = it }) { title, tracks ->
                detailTitle = title
                detailTracks = tracks
            }
            2 -> SimpleList(viewModel.albums().map { it.name to "${it.artist} · ${it.trackCount} tracks" }) { index ->
                val album = viewModel.albums()[index]
                detailTitle = album.name
                detailTracks = viewModel.tracksInAlbum(album.albumId)
            }
            3 -> SimpleList(viewModel.artists().map { it.name to "${it.trackCount} tracks" }) { index ->
                val artist = viewModel.artists()[index]
                detailTitle = artist.name
                detailTracks = viewModel.tracksByArtist(artist.name)
            }
            4 -> SimpleList(viewModel.albumArtists().map { it.name to "${it.trackCount} tracks" }) { index ->
                val artist = viewModel.albumArtists()[index]
                detailTitle = artist.name
                detailTracks = viewModel.tracksByAlbumArtist(artist.name)
            }
            5 -> SimpleList(viewModel.genres().map { it.name to "${it.trackCount} tracks" }) { index ->
                val genre = viewModel.genres()[index]
                detailTitle = genre.name
                detailTracks = viewModel.tracksByGenre(genre.name)
            }
            else -> PlaylistPane(state, viewModel) { title, tracks ->
                detailTitle = title
                detailTracks = tracks
            }
        }
    }
}

@Composable
private fun TrackList(
    tracks: List<Track>,
    state: LibraryUiState,
    viewModel: MainViewModel,
    onEditTags: (List<Track>) -> Unit,
) {
    LazyColumn(contentPadding = PaddingValues(bottom = 120.dp)) {
        itemsIndexed(tracks, key = { _, track -> track.id }) { index, track ->
            TrackRow(
                track = track,
                selected = track.id in state.selectedIds,
                selectionMode = state.selectionMode,
                favorite = track.id in state.favorites,
                queues = state.queues,
                onClick = {
                    if (state.selectionMode) viewModel.toggleSelected(track.id) else viewModel.playTracks(tracks, index)
                },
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

@Composable
private fun SimpleList(rows: List<Pair<String, String>>, onClick: (Int) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(bottom = 120.dp)) {
        itemsIndexed(rows) { index, row ->
            Column(Modifier.fillMaxWidth().clickable { onClick(index) }.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(row.first, fontWeight = FontWeight.Medium)
                Text(row.second, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
            }
        }
    }
}

@Composable
private fun FolderPane(
    state: LibraryUiState,
    viewModel: MainViewModel,
    path: String,
    onPath: (String) -> Unit,
    onOpenTracks: (String, List<Track>) -> Unit,
) {
    if (state.settings.folderBrowseMode == FolderBrowseMode.FLAT) {
        SimpleList(viewModel.folders().map { it.name to "${it.trackCount} tracks · ${it.path}" }) { index ->
            val folder = viewModel.folders()[index]
            onOpenTracks(folder.name, viewModel.tracksInFolder(folder.path).filter { it.folderPath == folder.path })
        }
        return
    }
    val tree = viewModel.folderTree()
    val node = findNode(tree, path) ?: tree
    Column {
        Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Music", modifier = Modifier.clickable { onPath("") }.padding(8.dp), color = MaterialTheme.colorScheme.primary)
            path.split('/').filter { it.isNotBlank() }.forEachIndexed { index, part ->
                val crumb = path.split('/').filter { it.isNotBlank() }.take(index + 1).joinToString("/")
                Text("/ $part", modifier = Modifier.clickable { onPath(crumb) }.padding(8.dp))
            }
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 120.dp)) {
            items(node.children, key = { it.path }) { child ->
                Column(Modifier.fillMaxWidth().clickable { onPath(child.path) }.padding(16.dp)) {
                    Text(child.name, fontWeight = FontWeight.Medium)
                    Text("${child.trackCount} tracks", style = MaterialTheme.typography.bodySmall)
                }
            }
            val here = viewModel.tracksInFolder(path).filter { path.isBlank() || it.folderPath == path || it.folderPath.endsWith("/$path") || it.folderPath == path }
            val direct = if (path.isBlank()) emptyList() else viewModel.tracksInFolder(path).filter { it.folderPath == path || it.folderPath.endsWith(path) }
            items(if (path.isBlank()) emptyList() else direct, key = { it.id }) { track ->
                Text(track.title, modifier = Modifier.fillMaxWidth().clickable { onOpenTracks(node.name, direct) }.padding(horizontal = 16.dp, vertical = 10.dp))
            }
        }
    }
}

private fun findNode(node: FolderNode, path: String): FolderNode? {
    if (path.isBlank() || node.path == path) return node
    node.children.forEach { child ->
        findNode(child, path)?.let { return it }
    }
    return null
}

@Composable
private fun PlaylistPane(
    state: LibraryUiState,
    viewModel: MainViewModel,
    onOpen: (String, List<Track>) -> Unit,
) {
    LazyColumn(contentPadding = PaddingValues(bottom = 120.dp)) {
        item { Text("Smart playlists", modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium) }
        items(SmartPlaylistKind.entries) { kind ->
            val label = kind.name.lowercase().replace('_', ' ').replaceFirstChar { it.titlecase() }
            Text(label, modifier = Modifier.fillMaxWidth().clickable { onOpen(label, viewModel.smart(kind)) }.padding(horizontal = 16.dp, vertical = 12.dp))
        }
        item { Text("Your playlists", modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium) }
        items(viewModel.playlists(), key = { it.id }) { playlist ->
            Row(Modifier.fillMaxWidth().clickable { onOpen(playlist.name, viewModel.tracksByIds(playlist.trackIds)) }.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(playlist.name, fontWeight = FontWeight.Medium)
                    Text("${playlist.trackIds.size} tracks", style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = { viewModel.deletePlaylist(playlist.id) }) { Text("Delete") }
            }
        }
        item {
            TextButton(onClick = { viewModel.createPlaylist("New playlist", emptyList()) }, modifier = Modifier.padding(16.dp)) {
                Text("Create empty playlist")
            }
        }
    }
}
