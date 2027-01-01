package app.cadence.player.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.player.domain.AlbumGroup
import app.cadence.player.domain.ArtistAlbumGrouping
import app.cadence.player.domain.ArtistGroup
import app.cadence.player.domain.ArtistIndex
import app.cadence.player.domain.FolderBrowseMode
import app.cadence.player.domain.FolderIndex
import app.cadence.player.domain.FolderNode
import app.cadence.player.domain.FolderPaths
import app.cadence.player.domain.GenreGroup
import app.cadence.player.domain.LibraryBrowseLayout
import app.cadence.player.domain.ListSearch
import app.cadence.player.domain.LibraryTab
import app.cadence.player.domain.StorageLabels
import app.cadence.player.domain.SmartPlaylistKind
import app.cadence.player.domain.QueueSnapshot
import app.cadence.player.domain.Track
import app.cadence.player.ui.LibraryUiState
import app.cadence.player.ui.MainViewModel
import app.cadence.player.domain.AudiobookCatalog
import app.cadence.player.ui.components.AlbumArt
import app.cadence.player.ui.components.formatDuration
import app.cadence.player.ui.components.TrackRow
import app.cadence.player.ui.icons.CadenceIcons
import app.cadence.player.ui.layout.LocalBottomChrome
import app.cadence.player.ui.layout.LocalCadenceLayout
import app.cadence.player.ui.layout.listBottomClearance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun LibraryScreen(
    state: LibraryUiState,
    viewModel: MainViewModel,
    onExportQueue: () -> Unit = {},
    showFolderFilters: Boolean = false,
    onShowFolderFilters: (Boolean) -> Unit = {},
    playerBar: (@Composable () -> Unit)? = null,
    onSearchImeVisible: (Boolean) -> Unit = {},
    onOpenAudiobookSettings: () -> Unit = {},
    onEditTags: (List<Track>) -> Unit,
) {
    val layout = LocalCadenceLayout.current
    val selectedTab = state.settings.libraryTabs.resolveActive(state.selectedLibraryTab)
    var detailTitle by rememberSaveable { mutableStateOf<String?>(null) }
    var detailTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var detailQueueId by rememberSaveable { mutableStateOf<Long?>(null) }
    var detailAudiobook by remember { mutableStateOf<app.cadence.player.domain.Audiobook?>(null) }
    var detailFromFolder by rememberSaveable { mutableStateOf(false) }
    var detailGroupedByAlbum by rememberSaveable { mutableStateOf(false) }
    var detailFromAlbumArtist by rememberSaveable { mutableStateOf(false) }
    var expandedAlbums by rememberSaveable { mutableStateOf(listOf<String>()) }
    var folderPath by remember { mutableStateOf("") }
    var listQuery by remember { mutableStateOf("") }
    var appliedQuery by remember { mutableStateOf("") }
    var searchExpanded by remember { mutableStateOf(false) }
    var everythingExpanded by rememberSaveable { mutableStateOf(true) }
    var seeAllGroup by rememberSaveable { mutableStateOf<String?>(null) }
    var searchFocused by remember { mutableStateOf(false) }
    val searchFocus = remember { FocusRequester() }
    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val imeBottom = with(density) { imeBottomPx.toDp() }
    val searchImeVisible = detailTitle == null &&
        !showFolderFilters &&
        (searchExpanded || listQuery.isNotBlank()) &&
        searchFocused &&
        imeBottomPx > 0
    val imeVisibleCallback = rememberUpdatedState(onSearchImeVisible)
    LaunchedEffect(searchImeVisible) {
        imeVisibleCallback.value(searchImeVisible)
    }
    DisposableEffect(Unit) {
        onDispose { imeVisibleCallback.value(false) }
    }
    val treeMode = state.settings.folderBrowseMode == FolderBrowseMode.TREE
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    fun hideKeyboard() {
        focusManager.clearFocus()
        keyboard?.hide()
    }
    fun clearListQuery() {
        listQuery = ""
        appliedQuery = ""
        searchExpanded = false
        viewModel.setSearch("")
        hideKeyboard()
    }
    LaunchedEffect(selectedTab) {
        listQuery = ""
        appliedQuery = ""
        searchExpanded = false
        viewModel.setSearch("")
        hideKeyboard()
    }
    LaunchedEffect(searchExpanded) {
        if (searchExpanded) {
            searchFocus.requestFocus()
            keyboard?.show()
        }
    }
    LaunchedEffect(listQuery) {
        delay(app.cadence.player.domain.QueryDebounce.DELAY_MS)
        appliedQuery = withContext(Dispatchers.Default) { ListSearch.normalize(listQuery) }
        viewModel.setSearch(listQuery)
    }
    val hideKeyboardOnScroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y != 0f) hideKeyboard()
                return Offset.Zero
            }
        }
    }
    BackHandler(
        enabled = showFolderFilters ||
            detailTitle != null ||
            seeAllGroup != null ||
            searchExpanded ||
            listQuery.isNotBlank() ||
            (selectedTab == LibraryTab.FOLDERS && treeMode && folderPath.isNotBlank()),
    ) {
        when {
            showFolderFilters -> onShowFolderFilters(false)
            detailTitle != null -> {
                detailTitle = null
                detailQueueId = null
                detailAudiobook = null
                detailGroupedByAlbum = false
                detailFromAlbumArtist = false
                expandedAlbums = emptyList()
            }
            seeAllGroup != null -> seeAllGroup = null
            searchExpanded || listQuery.isNotBlank() -> clearListQuery()
            else -> folderPath = StorageLabels.browseParent(folderPath)
        }
    }

    val songKeys by produceState(emptyList<Pair<Track, String>>(), state.musicTracks) {
        value = withContext(Dispatchers.Default) {
            state.musicTracks.map { it to ListSearch.songKey(it) }
        }
    }
    val albumKeys by produceState(emptyMap<Long, String>(), state.albums) {
        value = withContext(Dispatchers.Default) {
            state.albums.associate { it.albumId to ListSearch.nameKey(it.name) }
        }
    }
    val artistKeys by produceState(emptyMap<String, String>(), state.artists) {
        value = withContext(Dispatchers.Default) {
            state.artists.associate { it.name to ListSearch.nameKey(it.name) }
        }
    }
    val albumArtistKeys by produceState(emptyMap<String, String>(), state.albumArtists) {
        value = withContext(Dispatchers.Default) {
            state.albumArtists.associate { it.name to ListSearch.nameKey(it.name) }
        }
    }
    val genreKeys by produceState(emptyMap<String, String>(), state.genres) {
        value = withContext(Dispatchers.Default) {
            state.genres.associate { it.name to ListSearch.nameKey(it.name) }
        }
    }
    var visibleTracks by remember { mutableStateOf(state.musicTracks) }
    var visibleAlbums by remember { mutableStateOf(state.albums) }
    var visibleArtists by remember { mutableStateOf(state.artists) }
    var visibleAlbumArtists by remember { mutableStateOf(state.albumArtists) }
    var visibleGenres by remember { mutableStateOf(state.genres) }
    LaunchedEffect(state.musicTracks, songKeys, appliedQuery) {
        visibleTracks = withContext(Dispatchers.Default) {
            if (appliedQuery.isEmpty()) state.musicTracks
            else if (songKeys.isEmpty()) state.musicTracks
            else songKeys.filter { ListSearch.matchesNormalized(appliedQuery, it.second) }.map { it.first }
        }
    }
    LaunchedEffect(state.albums, albumKeys, appliedQuery) {
        visibleAlbums = withContext(Dispatchers.Default) {
            if (appliedQuery.isEmpty()) state.albums
            else state.albums.filter { ListSearch.matchesNormalized(appliedQuery, albumKeys[it.albumId] ?: ListSearch.nameKey(it.name)) }
        }
    }
    LaunchedEffect(state.artists, artistKeys, appliedQuery) {
        visibleArtists = withContext(Dispatchers.Default) {
            if (appliedQuery.isEmpty()) state.artists
            else state.artists.filter { ListSearch.matchesNormalized(appliedQuery, artistKeys[it.name] ?: ListSearch.nameKey(it.name)) }
        }
    }
    LaunchedEffect(state.albumArtists, albumArtistKeys, appliedQuery) {
        visibleAlbumArtists = withContext(Dispatchers.Default) {
            if (appliedQuery.isEmpty()) state.albumArtists
            else state.albumArtists.filter {
                ListSearch.matchesNormalized(appliedQuery, albumArtistKeys[it.name] ?: ListSearch.nameKey(it.name))
            }
        }
    }
    LaunchedEffect(state.genres, genreKeys, appliedQuery) {
        visibleGenres = withContext(Dispatchers.Default) {
            if (appliedQuery.isEmpty()) state.genres
            else state.genres.filter { ListSearch.matchesNormalized(appliedQuery, genreKeys[it.name] ?: ListSearch.nameKey(it.name)) }
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (showFolderFilters) {
            val extra = if (playerBar != null) layout.miniPlayerBarHeight.dp else 0.dp
            CompositionLocalProvider(LocalBottomChrome provides LocalBottomChrome.current + extra) {
                Box(Modifier.fillMaxSize()) {
                    FolderFilterScreen(state, viewModel) { onShowFolderFilters(false) }
                    if (playerBar != null) {
                        Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(start = 8.dp, end = 8.dp, bottom = LocalBottomChrome.current - extra),
                        ) { playerBar() }
                    }
                }
            }
            return
        }
        if (detailTitle != null) {
            val extra = if (playerBar != null) layout.miniPlayerBarHeight.dp else 0.dp
            CompositionLocalProvider(LocalBottomChrome provides LocalBottomChrome.current + extra) {
            Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
            FolderPlaybackBar(
                title = detailTitle.orEmpty(),
                tracks = detailTracks,
                showBack = true,
                onBack = {
                    detailTitle = null
                    detailQueueId = null
                    detailAudiobook = null
                    detailGroupedByAlbum = false
                    detailFromAlbumArtist = false
                    expandedAlbums = emptyList()
                },
                onPlay = {
                    val book = detailAudiobook
                    val queueId = detailQueueId
                    when {
                        book != null -> viewModel.playAudiobook(book, resume = true)
                        queueId != null -> viewModel.playExistingQueue(queueId)
                        else -> viewModel.playTracks(detailTracks)
                    }
                },
                onShuffle = {
                    val book = detailAudiobook
                    val queueId = detailQueueId
                    when {
                        book != null -> viewModel.playAudiobook(book, resume = false)
                        queueId != null -> viewModel.playExistingQueue(queueId, shuffle = true)
                        else -> viewModel.shuffleTracks(detailTracks)
                    }
                },
                playLabel = if (detailAudiobook != null) "Resume" else "Play",
                shuffleLabel = if (detailAudiobook != null) "Play" else "Shuffle",
            )
            if (detailTracks.isEmpty()) {
                EmptyLibraryMessage("No songs in this folder")
            } else if (detailGroupedByAlbum) {
                val artistTracks = remember(detailTitle, detailFromAlbumArtist, state.tracks) {
                    val name = detailTitle.orEmpty()
                    val raw = if (detailFromAlbumArtist) viewModel.tracksByAlbumArtist(name) else viewModel.tracksByArtist(name)
                    ArtistAlbumGrouping.playbackOrder(raw)
                }
                ArtistAlbumDetail(
                    tracks = artistTracks.ifEmpty { detailTracks },
                    state = state,
                    viewModel = viewModel,
                    expandedAlbums = expandedAlbums,
                    onExpandedAlbums = { expandedAlbums = it },
                    onEditTags = onEditTags,
                )
            } else {
                TrackList(
                    detailTracks,
                    state,
                    viewModel,
                    onEditTags,
                    queueId = detailQueueId,
                    audiobook = detailAudiobook,
                    folderAudiobooks = detailFromFolder,
                )
            }
            }
            if (playerBar != null) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 8.dp, bottom = LocalBottomChrome.current - extra),
                ) { playerBar() }
            }
            }
            }
            return
        }
        if (seeAllGroup != null) {
            SeeAllResults(
                group = seeAllGroup.orEmpty(),
                results = state.everything,
                state = state,
                viewModel = viewModel,
                onBack = { seeAllGroup = null },
                onEditTags = onEditTags,
                onOpenAlbum = { album ->
                    seeAllGroup = null
                    detailTitle = album.name
                    detailTracks = viewModel.tracksInAlbum(album.albumId)
                },
                onOpenArtist = { artist ->
                    seeAllGroup = null
                    detailTitle = artist.name
                    detailTracks = ArtistAlbumGrouping.playbackOrder(viewModel.tracksByArtist(artist.name))
                    detailGroupedByAlbum = true
                },
                onOpenAlbumArtist = { artist ->
                    seeAllGroup = null
                    detailTitle = artist.name
                    detailTracks = ArtistAlbumGrouping.playbackOrder(viewModel.tracksByAlbumArtist(artist.name))
                    detailGroupedByAlbum = true
                    detailFromAlbumArtist = true
                },
                onOpenFolder = { folder ->
                    seeAllGroup = null
                    folderPath = folder.path
                },
                onOpenPlaylist = { playlist ->
                    seeAllGroup = null
                    detailTitle = playlist.name
                    detailTracks = viewModel.tracksByIds(playlist.trackIds)
                },
                onOpenAudiobook = { book ->
                    seeAllGroup = null
                    detailTitle = book.title
                    detailTracks = book.chapters
                    detailAudiobook = book
                },
            )
            return
        }
        val chrome = LocalBottomChrome.current
        val searchOpen = searchExpanded || listQuery.isNotBlank()
        val line = layout.controlLineHeight(
            hasPlayer = playerBar != null,
            hasSearch = true,
            searchExpanded = searchOpen,
        ).dp
        val fieldBottom = if (searchOpen) maxOf(imeBottom, chrome) else chrome
        CompositionLocalProvider(
            LocalBottomChrome provides fieldBottom + line,
        ) {
        Box(Modifier.fillMaxSize().nestedScroll(hideKeyboardOnScroll)) {
            Column(Modifier.fillMaxSize()) {
            if (appliedQuery.isNotEmpty()) {
                EverythingSection(
                    results = state.everything,
                    expanded = everythingExpanded,
                    onToggle = { everythingExpanded = !everythingExpanded },
                    onSeeAll = { seeAllGroup = it },
                    onSong = { track -> viewModel.playTracks(listOf(track)) },
                    onAlbum = { album ->
                        detailTitle = album.name
                        detailTracks = viewModel.tracksInAlbum(album.albumId)
                    },
                    onArtist = { artist ->
                        detailTitle = artist.name
                        detailTracks = ArtistAlbumGrouping.playbackOrder(viewModel.tracksByArtist(artist.name))
                        detailGroupedByAlbum = true
                    },
                    onAlbumArtist = { artist ->
                        detailTitle = artist.name
                        detailTracks = ArtistAlbumGrouping.playbackOrder(viewModel.tracksByAlbumArtist(artist.name))
                        detailGroupedByAlbum = true
                        detailFromAlbumArtist = true
                    },
                    onFolder = { folder -> folderPath = folder.path },
                    onPlaylist = { playlist ->
                        detailTitle = playlist.name
                        detailTracks = viewModel.tracksByIds(playlist.trackIds)
                    },
                    onAudiobook = { book ->
                        detailTitle = book.title
                        detailTracks = book.chapters
                        detailAudiobook = book
                    },
                )
                Text(
                    "In ${selectedTab.label}",
                    modifier = Modifier.padding(horizontal = layout.screenPadding.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
            when (selectedTab) {
                LibraryTab.SONGS -> FilteredList(appliedQuery, visibleTracks.isEmpty() && state.musicTracks.isNotEmpty()) {
                    TrackList(visibleTracks, state, viewModel, onEditTags)
                }
                LibraryTab.FOLDERS -> FolderPane(
                    state = state,
                    viewModel = viewModel,
                    path = folderPath,
                    query = appliedQuery,
                    onPath = { folderPath = it },
                    onEditTags = onEditTags,
                    onOpenFilters = { onShowFolderFilters(true) },
                    onOpenTracks = { title, tracks ->
                        detailTitle = title
                        detailTracks = tracks
                        detailQueueId = null
                        detailFromFolder = true
                        detailGroupedByAlbum = false
                    },
                )
                LibraryTab.ALBUMS -> FilteredList(appliedQuery, visibleAlbums.isEmpty() && state.albums.isNotEmpty()) {
                    AlbumGrid(
                        albums = visibleAlbums,
                        listLayout = state.settings.libraryBrowseLayouts.albums == LibraryBrowseLayout.LIST,
                    ) { album ->
                        detailTitle = album.name
                        detailTracks = viewModel.tracksInAlbum(album.albumId)
                        detailQueueId = null
                        detailGroupedByAlbum = false
                    }
                }
                LibraryTab.ARTISTS -> FilteredList(appliedQuery, visibleArtists.isEmpty() && state.artists.isNotEmpty()) {
                    ArtistGrid(
                        artists = visibleArtists,
                        listLayout = state.settings.libraryBrowseLayouts.artists == LibraryBrowseLayout.LIST,
                    ) { artist ->
                        detailTitle = artist.name
                        detailTracks = ArtistAlbumGrouping.playbackOrder(viewModel.tracksByArtist(artist.name))
                        detailQueueId = null
                        detailGroupedByAlbum = true
                        detailFromAlbumArtist = false
                        expandedAlbums = emptyList()
                    }
                }
                LibraryTab.ALBUM_ARTISTS -> FilteredList(appliedQuery, visibleAlbumArtists.isEmpty() && state.albumArtists.isNotEmpty()) {
                    ArtistGrid(
                        artists = visibleAlbumArtists,
                        listLayout = state.settings.libraryBrowseLayouts.albumArtists == LibraryBrowseLayout.LIST,
                    ) { artist ->
                        detailTitle = artist.name
                        detailTracks = ArtistAlbumGrouping.playbackOrder(viewModel.tracksByAlbumArtist(artist.name))
                        detailQueueId = null
                        detailGroupedByAlbum = true
                        detailFromAlbumArtist = true
                        expandedAlbums = emptyList()
                    }
                }
                LibraryTab.GENRES -> FilteredList(appliedQuery, visibleGenres.isEmpty() && state.genres.isNotEmpty()) {
                    GenreGrid(
                        genres = visibleGenres,
                        listLayout = state.settings.libraryBrowseLayouts.genres == LibraryBrowseLayout.LIST,
                    ) { genre ->
                        detailTitle = genre.name
                        detailTracks = viewModel.tracksByGenre(genre.name)
                        detailQueueId = null
                        detailGroupedByAlbum = false
                    }
                }
                LibraryTab.AUDIOBOOKS -> AudiobooksPane(
                    state = state,
                    viewModel = viewModel,
                    query = appliedQuery,
                    onChooseFolders = onOpenAudiobookSettings,
                    onOpen = { book ->
                        detailTitle = book.title
                        detailTracks = book.chapters
                        detailQueueId = null
                        detailAudiobook = book
                        detailGroupedByAlbum = false
                    },
                )
                LibraryTab.PLAYLISTS -> PlaylistPane(
                    state = state,
                    viewModel = viewModel,
                    query = appliedQuery,
                    onOpen = { title, tracks ->
                        detailTitle = title
                        detailTracks = tracks
                        detailQueueId = null
                        detailGroupedByAlbum = false
                    },
                    onOpenQueue = { queue ->
                        detailTitle = queue.name
                        detailTracks = viewModel.tracksByIds(queue.trackIds)
                        detailQueueId = queue.id
                        detailGroupedByAlbum = false
                    },
                )
            }
            }
            }
        }
        }
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, bottom = fieldBottom),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (searchOpen) {
                InListSearchField(
                    query = listQuery,
                    onQueryChange = { listQuery = it },
                    onClear = { clearListQuery() },
                    onSearch = { hideKeyboard() },
                    focusRequester = searchFocus,
                    onFocusChange = { searchFocused = it },
                    modifier = Modifier.weight(1f),
                )
            } else {
                SearchIconButton(onClick = { searchExpanded = true })
                if (playerBar != null) {
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f)) { playerBar() }
                }
            }
        }
    }
}

