package app.cadence.player.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import app.cadence.player.ui.icons.CadenceIcons
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cadence.player.domain.LibraryTab
import app.cadence.player.domain.Track
import app.cadence.player.ui.components.AlbumArt
import app.cadence.player.ui.components.TrackRow
import app.cadence.player.ui.layout.LocalBottomChrome
import app.cadence.player.ui.layout.LocalCadenceLayout
import app.cadence.player.ui.layout.ProvideCadenceLayout
import app.cadence.player.ui.layout.listBottomClearance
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
    ProvideCadenceLayout {
        CadenceRootContent(state, viewModel, hasPermission, onRequestPermission)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CadenceRootContent(
    state: LibraryUiState,
    viewModel: MainViewModel,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    var overlay by remember { mutableStateOf(Overlay.NONE) }
    var tagTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var overflow by remember { mutableStateOf(false) }
    var libraryOverflow by remember { mutableStateOf(false) }
    var showFolderFilters by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val layout = LocalCadenceLayout.current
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
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                if (!hasPermission) {
                    Column(
                        Modifier.padding(layout.screenPadding.dp + 8.dp).statusBarsPadding(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("Cadence needs access to the music on this device. Everything stays offline.")
                        Button(onClick = onRequestPermission, modifier = Modifier.padding(top = 16.dp)) { Text("Grant access") }
                    }
                } else {
                    BoxWithConstraints(
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                    ) {
                        val availableHeight = maxHeight
                        val density = LocalDensity.current
                        val tappableBottom = WindowInsets.tappableElement.getBottom(density)
                        val bottomPad = if (tappableBottom > 0) with(density) { tappableBottom.toDp() } else 4.dp
                        val visibleTabs = state.settings.libraryTabs.visibleTabs()
                        val tabsOnBottom = if (tab == 0) {
                            layout.libraryTabsOnBottom(maxWidth.value, visibleTabs.size)
                        } else {
                            0
                        }
                        val overflowTabs = if (tab == 0) visibleTabs.drop(tabsOnBottom) else emptyList()
                        val leftInset = if (overflowTabs.isNotEmpty()) layout.floatingNavButtonSize else 0f
                        val showIcons = overlay == Overlay.NONE
                        val playerHeight = if (state.nowPlaying.hasMedia) layout.miniPlayerHeight.dp else 0.dp
                        val iconBlock = if (showIcons) layout.floatingNavButtonSize.dp + bottomPad else bottomPad
                        val chrome = playerHeight + iconBlock
                        CompositionLocalProvider(LocalBottomChrome provides chrome) {
                            Box(Modifier.fillMaxSize()) {
                                Column(
                                    Modifier
                                        .fillMaxSize()
                                        .padding(start = leftInset.dp),
                                ) {
                                    if (state.selectionMode) {
                                        SelectionActionsBar(
                                            compact = layout.compactSelectionActions,
                                            overflow = overflow,
                                            onOverflowChange = { overflow = it },
                                            onPlayNext = { viewModel.playNext(viewModel.selectedTracks()) },
                                            onAddToQueue = { viewModel.addToQueue(viewModel.selectedTracks()) },
                                            onEditTags = {
                                                tagTracks = viewModel.selectedTracks()
                                                overlay = Overlay.TAGS
                                            },
                                            onDone = viewModel::clearSelection,
                                        )
                                    }
                                    Box(Modifier.weight(1f).fillMaxWidth()) {
                                        when (tab) {
                                            0 -> LibraryScreen(
                                                state = state,
                                                viewModel = viewModel,
                                                onExportQueue = { exportM3u.launch("cadence-queue.m3u8") },
                                                showFolderFilters = showFolderFilters,
                                                onShowFolderFilters = { showFolderFilters = it },
                                            ) { tracks ->
                                                tagTracks = tracks
                                                overlay = Overlay.TAGS
                                            }
                                            1 -> SearchPane(
                                                state = state,
                                                viewModel = viewModel,
                                                onExportQueue = { exportM3u.launch("cadence-queue.m3u8") },
                                            ) { tracks ->
                                                tagTracks = tracks
                                                overlay = Overlay.TAGS
                                            }
                                            3 -> SettingsScreen(
                                                state = state,
                                                viewModel = viewModel,
                                                onExportQueue = { exportM3u.launch("cadence-queue.m3u8") },
                                            )
                                            else -> LibraryScreen(
                                                state = state,
                                                viewModel = viewModel,
                                                onExportQueue = { exportM3u.launch("cadence-queue.m3u8") },
                                                showFolderFilters = showFolderFilters,
                                                onShowFolderFilters = { showFolderFilters = it },
                                            ) { tracks ->
                                                tagTracks = tracks
                                                overlay = Overlay.TAGS
                                            }
                                        }
                                    }
                                }
                                Column(
                                    Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .padding(start = leftInset.dp),
                                ) {
                                    if (state.nowPlaying.hasMedia) {
                                        MiniPlayer(
                                            state,
                                            viewModel,
                                            onExpand = { overlay = Overlay.NOW_PLAYING },
                                        )
                                    }
                                    if (showIcons) {
                                        BottomIconRow(
                                            tab = tab,
                                            libraryTabs = if (tab == 0) visibleTabs.take(tabsOnBottom) else emptyList(),
                                            showLibraryChrome = tab == 0,
                                            selectedLibraryTab = state.settings.libraryTabs.resolveActive(state.selectedLibraryTab),
                                            viewModel = viewModel,
                                            overflowMenu = libraryOverflow,
                                            onOverflowMenuChange = { libraryOverflow = it },
                                            onExportQueue = { exportM3u.launch("cadence-queue.m3u8") },
                                            onOpenFolderFilters = { showFolderFilters = true },
                                            onLibrary = { tab = 0 },
                                            onSearch = { tab = 1 },
                                            onQueues = { tab = 2; overlay = Overlay.QUEUES },
                                            onSettings = { tab = 3 },
                                            modifier = Modifier.padding(bottom = bottomPad),
                                        )
                                    }
                                }
                                if (showIcons && overflowTabs.isNotEmpty()) {
                                    LeftOverflowColumn(
                                        tabs = overflowTabs,
                                        selectedLibraryTab = state.settings.libraryTabs.resolveActive(state.selectedLibraryTab),
                                        viewModel = viewModel,
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(bottom = iconBlock)
                                            .heightIn(max = (availableHeight - iconBlock).coerceAtLeast(layout.floatingNavButtonSize.dp)),
                                    )
                                }
                            }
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
private fun SelectionActionsBar(
    compact: Boolean,
    overflow: Boolean,
    onOverflowChange: (Boolean) -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onEditTags: () -> Unit,
    onDone: () -> Unit,
) {
    val layout = LocalCadenceLayout.current
    Row(
        Modifier
            .fillMaxWidth()
            .height(layout.libraryTabRowHeight.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            "Selected",
            modifier = Modifier.padding(start = 8.dp),
            style = MaterialTheme.typography.labelLarge,
        )
        if (compact) {
            IconButton(onClick = { onOverflowChange(true) }) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Selection actions")
            }
            DropdownMenu(expanded = overflow, onDismissRequest = { onOverflowChange(false) }) {
                DropdownMenuItem(text = { Text("Play next") }, onClick = {
                    onOverflowChange(false)
                    onPlayNext()
                })
                DropdownMenuItem(text = { Text("Add to queue") }, onClick = {
                    onOverflowChange(false)
                    onAddToQueue()
                })
                DropdownMenuItem(text = { Text("Edit tags") }, onClick = {
                    onOverflowChange(false)
                    onEditTags()
                })
                DropdownMenuItem(text = { Text("Done") }, onClick = {
                    onOverflowChange(false)
                    onDone()
                })
            }
        } else {
            Row {
                TextButton(onClick = onPlayNext) { Text("Next") }
                TextButton(onClick = onAddToQueue) { Text("Queue") }
                TextButton(onClick = onEditTags) { Text("Tags") }
                TextButton(onClick = onDone) { Text("Done") }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BottomIconRow(
    tab: Int,
    libraryTabs: List<LibraryTab>,
    showLibraryChrome: Boolean,
    selectedLibraryTab: LibraryTab,
    viewModel: MainViewModel,
    overflowMenu: Boolean,
    onOverflowMenuChange: (Boolean) -> Unit,
    onExportQueue: () -> Unit,
    onOpenFolderFilters: () -> Unit,
    onLibrary: () -> Unit,
    onSearch: () -> Unit,
    onQueues: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layout = LocalCadenceLayout.current
    var pressedLabel by remember { mutableStateOf<String?>(null) }
    Row(
        modifier
            .fillMaxWidth()
            .height(layout.floatingNavButtonSize.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        libraryTabs.forEach { libraryTab ->
            NamedIcon(
                selected = selectedLibraryTab == libraryTab,
                label = libraryTab.label,
                icon = libraryTabIcon(libraryTab),
                pressedLabel = pressedLabel,
                onPressedLabel = { pressedLabel = it },
                onClick = { viewModel.selectLibraryTab(libraryTab) },
            )
        }
        if (showLibraryChrome) {
            Box(
                Modifier
                    .width(8.dp)
                    .height(18.dp)
                    .padding(horizontal = 3.dp),
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                        .align(Alignment.Center)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)),
                )
            }
        }
        NamedIcon(tab == 0, "Library", CadenceIcons.LibraryMusic, pressedLabel, { pressedLabel = it }, onLibrary)
        NamedIcon(tab == 1, "Search", Icons.Rounded.Search, pressedLabel, { pressedLabel = it }, onSearch)
        NamedIcon(tab == 2, "Queues", CadenceIcons.QueueMusic, pressedLabel, { pressedLabel = it }, onQueues)
        NamedIcon(tab == 3, "Settings", Icons.Rounded.Settings, pressedLabel, { pressedLabel = it }, onSettings)
        if (showLibraryChrome) {
            Box {
                FloatingNavIcon(
                    selected = false,
                    label = "Library actions",
                    icon = Icons.Rounded.MoreVert,
                    onClick = { onOverflowMenuChange(true) },
                    onLongClick = { pressedLabel = "Library actions" },
                )
                DropdownMenu(expanded = overflowMenu, onDismissRequest = { onOverflowMenuChange(false) }) {
                    DropdownMenuItem(text = { Text("Folder filters") }, onClick = {
                        onOverflowMenuChange(false)
                        onOpenFolderFilters()
                    })
                    DropdownMenuItem(text = { Text("Export queue") }, onClick = {
                        onOverflowMenuChange(false)
                        onExportQueue()
                    })
                }
                NameMenu(pressedLabel == "Library actions", "Library actions") { pressedLabel = null }
            }
        }
    }
}

@Composable
private fun LeftOverflowColumn(
    tabs: List<LibraryTab>,
    selectedLibraryTab: LibraryTab,
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
) {
    val layout = LocalCadenceLayout.current
    var pressedLabel by remember { mutableStateOf<String?>(null) }
    Column(
        modifier = modifier
            .width(layout.floatingNavButtonSize.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(layout.floatingNavSpacing.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        tabs.asReversed().forEach { libraryTab ->
            NamedIcon(
                selected = selectedLibraryTab == libraryTab,
                label = libraryTab.label,
                icon = libraryTabIcon(libraryTab),
                pressedLabel = pressedLabel,
                onPressedLabel = { pressedLabel = it },
                onClick = { viewModel.selectLibraryTab(libraryTab) },
            )
        }
    }
}

@Composable
private fun NamedIcon(
    selected: Boolean,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    pressedLabel: String?,
    onPressedLabel: (String?) -> Unit,
    onClick: () -> Unit,
) {
    Box {
        FloatingNavIcon(
            selected = selected,
            label = label,
            icon = icon,
            onClick = onClick,
            onLongClick = { onPressedLabel(label) },
        )
        NameMenu(pressedLabel == label, label) { onPressedLabel(null) }
    }
}

@Composable
private fun NameMenu(expanded: Boolean, label: String, onDismiss: () -> Unit) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(text = { Text(label) }, onClick = onDismiss)
    }
}

private fun libraryTabIcon(tab: LibraryTab) = when (tab) {
    LibraryTab.SONGS -> CadenceIcons.MusicNote
    LibraryTab.FOLDERS -> CadenceIcons.Folder
    LibraryTab.ALBUMS -> CadenceIcons.Album
    LibraryTab.ARTISTS, LibraryTab.ALBUM_ARTISTS -> CadenceIcons.Person
    LibraryTab.GENRES -> CadenceIcons.Label
    LibraryTab.PLAYLISTS -> CadenceIcons.QueueMusic
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FloatingNavIcon(
    selected: Boolean,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val layout = LocalCadenceLayout.current
    val tint = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f)
    }
    val halo = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
        Color.Black.copy(alpha = 0.55f)
    } else {
        Color.White.copy(alpha = 0.7f)
    }
    val interaction = if (onLongClick != null) {
        Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
    } else {
        Modifier.clickable(onClick = onClick)
    }
    Box(
        Modifier
            .size(layout.floatingNavButtonSize.dp)
            .then(interaction),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = halo,
            modifier = Modifier
                .size(layout.floatingNavGlyphSize.dp)
                .offset(x = 0.6.dp, y = 0.6.dp),
        )
        Icon(
            icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(layout.floatingNavGlyphSize.dp),
        )
    }
}

@Composable
private fun MiniPlayer(
    state: LibraryUiState,
    viewModel: MainViewModel,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layout = LocalCadenceLayout.current
    var dx by remember { mutableFloatStateOf(0f) }
    var dy by remember { mutableFloatStateOf(0f) }
    val progress by viewModel.positionMs.collectAsStateWithLifecycle()
    val duration = state.nowPlaying.durationMs.coerceAtLeast(1L)
    val fraction = (progress.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    Surface(
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.68f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column {
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.fillMaxWidth().height(2.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
        )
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
                .clickable(onClick = onExpand)
                .padding(layout.miniPlayerPadding.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AlbumArt(
                viewModel.currentTrack(),
                Modifier.size(layout.miniPlayerArt.dp),
                corner = layout.trackArtCorner.dp,
                sizeHint = layout.miniPlayerArt.dp,
            )
            Spacer(Modifier.width(if (layout.isCompact) 8.dp else 10.dp))
            Column(Modifier.weight(1f).padding(end = 4.dp)) {
                Text(state.nowPlaying.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                Text(state.nowPlaying.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = viewModel::playPause, modifier = Modifier.size(layout.miniPlayerButton.dp)) {
                Icon(if (state.nowPlaying.isPlaying) CadenceIcons.Pause else Icons.Rounded.PlayArrow, "Play")
            }
            IconButton(onClick = viewModel::next, modifier = Modifier.size(layout.miniPlayerButton.dp)) {
                Icon(CadenceIcons.SkipNext, "Next")
            }
            if (layout.showMiniPlayerOpenLabel) {
                TextButton(onClick = onExpand) { Text("Open") }
            }
        }
        }
    }
}

@Composable
private fun SearchPane(
    state: LibraryUiState,
    viewModel: MainViewModel,
    onExportQueue: () -> Unit,
    onEditTags: (List<Track>) -> Unit,
) {
    val layout = LocalCadenceLayout.current
    var overflow by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::setSearch,
                modifier = Modifier.weight(1f).padding(layout.screenPadding.dp),
                label = { Text(layout.searchLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
            )
            IconButton(onClick = { overflow = true }) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Search actions")
            }
            DropdownMenu(expanded = overflow, onDismissRequest = { overflow = false }) {
                DropdownMenuItem(text = { Text("Export queue") }, onClick = {
                    overflow = false
                    onExportQueue()
                })
            }
        }
        val songs = state.searchResults.songs
        androidx.compose.foundation.lazy.LazyColumn(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                bottom = listBottomClearance(LocalBottomChrome.current),
            ),
        ) {
            items(songs.size, key = { songs[it].id }, contentType = { "track" }) { index ->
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
