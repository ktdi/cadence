package app.cadence.player.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.player.domain.ArtistAlbumGrouping
import app.cadence.player.domain.ListSearch
import app.cadence.player.domain.QueryDebounce
import app.cadence.player.ui.LibraryUiState
import app.cadence.player.ui.MainViewModel
import app.cadence.player.ui.components.AlbumArt
import app.cadence.player.ui.components.formatDuration
import app.cadence.player.ui.icons.CadenceIcons
import app.cadence.player.ui.layout.LocalCadenceLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QueuesScreen(
    state: LibraryUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit,
) {
    var creating by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var renamingId by remember { mutableStateOf<Long?>(null) }
    val layout = LocalCadenceLayout.current
    var query by remember { mutableStateOf("") }
    var appliedQuery by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var searchAll by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    fun clearSearch() {
        query = ""
        appliedQuery = ""
        searchOpen = false
        searchAll = false
        viewModel.setSearch("")
        focusManager.clearFocus()
        keyboard?.hide()
    }
    LaunchedEffect(query, searchAll) {
        delay(QueryDebounce.DELAY_MS)
        appliedQuery = withContext(Dispatchers.Default) { ListSearch.normalize(query) }
        viewModel.setSearch(if (searchAll) query else "")
    }
    var visibleQueues by remember { mutableStateOf(state.queues) }
    var visibleTracks by remember { mutableStateOf(viewModel.tracksByIds(state.activeQueue?.trackIds.orEmpty())) }
    LaunchedEffect(state.queues, state.activeQueue, appliedQuery, searchAll) {
        if (searchAll) return@LaunchedEffect
        val filtered = withContext(Dispatchers.Default) {
            val queues = if (appliedQuery.isEmpty()) state.queues
            else state.queues.filter { ListSearch.matchesName(appliedQuery, it.name) }
            val tracks = viewModel.tracksByIds(state.activeQueue?.trackIds.orEmpty()).let { tracks ->
                if (appliedQuery.isEmpty()) tracks else tracks.filter { ListSearch.matchesSong(appliedQuery, it) }
            }
            queues to tracks
        }
        visibleQueues = filtered.first
        visibleTracks = filtered.second
    }
    BackHandler(onBack = {
        if (searchOpen || query.isNotBlank()) clearSearch() else onBack()
    })
    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = layout.topBarHeight.dp,
                title = { Text("Queues", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) } },
                actions = { IconButton(onClick = { creating = true }) { Icon(Icons.Rounded.Add, "New queue") } },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (searchAll && appliedQuery.isNotEmpty()) {
                    AllSearchResults(
                        results = state.everything,
                        state = state,
                        viewModel = viewModel,
                        onEditTags = {},
                        onOpenAlbum = { album -> viewModel.playTracks(viewModel.tracksInAlbum(album.albumId)) },
                        onOpenArtist = { artist ->
                            viewModel.playTracks(ArtistAlbumGrouping.playbackOrder(viewModel.tracksByArtist(artist.name)))
                        },
                        onOpenAlbumArtist = { artist ->
                            viewModel.playTracks(ArtistAlbumGrouping.playbackOrder(viewModel.tracksByAlbumArtist(artist.name)))
                        },
                        onOpenFolder = { folder -> viewModel.playTracks(viewModel.tracksInFolder(folder.path)) },
                        onOpenPlaylist = { playlist -> viewModel.playTracks(viewModel.tracksByIds(playlist.trackIds)) },
                        onOpenAudiobook = { book -> viewModel.playAudiobook(book, resume = true) },
                    )
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        if (appliedQuery.isNotEmpty() && visibleQueues.isEmpty() && visibleTracks.isEmpty()) {
                            item { Text("No matches in this list", modifier = Modifier.padding(layout.screenPadding.dp)) }
                        }
                        itemsIndexed(visibleQueues) { index, queue ->
                            val active = queue.id == state.activeQueue?.id
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.switchQueue(queue.id) }
                                    .padding(layout.screenPadding.dp),
                            ) {
                                Text(
                                    queue.name,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${queue.trackIds.size} tracks · ${if (queue.shuffleEnabled) "Shuffle" else "In order"} · ${queue.repeatMode.name.lowercase()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                                    TextButton(onClick = { renamingId = queue.id; name = queue.name }) { Text("Rename") }
                                    TextButton(onClick = { viewModel.duplicateQueue(queue.id) }) { Text("Duplicate") }
                                    TextButton(onClick = { viewModel.clearQueue(queue.id) }) { Text("Clear") }
                                    TextButton(onClick = { viewModel.deleteQueue(queue.id) }) { Text("Delete") }
                                    if (index > 0) TextButton(onClick = { viewModel.reorderQueues(index, index - 1) }) { Text("Up") }
                                }
                            }
                        }
                        item {
                            Text(
                                "Now in ${state.activeQueue?.name ?: "queue"}",
                                modifier = Modifier.padding(layout.screenPadding.dp),
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        itemsIndexed(visibleTracks) { index, track ->
                            Row(
                                Modifier.fillMaxWidth().clickable { viewModel.playTracks(visibleTracks, index) }.padding(horizontal = layout.listHorizontalPadding.dp, vertical = layout.listVerticalPadding.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(if (layout.isCompact) 8.dp else 12.dp),
                            ) {
                                AlbumArt(track, Modifier.size(layout.trackArtSize.dp), corner = layout.trackArtCorner.dp)
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        track.title,
                                        fontWeight = if (index == state.activeQueue?.currentIndex) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${track.artist} · ${formatDuration(track.durationMs)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                TextButton(onClick = { if (index > 0) viewModel.moveQueueTrack(index, index - 1) }) { Text("Up") }
                                TextButton(onClick = { viewModel.removeQueueTrack(index) }) { Text("Remove") }
                            }
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (searchOpen || query.isNotBlank()) {
                    QueueSearchField(
                        query = query,
                        onQueryChange = { query = it },
                        onClear = { clearSearch() },
                        placeholder = if (searchAll) "Search everything" else "Search in this list",
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(4.dp))
                    SearchScopeSwitch(searchAll = searchAll, onSearchAll = { searchAll = it })
                } else {
                    Box(
                        Modifier
                            .size(layout.searchIconSize.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .clickable {
                                searchAll = false
                                searchOpen = true
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = "Search",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(layout.floatingNavGlyphSize.dp),
                        )
                    }
                }
            }
        }
    }
    if (creating || renamingId != null) {
        AlertDialog(
            onDismissRequest = { creating = false; renamingId = null },
            title = { Text(if (creating) "New queue" else "Rename queue") },
            text = { OutlinedTextField(name, { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    if (creating) viewModel.createQueue(name.ifBlank { "Queue" })
                    renamingId?.let { viewModel.renameQueue(it, name) }
                    creating = false
                    renamingId = null
                    name = ""
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { creating = false; renamingId = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun QueueSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val layout = LocalCadenceLayout.current
    Row(
        modifier
            .fillMaxWidth()
            .height(layout.inListSearchHeight.dp)
            .padding(horizontal = 8.dp)
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f), RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Rounded.Search,
            contentDescription = null,
            modifier = Modifier.size(if (layout.isCompact) 16.dp else 18.dp),
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
        )
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            singleLine = true,
            textStyle = TextStyle(
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = if (layout.isCompact) 13.sp else 14.sp,
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {}),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            placeholder,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                            fontSize = if (layout.isCompact) 13.sp else 14.sp,
                            maxLines = 1,
                        )
                    }
                    inner()
                }
            },
        )
        IconButton(onClick = onClear, modifier = Modifier.size(layout.inListSearchHeight.dp)) {
            Icon(CadenceIcons.Close, contentDescription = "Close search")
        }
    }
}