@Composable
private fun InListSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onSearch: () -> Unit,
    focusRequester: FocusRequester,
    onFocusChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val layout = LocalCadenceLayout.current
    val textColor = MaterialTheme.colorScheme.onSurface
    Row(
        modifier
            .fillMaxWidth()
            .height(layout.inListSearchHeight.dp)
            .padding(horizontal = 8.dp)
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f), RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.68f)),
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
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
                .focusRequester(focusRequester)
                .onFocusChanged { onFocusChange(it.isFocused) },
            singleLine = true,
            textStyle = TextStyle(
                color = textColor,
                fontSize = if (layout.isCompact) 13.sp else 14.sp,
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            "Search in this list",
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

@Composable
private fun SearchIconButton(onClick: () -> Unit) {
    val layout = LocalCadenceLayout.current
    Box(
        Modifier
            .size(layout.searchIconSize.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Rounded.Search,
            contentDescription = "Search in this list",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(layout.floatingNavGlyphSize.dp),
        )
    }
}

@Composable
private fun FilteredList(
    query: String,
    noMatches: Boolean,
    content: @Composable () -> Unit,
) {
    if (query.isNotEmpty() && noMatches) {
        EmptyLibraryMessage("No matches in this list")
    } else {
        content()
    }
}

@Composable
private fun ArtistAlbumDetail(
    tracks: List<Track>,
    state: LibraryUiState,
    viewModel: MainViewModel,
    expandedAlbums: List<String>,
    onExpandedAlbums: (List<String>) -> Unit,
    onEditTags: (List<Track>) -> Unit,
) {
    val layout = LocalCadenceLayout.current
    val sections = remember(tracks) { ArtistAlbumGrouping.sections(tracks) }
    val indexById = remember(tracks) { tracks.mapIndexed { index, track -> track.id to index }.toMap() }
    val expanded = remember(expandedAlbums) { expandedAlbums.toSet() }
    LazyColumn(contentPadding = PaddingValues(bottom = listBottomClearance(LocalBottomChrome.current))) {
        sections.forEach { section ->
            val albumKey = "${section.albumId}-${section.name}"
            val open = albumKey in expanded
            item(key = "album-$albumKey") {
                val chevronRotation by animateFloatAsState(if (open) 180f else 0f, label = "album-chevron")
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable {
                            onExpandedAlbums(
                                if (open) expandedAlbums - albumKey else expandedAlbums + albumKey,
                            )
                        }
                        .padding(
                            horizontal = layout.listHorizontalPadding.dp,
                            vertical = layout.listVerticalPadding.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AlbumArt(
                        albumId = section.artworkAlbumId,
                        contentDescription = section.name,
                        modifier = Modifier.size(layout.trackArtSize.dp),
                        corner = layout.trackArtCorner.dp,
                        sizeHint = layout.trackArtSize.dp,
                    )
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(start = if (layout.isCompact) 8.dp else 12.dp),
                    ) {
                        Text(section.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (section.year > 0) "${section.year} · ${section.tracks.size} tracks" else "${section.tracks.size} tracks",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (open) "Collapse album" else "Expand album",
                        modifier = Modifier.rotate(chevronRotation),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = { viewModel.playTracks(section.tracks) }) { Text("Play") }
                }
            }
            if (open) {
                items(section.tracks, key = { "track-${section.albumId}-${it.id}" }, contentType = { "track" }) { track ->
                    Box(Modifier.animateItem()) {
                        TrackRow(
                            track = track,
                            selected = track.id in state.selectedIds,
                            selectionMode = state.selectionMode,
                            favorite = track.id in state.favorites,
                            queues = state.queues,
                            onClick = {
                                if (state.selectionMode) {
                                    viewModel.toggleSelected(track.id)
                                } else {
                                    viewModel.playTracks(tracks, indexById[track.id] ?: 0)
                                }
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
        }
    }
}

@Composable
private fun TrackList(
    tracks: List<Track>,
    state: LibraryUiState,
    viewModel: MainViewModel,
    onEditTags: (List<Track>) -> Unit,
    queueId: Long? = null,
    audiobook: app.cadence.player.domain.Audiobook? = null,
    folderAudiobooks: Boolean = false,
) {
    val layout = LocalCadenceLayout.current
    LazyColumn(contentPadding = PaddingValues(bottom = listBottomClearance(LocalBottomChrome.current))) {
        itemsIndexed(tracks, key = { _, track -> track.id }, contentType = { _, _ -> "track" }) { index, track ->
            TrackRow(
                track = track,
                selected = track.id in state.selectedIds,
                selectionMode = state.selectionMode,
                favorite = track.id in state.favorites,
                queues = state.queues,
                onClick = {
                    if (state.selectionMode) {
                        viewModel.toggleSelected(track.id)
                    } else if (audiobook != null) {
                        viewModel.playAudiobook(audiobook, resume = false, startIndex = index)
                    } else if (queueId != null) {
                        viewModel.playExistingQueue(queueId, index)
                    } else {
                        viewModel.playTracks(tracks, index)
                    }
                },
                onLongClick = { viewModel.enterSelection(track.id) },
                onPlayNext = { viewModel.playNext(listOf(track)) },
                onAddToQueue = { viewModel.addToQueue(listOf(track)) },
                onSendToQueue = { viewModel.sendToQueue(it, listOf(track)) },
                onFavorite = { viewModel.toggleFavorite(track.id) },
                onEditTags = { onEditTags(listOf(track)) },
                audiobookAction = if (folderAudiobooks) folderAudiobookLabel(track, state) else null,
                audiobookEnabled = !AudiobookCatalog.insideChosenFolder(track, state.settings.audiobookFolders),
                onAudiobookAction = {
                    viewModel.setAudiobookFile(track, AudiobookCatalog.fileKey(track) !in state.settings.audiobookFiles)
                },
            )
        }
    }
}

@Composable
private fun AlbumGrid(
    albums: List<AlbumGroup>,
    listLayout: Boolean,
    onClick: (AlbumGroup) -> Unit,
) {
    val layout = LocalCadenceLayout.current
    if (listLayout) {
        LazyColumn(contentPadding = PaddingValues(bottom = listBottomClearance(LocalBottomChrome.current))) {
            items(albums, key = { it.albumId }, contentType = { "album" }) { album ->
                LibraryListRow(
                    title = album.name,
                    subtitle = "${album.artist} · ${album.trackCount} tracks",
                    albumId = album.albumId,
                    onClick = { onClick(album) },
                )
            }
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(layout.albumGridColumns),
        contentPadding = PaddingValues(
            start = layout.listHorizontalPadding.dp,
            end = layout.listHorizontalPadding.dp,
            top = 8.dp,
            bottom = listBottomClearance(LocalBottomChrome.current),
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
private fun ArtistGrid(
    artists: List<ArtistGroup>,
    listLayout: Boolean,
    onClick: (ArtistGroup) -> Unit,
) {
    val layout = LocalCadenceLayout.current
    val names = remember(artists) { artists.map { it.name } }
    val jumpTargets by produceState(emptyMap<Char, Int>(), names) {
        value = withContext(Dispatchers.Default) { ArtistIndex.jumpTargets(names) }
    }
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    var scrubLetter by remember { mutableStateOf<Char?>(null) }

    fun jumpTo(letter: Char) {
        val index = jumpTargets[letter] ?: return
        if (listLayout) {
            listState.requestScrollToItem(index)
        } else {
            gridState.requestScrollToItem(ArtistIndex.gridScrollItemIndex(index, layout.artistGridColumns))
        }
    }

    Box(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxHeight()) {
                if (listLayout) {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(bottom = listBottomClearance(LocalBottomChrome.current)),
                    ) {
                        itemsIndexed(artists, key = { _, artist -> artist.name }, contentType = { _, _ -> "artist" }) { _, artist ->
                            LibraryListRow(
                                title = artist.name,
                                subtitle = "${artist.albumCount} albums · ${artist.trackCount} tracks",
                                albumId = artist.artworkAlbumId,
                                fallbackInitial = artist.name,
                                onClick = { onClick(artist) },
                            )
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(layout.artistGridColumns),
                        state = gridState,
                        contentPadding = PaddingValues(
                            start = layout.listHorizontalPadding.dp,
                            end = layout.listHorizontalPadding.dp,
                            top = 8.dp,
                            bottom = listBottomClearance(LocalBottomChrome.current),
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
            }
            if (artists.isNotEmpty()) {
                ArtistIndexBar(
                    names = names,
                    onLetter = ::jumpTo,
                    onScrubbing = { active, letter ->
                        scrubLetter = if (active) letter else null
                    },
                    modifier = Modifier.padding(bottom = LocalBottomChrome.current),
                )
            }
        }
        scrubLetter?.let { letter ->
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(if (layout.isCompact) 56.dp else 72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.92f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    letter.toString(),
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (layout.isCompact) 28.sp else 36.sp,
                )
            }
        }
    }
}

@Composable
private fun ArtistIndexBar(
    names: List<String>,
    onLetter: (Char) -> Unit,
    onScrubbing: (Boolean, Char?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val layout = LocalCadenceLayout.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    var heightPx by remember { mutableIntStateOf(0) }
    val heightDp = with(density) { heightPx.toDp().value }
    val displayed = remember(heightDp) {
        if (heightDp <= 0f) emptyList() else ArtistIndex.displayedLetters(heightDp)
    }
    val firstByLetter = remember(names) { ArtistIndex.firstIndexByLetter(names) }
    val displayedState = rememberUpdatedState(displayed)
    val onLetterState = rememberUpdatedState(onLetter)
    val onScrubbingState = rememberUpdatedState(onScrubbing)
    val barWidth = if (layout.isCompact) 20.dp else 24.dp
    val letterSp = if (layout.isCompact) 9.sp else 11.sp

    Column(
        modifier
            .width(barWidth)
            .fillMaxHeight()
            .onSizeChanged { heightPx = it.height }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val letters = displayedState.value
                    if (letters.isEmpty() || size.height <= 0) return@awaitEachGesture
                    val down = awaitFirstDown()
                    down.consume()
                    var lastLetter: Char? = null
                    fun jumpAt(y: Float) {
                        val fraction = y / size.height.toFloat()
                        val letter = ArtistIndex.letterAtOffset(letters, fraction)
                        if (letter == lastLetter) return
                        lastLetter = letter
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onScrubbingState.value(true, letter)
                        onLetterState.value(letter)
                    }
                    jumpAt(down.position.y)
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        jumpAt(change.position.y)
                        change.consume()
                    } while (event.changes.any { it.pressed })
                    onScrubbingState.value(false, null)
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        displayed.forEach { letter ->
            val present = letter != null && firstByLetter.containsKey(letter)
            Box(
                Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = letter?.toString() ?: "·",
                    fontSize = letterSp,
                    fontWeight = if (present) FontWeight.SemiBold else FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface.copy(
                        alpha = when {
                            letter == null -> 0.35f
                            present -> 0.9f
                            else -> 0.28f
                        },
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun GenreGrid(
    genres: List<GenreGroup>,
    listLayout: Boolean,
    onClick: (GenreGroup) -> Unit,
) {
    val layout = LocalCadenceLayout.current
    if (listLayout) {
        LazyColumn(contentPadding = PaddingValues(bottom = listBottomClearance(LocalBottomChrome.current))) {
            itemsIndexed(genres, key = { _, genre -> genre.name }, contentType = { _, _ -> "genre" }) { _, genre ->
                LibraryListRow(
                    title = genre.name,
                    subtitle = "${genre.trackCount} tracks",
                    fallbackInitial = genre.name,
                    onClick = { onClick(genre) },
                )
            }
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(layout.artistGridColumns),
        contentPadding = PaddingValues(
            start = layout.listHorizontalPadding.dp,
            end = layout.listHorizontalPadding.dp,
            top = 8.dp,
            bottom = listBottomClearance(LocalBottomChrome.current),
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
private fun LibraryListRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    albumId: Long = 0L,
    fallbackInitial: String = title,
) {
    val layout = LocalCadenceLayout.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(
                horizontal = layout.listHorizontalPadding.dp,
                vertical = layout.listVerticalPadding.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (albumId > 0L) {
            AlbumArt(
                albumId = albumId,
                contentDescription = title,
                modifier = Modifier.size(layout.trackArtSize.dp),
                corner = layout.trackArtCorner.dp,
                sizeHint = layout.trackArtSize.dp,
            )
        } else {
            Box(
                Modifier
                    .size(layout.trackArtSize.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    fallbackInitial.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Column(
            Modifier
                .weight(1f)
                .padding(start = if (layout.isCompact) 8.dp else 12.dp),
        ) {
            Text(title, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FolderPane(
    state: LibraryUiState,
    viewModel: MainViewModel,
    path: String,
    query: String,
    onPath: (String) -> Unit,
    onEditTags: (List<Track>) -> Unit,
    onOpenFilters: () -> Unit,
    onOpenTracks: (String, List<Track>) -> Unit,
) {
    val layout = LocalCadenceLayout.current
    val volumes = state.storageVolumes.ifEmpty {
        StorageLabels.inferFromPaths(state.folders.map { it.path } + state.tracks.map { it.folderPath })
    }
    if (state.settings.folderBrowseMode == FolderBrowseMode.FLAT) {
        var visibleFolders by remember { mutableStateOf(state.folders) }
        LaunchedEffect(state.folders, volumes, query) {
            visibleFolders = withContext(Dispatchers.Default) {
                if (query.isEmpty()) state.folders
                else state.folders.filter {
                    ListSearch.matchesName(query, StorageLabels.displayName(it.path, it.name, volumes))
                }
            }
        }
        val labels by produceState(emptyList<String>(), visibleFolders, volumes) {
            value = withContext(Dispatchers.Default) {
                FolderIndex.labels(
                    visibleFolders.map { StorageLabels.displayName(it.path, it.name, volumes) },
                )
            }
        }
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = layout.listHorizontalPadding.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Folders",
                    modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                    style = MaterialTheme.typography.titleSmall,
                )
                IconButton(onClick = onOpenFilters, modifier = Modifier.size(layout.actionIconSize.dp)) {
                    Icon(CadenceIcons.Filter, contentDescription = "Folder filters")
                }
            }
            if (state.folders.isEmpty()) {
                EmptyLibraryMessage(folderEmptyMessage(state))
                return
            }
            if (query.isNotEmpty() && visibleFolders.isEmpty()) {
                EmptyLibraryMessage("No matches in this list")
                return
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                FolderIndexedList(labels = labels, resetKey = "flat") { listState ->
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = listBottomClearance(LocalBottomChrome.current)),
                    ) {
                        items(visibleFolders, key = { it.path.ifBlank { it.name } }) { folder ->
                            val displayName = StorageLabels.displayName(folder.path, folder.name, volumes)
                            FolderRow(
                                name = displayName,
                                subtitle = "${folder.trackCount} tracks · ${StorageLabels.displayPath(folder.path, volumes)}",
                                playEnabled = folder.trackCount > 0,
                                onOpen = {
                                    onOpenTracks(
                                        displayName,
                                        viewModel.tracksForFolderPlayback(folder.path, includeSubfolders = false),
                                    )
                                },
                                onPlay = {
                                    viewModel.playTracks(
                                        viewModel.tracksForFolderPlayback(folder.path, includeSubfolders = false),
                                    )
                                },
                                audiobookFolder = folder.path in state.settings.audiobookFolders,
                                onToggleAudiobookFolder = {
                                    viewModel.setAudiobookFolder(folder.path, folder.path !in state.settings.audiobookFolders)
                                },
                            )
                        }
                    }
                }
            }
        }
        return
    }
    val tree = state.folderTree
    val node = remember(tree, path) { findNode(tree, path) ?: tree }
    val nestedTracks = remember(state.tracks, path) { viewModel.tracksInFolder(path) }
    val directTracks = remember(state.tracks, path) { viewModel.tracksDirectlyInFolder(path) }
    val crumbs = remember(path, volumes) { StorageLabels.breadcrumbs(path, volumes) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = layout.listHorizontalPadding.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (path.isNotBlank()) {
                    TextButton(onClick = { onPath(StorageLabels.browseParent(path)) }) { Text("Up") }
                }
                if (crumbs.isEmpty()) {
                    Text(
                        "Folders",
                        modifier = Modifier.clickable { onPath("") }.padding(8.dp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                crumbs.forEachIndexed { index, crumb ->
                    Text(
                        if (index == 0) crumb.label else "/ ${crumb.label}",
                        modifier = Modifier.clickable { onPath(crumb.path) }.padding(8.dp),
                        maxLines = 1,
                        color = if (index == crumbs.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                    )
                }
            }
            IconButton(onClick = onOpenFilters, modifier = Modifier.size(layout.actionIconSize.dp)) {
                Icon(CadenceIcons.Filter, contentDescription = "Folder filters")
            }
        }
        if (nestedTracks.isNotEmpty()) {
            FolderPlaybackBar(
                title = if (path.isBlank()) {
                    "All folders"
                } else {
                    StorageLabels.displayName(node.path.ifBlank { path }, node.name, volumes)
                },
                tracks = nestedTracks,
                showBack = false,
                onBack = {},
                onPlay = { viewModel.playTracks(nestedTracks) },
                onShuffle = { viewModel.shuffleTracks(nestedTracks) },
            )
        }
        val children = remember(node, volumes) {
            node.children.sortedBy { StorageLabels.displayName(it.path, it.name, volumes).lowercase() }
        }
        var visibleChildren by remember { mutableStateOf(children) }
        var visibleTracks by remember { mutableStateOf(directTracks) }
        LaunchedEffect(children, directTracks, volumes, query) {
            val filtered = withContext(Dispatchers.Default) {
                val nextChildren = if (query.isEmpty()) children else children.filter {
                    ListSearch.matchesName(query, StorageLabels.displayName(it.path, it.name, volumes))
                }
                val nextTracks = if (query.isEmpty()) directTracks else directTracks.filter {
                    ListSearch.matchesSong(query, it)
                }
                nextChildren to nextTracks
            }
            visibleChildren = filtered.first
            visibleTracks = filtered.second
        }
        val labels by produceState(emptyList<String>(), visibleChildren, visibleTracks, volumes) {
            value = withContext(Dispatchers.Default) {
                FolderIndex.labels(
                    folderNames = visibleChildren.map { StorageLabels.displayName(it.path, it.name, volumes) },
                    songTitles = visibleTracks.map { it.title },
                )
            }
        }
        if (tree.trackCount == 0 && node.children.isEmpty() && directTracks.isEmpty()) {
            EmptyLibraryMessage(folderEmptyMessage(state))
            return
        }
        if (query.isNotEmpty() && visibleChildren.isEmpty() && visibleTracks.isEmpty()) {
            EmptyLibraryMessage("No matches in this list")
            return
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            FolderIndexedList(labels = labels, resetKey = path) { listState ->
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = listBottomClearance(LocalBottomChrome.current)),
                ) {
                    items(visibleChildren, key = { it.path }) { child ->
                        FolderRow(
                            name = StorageLabels.displayName(child.path, child.name, volumes),
                            subtitle = "${child.trackCount} tracks",
                            playEnabled = child.trackCount > 0,
                            onOpen = { onPath(child.path) },
                            onPlay = {
                                viewModel.playTracks(
                                    viewModel.tracksForFolderPlayback(child.path, includeSubfolders = true),
                                )
                            },
                            audiobookFolder = child.path in state.settings.audiobookFolders,
                            onToggleAudiobookFolder = {
                                viewModel.setAudiobookFolder(child.path, child.path !in state.settings.audiobookFolders)
                            },
                        )
                    }
                    itemsIndexed(visibleTracks, key = { _, track -> track.id }, contentType = { _, _ -> "track" }) { index, track ->
                        TrackRow(
                            track = track,
                            selected = track.id in state.selectedIds,
                            selectionMode = state.selectionMode,
                            favorite = track.id in state.favorites,
                            queues = state.queues,
                            onClick = {
                                if (state.selectionMode) viewModel.toggleSelected(track.id) else viewModel.playTracks(visibleTracks, index)
                            },
                            onLongClick = { viewModel.enterSelection(track.id) },
                            onPlayNext = { viewModel.playNext(listOf(track)) },
                            onAddToQueue = { viewModel.addToQueue(listOf(track)) },
                            onSendToQueue = { viewModel.sendToQueue(it, listOf(track)) },
                            onFavorite = { viewModel.toggleFavorite(track.id) },
                            onEditTags = { onEditTags(listOf(track)) },
                            audiobookAction = folderAudiobookLabel(track, state),
                            audiobookEnabled = !AudiobookCatalog.insideChosenFolder(track, state.settings.audiobookFolders),
                            onAudiobookAction = {
                                viewModel.setAudiobookFile(track, AudiobookCatalog.fileKey(track) !in state.settings.audiobookFiles)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderIndexedList(
    labels: List<String>,
    resetKey: Any,
    listContent: @Composable (LazyListState) -> Unit,
) {
    val layout = LocalCadenceLayout.current
    val listState = remember(resetKey) { LazyListState() }
    val jumpTargets by produceState(emptyMap<Char, Int>(), labels) {
        value = withContext(Dispatchers.Default) { ArtistIndex.jumpTargets(labels) }
    }
    var scrubLetter by remember { mutableStateOf<Char?>(null) }
    val showBar = FolderIndex.shouldShow(labels)

    fun jumpTo(letter: Char) {
        val index = jumpTargets[letter] ?: return
        listState.requestScrollToItem(index)
    }

    Box(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxHeight()) {
                listContent(listState)
            }
            if (showBar) {
                ArtistIndexBar(
                    names = labels,
                    onLetter = ::jumpTo,
                    onScrubbing = { active, letter ->
                        scrubLetter = if (active) letter else null
                    },
                    modifier = Modifier.padding(bottom = LocalBottomChrome.current),
                )
            }
        }
        scrubLetter?.let { letter ->
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(if (layout.isCompact) 56.dp else 72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.92f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    letter.toString(),
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (layout.isCompact) 28.sp else 36.sp,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderRow(
    name: String,
    subtitle: String,
    playEnabled: Boolean,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    audiobookFolder: Boolean = false,
    onToggleAudiobookFolder: (() -> Unit)? = null,
) {
    val layout = LocalCadenceLayout.current
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onOpen,
                onLongClick = { if (onToggleAudiobookFolder != null) menu = true },
            )
            .padding(
                start = layout.listHorizontalPadding.dp,
                end = if (layout.isCompact) 2.dp else 4.dp,
                top = layout.listVerticalPadding.dp,
                bottom = layout.listVerticalPadding.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 4.dp, top = 4.dp, bottom = 4.dp)) {
            Text(name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(
            onClick = onPlay,
            enabled = playEnabled,
            modifier = Modifier.size(layout.actionIconSize.dp),
        ) {
            Icon(
                Icons.Rounded.PlayArrow,
                contentDescription = "Play $name",
            )
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text(if (audiobookFolder) "Remove from audiobook folders" else "Set as audiobook folder") },
                onClick = {
                    menu = false
                    onToggleAudiobookFolder?.invoke()
                },
            )
        }
    }
}

@Composable
private fun FolderPlaybackBar(
    title: String,
    tracks: List<Track>,
    showBack: Boolean,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    playLabel: String = "Play",
    shuffleLabel: String = "Shuffle",
) {
    val layout = LocalCadenceLayout.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showBack) {
            TextButton(onClick = onBack) { Text("Back") }
        }
        Text(
            title,
            style = if (layout.isCompact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 8.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        TextButton(onClick = onPlay, enabled = tracks.isNotEmpty()) { Text(playLabel) }
        TextButton(onClick = onShuffle, enabled = tracks.isNotEmpty()) { Text(shuffleLabel) }
    }
}

private fun folderAudiobookLabel(track: Track, state: LibraryUiState): String = when {
    AudiobookCatalog.insideChosenFolder(track, state.settings.audiobookFolders) -> "Already in audiobooks"
    AudiobookCatalog.fileKey(track) in state.settings.audiobookFiles -> "Remove from audiobooks"
    else -> "Add to audiobooks"
}

@Composable
private fun EmptyLibraryMessage(message: String) {
    val layout = LocalCadenceLayout.current
    Text(
        message,
        modifier = Modifier.padding(layout.screenPadding.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
    )
}

private fun folderEmptyMessage(state: LibraryUiState): String = when {
    state.scanning -> "Scanning folders…"
    state.tracks.isEmpty() -> "No songs in the library"
    state.folders.isEmpty() && state.folderTree.trackCount == 0 -> "Loading folders…"
    else -> "No folders found"
}

private fun findNode(node: FolderNode, path: String): FolderNode? {
    val target = FolderPaths.normalize(path)
    if (target.isBlank() || FolderPaths.normalize(node.path) == target) return node
    node.children.forEach { child ->
        findNode(child, target)?.let { return it }
    }
    return null
}

@Composable
private fun PlaylistPane(
    state: LibraryUiState,
    viewModel: MainViewModel,
    query: String,
    onOpen: (String, List<Track>) -> Unit,
    onOpenQueue: (QueueSnapshot) -> Unit,
) {
    val layout = LocalCadenceLayout.current
    val smartKinds = remember(query) {
        SmartPlaylistKind.entries.filter { kind ->
            val label = kind.name.lowercase().replace('_', ' ').replaceFirstChar { it.titlecase() }
            ListSearch.matchesName(query, label)
        }
    }
    val playlists = remember(state.playlists, query) {
        if (query.isEmpty()) state.playlists
        else state.playlists.filter { ListSearch.matchesName(query, it.name) }
    }
    val queues = remember(state.queues, query) {
        if (query.isEmpty()) state.queues
        else state.queues.filter { ListSearch.matchesName(query, it.name) }
    }
    if (query.isNotEmpty() && smartKinds.isEmpty() && playlists.isEmpty() && queues.isEmpty()) {
        EmptyLibraryMessage("No matches in this list")
        return
    }
    LazyColumn(contentPadding = PaddingValues(bottom = listBottomClearance(LocalBottomChrome.current))) {
        if (smartKinds.isNotEmpty()) {
            item {
                Text(
                    "Smart playlists",
                    modifier = Modifier.padding(layout.screenPadding.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        items(smartKinds) { kind ->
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
        if (queues.isNotEmpty() || query.isEmpty()) {
            item {
                Text(
                    "Queues",
                    modifier = Modifier.padding(layout.screenPadding.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        items(queues, key = { "queue-${it.id}" }) { queue ->
            val tracks = remember(queue.trackIds, state.tracks) { viewModel.tracksByIds(queue.trackIds) }
            val active = queue.id == state.activeQueue?.id
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onOpenQueue(queue) }
                    .padding(horizontal = layout.listHorizontalPadding.dp, vertical = layout.listVerticalPadding.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (layout.isCompact) 8.dp else 12.dp),
            ) {
                AlbumArt(tracks.firstOrNull(), Modifier.size(layout.trackArtSize.dp), corner = layout.trackArtCorner.dp)
                Column(Modifier.weight(1f)) {
                    Text(
                        queue.name,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text("${queue.trackIds.size} tracks", style = MaterialTheme.typography.bodySmall)
                }
                Icon(
                    CadenceIcons.QueueMusic,
                    contentDescription = "Queue",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (playlists.isNotEmpty() || query.isEmpty()) {
            item {
                Text(
                    "Your playlists",
                    modifier = Modifier.padding(layout.screenPadding.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        items(playlists, key = { it.id }) { playlist ->
            val tracks = remember(playlist.trackIds, state.tracks) { viewModel.tracksByIds(playlist.trackIds) }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onOpen(playlist.name, tracks) }
                    .padding(horizontal = layout.listHorizontalPadding.dp, vertical = layout.listVerticalPadding.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (layout.isCompact) 8.dp else 12.dp),
            ) {
                AlbumArt(tracks.firstOrNull(), Modifier.size(layout.trackArtSize.dp), corner = layout.trackArtCorner.dp)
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AudiobooksPane(
    state: LibraryUiState,
    viewModel: MainViewModel,
    query: String,
    onChooseFolders: () -> Unit,
    onOpen: (app.cadence.player.domain.Audiobook) -> Unit,
) {
    val layout = LocalCadenceLayout.current
    if (state.settings.audiobookFolders.isEmpty() && state.settings.audiobookFiles.isEmpty()) {
        Column(Modifier.padding(layout.screenPadding.dp)) {
            EmptyLibraryMessage("Choose an audiobook folder, or long-press a file in Folders, to see books here.")
            TextButton(onClick = onChooseFolders) { Text("Choose audiobook folder") }
        }
        return
    }
    val books = remember(state.audiobooks, query) {
        if (query.isEmpty()) state.audiobooks
        else state.audiobooks.filter {
            ListSearch.matchesName(query, it.title) || ListSearch.matchesName(query, it.author)
        }
    }
    if (books.isEmpty()) {
        EmptyLibraryMessage(if (query.isEmpty()) "No audiobooks in the selected folders" else "No matches in this list")
        return
    }
    LazyColumn(contentPadding = PaddingValues(bottom = listBottomClearance(LocalBottomChrome.current))) {
        items(books, key = { it.id }) { book ->
            val progress = state.audiobookProgress[book.id]
            val remaining = AudiobookCatalog.remainingMs(book, progress)
            val fraction = if (book.durationMs <= 0L) 0f else {
                ((book.durationMs - remaining).toFloat() / book.durationMs.toFloat()).coerceIn(0f, 1f)
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onOpen(book) }
                    .padding(horizontal = layout.listHorizontalPadding.dp, vertical = layout.listVerticalPadding.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (layout.isCompact) 8.dp else 12.dp),
            ) {
                AlbumArt(book.cover, Modifier.size(layout.trackArtSize.dp), corner = layout.trackArtCorner.dp)
                Column(Modifier.weight(1f)) {
                    Text(book.title, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(
                            book.author.takeIf { it.isNotBlank() },
                            "${book.chapterCount} chapters",
                            formatDuration(book.durationMs),
                            if (progress != null) AudiobookCatalog.remainingLabel(remaining) else null,
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (progress != null) {
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(3.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun EverythingSection(
    results: app.cadence.player.domain.EverythingResults,
    expanded: Boolean,
    onToggle: () -> Unit,
    onSeeAll: (String) -> Unit,
    onSong: (Track) -> Unit,
    onAlbum: (app.cadence.player.domain.AlbumGroup) -> Unit,
    onArtist: (app.cadence.player.domain.ArtistGroup) -> Unit,
    onAlbumArtist: (app.cadence.player.domain.ArtistGroup) -> Unit = onArtist,
    onFolder: (app.cadence.player.domain.FolderGroup) -> Unit,
    onPlaylist: (app.cadence.player.domain.Playlist) -> Unit,
    onAudiobook: (app.cadence.player.domain.Audiobook) -> Unit,
) {
    val layout = LocalCadenceLayout.current
    Column(Modifier.fillMaxWidth()) {
        Text(
            if (expanded) "Everything ▾" else "Everything ▸",
            modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(horizontal = layout.screenPadding.dp, vertical = 6.dp),
            style = MaterialTheme.typography.titleSmall,
        )
        if (!expanded) return
        Column(Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
            if (results.isEmpty()) {
                Text(
                    "No matches in the library",
                    modifier = Modifier.padding(horizontal = layout.screenPadding.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (results.songs.isNotEmpty()) EverythingGroup("Songs", { onSeeAll("songs") }) {
                results.previewSongs().forEach { track ->
                    Text(track.title, Modifier.fillMaxWidth().clickable { onSong(track) }.padding(horizontal = layout.screenPadding.dp, vertical = 3.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (results.albums.isNotEmpty()) EverythingGroup("Albums", { onSeeAll("albums") }) {
                results.previewAlbums().forEach { album ->
                    Text(album.name, Modifier.fillMaxWidth().clickable { onAlbum(album) }.padding(horizontal = layout.screenPadding.dp, vertical = 3.dp), maxLines = 1)
                }
            }
            if (results.artists.isNotEmpty()) EverythingGroup("Artists", { onSeeAll("artists") }) {
                results.previewArtists().forEach { artist ->
                    Text(artist.name, Modifier.fillMaxWidth().clickable { onArtist(artist) }.padding(horizontal = layout.screenPadding.dp, vertical = 3.dp), maxLines = 1)
                }
            }
            if (results.albumArtists.isNotEmpty()) EverythingGroup("Album artists", { onSeeAll("albumArtists") }) {
                results.previewAlbumArtists().forEach { artist ->
                    Text(artist.name, Modifier.fillMaxWidth().clickable { onAlbumArtist(artist) }.padding(horizontal = layout.screenPadding.dp, vertical = 3.dp), maxLines = 1)
                }
            }
            if (results.folders.isNotEmpty()) EverythingGroup("Folders", { onSeeAll("folders") }) {
                results.previewFolders().forEach { folder ->
                    Text(folder.name, Modifier.fillMaxWidth().clickable { onFolder(folder) }.padding(horizontal = layout.screenPadding.dp, vertical = 3.dp), maxLines = 1)
                }
            }
            if (results.playlists.isNotEmpty()) EverythingGroup("Playlists", { onSeeAll("playlists") }) {
                results.previewPlaylists().forEach { playlist ->
                    Text(playlist.name, Modifier.fillMaxWidth().clickable { onPlaylist(playlist) }.padding(horizontal = layout.screenPadding.dp, vertical = 3.dp), maxLines = 1)
                }
            }
            if (results.audiobooks.isNotEmpty()) EverythingGroup("Audiobooks", { onSeeAll("audiobooks") }) {
                results.previewAudiobooks().forEach { book ->
                    Text(book.title, Modifier.fillMaxWidth().clickable { onAudiobook(book) }.padding(horizontal = layout.screenPadding.dp, vertical = 3.dp), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun EverythingGroup(title: String, onSeeAll: () -> Unit, content: @Composable () -> Unit) {
    val layout = LocalCadenceLayout.current
    Row(Modifier.fillMaxWidth().padding(horizontal = layout.screenPadding.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        TextButton(onClick = onSeeAll) { Text("See all") }
    }
    content()
}

@Composable
internal fun SeeAllResults(
    group: String,
    results: app.cadence.player.domain.EverythingResults,
    state: LibraryUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onEditTags: (List<Track>) -> Unit,
    onOpenAlbum: (app.cadence.player.domain.AlbumGroup) -> Unit = { viewModel.playTracks(viewModel.tracksInAlbum(it.albumId)) },
    onOpenArtist: (app.cadence.player.domain.ArtistGroup) -> Unit = { viewModel.playTracks(viewModel.tracksByArtist(it.name)) },
    onOpenAlbumArtist: (app.cadence.player.domain.ArtistGroup) -> Unit = { viewModel.playTracks(viewModel.tracksByAlbumArtist(it.name)) },
    onOpenFolder: (app.cadence.player.domain.FolderGroup) -> Unit = { viewModel.playTracks(viewModel.tracksInFolder(it.path)) },
    onOpenPlaylist: (app.cadence.player.domain.Playlist) -> Unit = { viewModel.playTracks(viewModel.tracksByIds(it.trackIds)) },
    onOpenAudiobook: (app.cadence.player.domain.Audiobook) -> Unit = { viewModel.playAudiobook(it, resume = true) },
) {
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize()) {
        TextButton(onClick = onBack) { Text("Back") }
        when (group) {
            "songs" -> TrackList(results.songs, state, viewModel, onEditTags)
            "albums" -> LazyColumn { items(results.albums, key = { it.albumId }) { album ->
                Text(album.name, Modifier.fillMaxWidth().clickable { onOpenAlbum(album) }.padding(12.dp))
            } }
            "artists" -> LazyColumn { items(results.artists, key = { it.name }) { artist ->
                Text(artist.name, Modifier.fillMaxWidth().clickable { onOpenArtist(artist) }.padding(12.dp))
            } }
            "albumArtists" -> LazyColumn { items(results.albumArtists, key = { it.name }) { artist ->
                Text(artist.name, Modifier.fillMaxWidth().clickable { onOpenAlbumArtist(artist) }.padding(12.dp))
            } }
            "folders" -> LazyColumn { items(results.folders, key = { it.path }) { folder ->
                Text(folder.name, Modifier.fillMaxWidth().clickable { onOpenFolder(folder) }.padding(12.dp))
            } }
            "playlists" -> LazyColumn { items(results.playlists, key = { it.id }) { playlist ->
                Text(playlist.name, Modifier.fillMaxWidth().clickable { onOpenPlaylist(playlist) }.padding(12.dp))
            } }
            else -> LazyColumn { items(results.audiobooks, key = { it.id }) { book ->
                Text(book.title, Modifier.fillMaxWidth().clickable { onOpenAudiobook(book) }.padding(12.dp))
            } }
        }
    }
}
