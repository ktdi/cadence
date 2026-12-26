package app.cadence.player.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cadence.player.domain.AlbumGroup
import app.cadence.player.domain.ArtistGroup
import app.cadence.player.domain.FolderBrowseMode
import app.cadence.player.domain.FolderNode
import app.cadence.player.domain.GenreGroup
import app.cadence.player.domain.LibraryTab
import app.cadence.player.domain.SmartPlaylistKind
import app.cadence.player.domain.Track
import app.cadence.player.ui.LibraryUiState
import app.cadence.player.ui.MainViewModel
import app.cadence.player.ui.components.AlbumArt
import app.cadence.player.ui.components.TrackRow
import app.cadence.player.ui.layout.LocalCadenceLayout

@Composable
fun LibraryScreen(
    state: LibraryUiState,
    viewModel: MainViewModel,
    onEditTags: (List<Track>) -> Unit,
) {
    val layout = LocalCadenceLayout.current
    val visibleTabs = state.settings.libraryTabs.visibleTabs()
    val selectedTab = state.settings.libraryTabs.resolveActive(state.selectedLibraryTab)
    val selectedIndex = visibleTabs.indexOf(selectedTab).coerceAtLeast(0)
    var detailTitle by remember { mutableStateOf<String?>(null) }
    var detailTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var folderPath by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize()) {
        if (detailTitle != null) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = { detailTitle = null }) { Text("Back") }
                Text(
                    detailTitle.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 12.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                TextButton(onClick = { viewModel.playTracks(detailTracks) }) { Text("Play") }
            }
            TrackList(detailTracks, state, viewModel, onEditTags)
            return
        }
        ScrollableTabRow(
            selectedTabIndex = selectedIndex,
            edgePadding = layout.tabEdgePadding.dp,
            modifier = Modifier.height(layout.libraryTabRowHeight.dp),
        ) {
            visibleTabs.forEach { libraryTab ->
                Tab(
                    selected = selectedTab == libraryTab,
                    onClick = { viewModel.selectLibraryTab(libraryTab) },
                    modifier = Modifier.height(layout.libraryTabRowHeight.dp),
                    text = {
                        Text(
                            libraryTab.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = if (layout.isCompact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                        )
                    },
                )
            }
        }
        when (selectedTab) {
            LibraryTab.SONGS -> TrackList(state.tracks, state, viewModel, onEditTags)
            LibraryTab.FOLDERS -> FolderPane(state, viewModel, folderPath, { folderPath = it }) { title, tracks ->
                detailTitle = title
                detailTracks = tracks
            }
            LibraryTab.ALBUMS -> AlbumGrid(state.albums) { album ->
                detailTitle = album.name
                detailTracks = viewModel.tracksInAlbum(album.albumId)
            }
            LibraryTab.ARTISTS -> ArtistGrid(state.artists) { artist ->
                detailTitle = artist.name
                detailTracks = viewModel.tracksByArtist(artist.name)
            }
            LibraryTab.ALBUM_ARTISTS -> ArtistGrid(state.albumArtists) { artist ->
                detailTitle = artist.name
                detailTracks = viewModel.tracksByAlbumArtist(artist.name)
            }
            LibraryTab.GENRES -> GenreGrid(state.genres) { genre ->
                detailTitle = genre.name
                detailTracks = viewModel.tracksByGenre(genre.name)
            }
            LibraryTab.PLAYLISTS -> PlaylistPane(state, viewModel) { title, tracks ->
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
        itemsIndexed(tracks, key = { _, track -> track.id }, contentType = { _, _ -> "track" }) { index, track ->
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
private fun AlbumGrid(albums: List<AlbumGroup>, onClick: (AlbumGroup) -> Unit) {
    val layout = LocalCadenceLayout.current
    LazyVerticalGrid(
        columns = GridCells.Fixed(layout.albumGridColumns),
        contentPadding = PaddingValues(
            start = layout.listHorizontalPadding.dp,
            end = layout.listHorizontalPadding.dp,
            top = 8.dp,
            bottom = 120.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(if (layout.isCompact) 8.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(if (layout.isCompact) 8.dp else 12.dp),
    ) {
        items(albums, key = { it.albumId }, contentType = { "album" }) { album ->
            Column(Modifier.fillMaxWidth().clickable { onClick(album) }) {
                AlbumArt(
                    albumId = album.albumId,
                    contentDescription = album.name,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    corner = layout.trackArtCorner.dp,
                    sizeHint = 160.dp,
                )
                Text(
                    album.name,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "${album.artist} · ${album.trackCount} tracks",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ArtistGrid(artists: List<ArtistGroup>, onClick: (ArtistGroup) -> Unit) {
    val layout = LocalCadenceLayout.current
    LazyVerticalGrid(
        columns = GridCells.Fixed(layout.artistGridColumns),
        contentPadding = PaddingValues(
            start = layout.listHorizontalPadding.dp,
            end = layout.listHorizontalPadding.dp,
            top = 8.dp,
            bottom = 120.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(artists, key = { _, artist -> artist.name }, contentType = { _, _ -> "artist" }) { _, artist ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable { onClick(artist) }
                    .padding(vertical = layout.listVerticalPadding.dp),
            ) {
                Text(artist.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${artist.trackCount} tracks",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun GenreGrid(genres: List<GenreGroup>, onClick: (GenreGroup) -> Unit) {
    val layout = LocalCadenceLayout.current
    LazyVerticalGrid(
        columns = GridCells.Fixed(layout.artistGridColumns),
        contentPadding = PaddingValues(
            start = layout.listHorizontalPadding.dp,
            end = layout.listHorizontalPadding.dp,
            top = 8.dp,
            bottom = 120.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(genres, key = { _, genre -> genre.name }, contentType = { _, _ -> "genre" }) { _, genre ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable { onClick(genre) }
                    .padding(vertical = layout.listVerticalPadding.dp),
            ) {
                Text(genre.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${genre.trackCount} tracks",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SimpleList(rows: List<Pair<String, String>>, onClick: (Int) -> Unit) {
    val layout = LocalCadenceLayout.current
    LazyColumn(contentPadding = PaddingValues(bottom = 120.dp)) {
        itemsIndexed(rows) { index, row ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable { onClick(index) }
                    .padding(horizontal = layout.listHorizontalPadding.dp, vertical = layout.listVerticalPadding.dp + 4.dp),
            ) {
                Text(row.first, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    row.second,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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
    val layout = LocalCadenceLayout.current
    if (state.settings.folderBrowseMode == FolderBrowseMode.FLAT) {
        SimpleList(state.folders.map { it.name to "${it.trackCount} tracks · ${it.path}" }) { index ->
            val folder = state.folders[index]
            onOpenTracks(folder.name, viewModel.tracksInFolder(folder.path).filter { it.folderPath == folder.path })
        }
        return
    }
    val tree = state.folderTree
    val node = findNode(tree, path) ?: tree
    Column {
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = layout.listHorizontalPadding.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("Music", modifier = Modifier.clickable { onPath("") }.padding(8.dp), color = MaterialTheme.colorScheme.primary)
            path.split('/').filter { it.isNotBlank() }.forEachIndexed { index, part ->
                val crumb = path.split('/').filter { it.isNotBlank() }.take(index + 1).joinToString("/")
                Text("/ $part", modifier = Modifier.clickable { onPath(crumb) }.padding(8.dp), maxLines = 1)
            }
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 120.dp)) {
            items(node.children, key = { it.path }) { child ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onPath(child.path) }
                        .padding(horizontal = layout.listHorizontalPadding.dp, vertical = layout.listVerticalPadding.dp + 6.dp),
                ) {
                    Text(child.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${child.trackCount} tracks", style = MaterialTheme.typography.bodySmall)
                }
            }
            val direct = if (path.isBlank()) emptyList() else viewModel.tracksInFolder(path).filter { it.folderPath == path || it.folderPath.endsWith(path) }
            items(if (path.isBlank()) emptyList() else direct, key = { it.id }) { track ->
                Text(
                    track.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenTracks(node.name, direct) }
                        .padding(horizontal = layout.listHorizontalPadding.dp, vertical = 10.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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
    val layout = LocalCadenceLayout.current
    LazyColumn(contentPadding = PaddingValues(bottom = 120.dp)) {
        item {
            Text(
                "Smart playlists",
                modifier = Modifier.padding(layout.screenPadding.dp),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        items(SmartPlaylistKind.entries) { kind ->
            val label = kind.name.lowercase().replace('_', ' ').replaceFirstChar { it.titlecase() }
            Text(
                label,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpen(label, viewModel.smart(kind)) }
                    .padding(horizontal = layout.listHorizontalPadding.dp, vertical = layout.listVerticalPadding.dp + 4.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        item {
            Text(
                "Your playlists",
                modifier = Modifier.padding(layout.screenPadding.dp),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        items(state.playlists, key = { it.id }) { playlist ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onOpen(playlist.name, viewModel.tracksByIds(playlist.trackIds)) }
                    .padding(horizontal = layout.listHorizontalPadding.dp, vertical = layout.listVerticalPadding.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(playlist.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${playlist.trackIds.size} tracks", style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = { viewModel.deletePlaylist(playlist.id) }) { Text("Delete") }
            }
        }
        item {
            TextButton(
                onClick = { viewModel.createPlaylist("New playlist", emptyList()) },
                modifier = Modifier.padding(layout.screenPadding.dp),
            ) {
                Text("Create empty playlist")
            }
        }
    }
}
