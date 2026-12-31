package app.cadence.player.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cadence.player.domain.Destination
import app.cadence.player.domain.LibraryTab
import app.cadence.player.domain.RepeatMode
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
    var showFolderFilters by remember { mutableStateOf(false) }
    var searchImeVisible by remember { mutableStateOf(false) }
    var libraryDragOrder by remember { mutableStateOf<List<LibraryTab>?>(null) }
    var destinationDragOrder by remember { mutableStateOf<List<Destination>?>(null) }
    var draggingNavId by remember { mutableStateOf<String?>(null) }
    var dragMoved by remember { mutableStateOf(false) }
    val navIconBounds = remember { mutableStateMapOf<String, Rect>() }
    val snackbar = remember { SnackbarHostState() }
    val layout = LocalCadenceLayout.current
    val exportM3u = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/x-mpegurl")) { uri ->
        uri?.let { viewModel.exportM3u(it, viewModel.tracksByIds(state.activeQueue?.trackIds.orEmpty())) }
    }
    LaunchedEffect(tab, state.settings.destinationOrder) {
        val destinations = state.settings.destinationOrder
        if (tab == 1 && !destinations.isVisible(Destination.SEARCH)) tab = 0
        if (tab == 2 && !destinations.isVisible(Destination.QUEUES)) {
            tab = 0
            if (overlay == Overlay.QUEUES) overlay = Overlay.NONE
        }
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
                        val visibleTabs = libraryDragOrder ?: state.settings.libraryTabs.visibleTabs()
                        val destinations = destinationDragOrder ?: state.settings.destinationOrder.visible()
                        val tabsOnBottom = if (tab == 0) {
                            layout.libraryTabsOnBottom(
                                maxWidth.value,
                                visibleTabs.size,
                                destinationCount = destinations.size,
                            )
                        } else {
                            0
                        }
                        val overflowTabs = if (tab == 0) visibleTabs.drop(tabsOnBottom) else emptyList()
                        val hideChromeForIme = tab == 0 && searchImeVisible
                        val leftInset = if (!hideChromeForIme && overflowTabs.isNotEmpty()) layout.floatingNavButtonSize else 0f
                        val showIcons = overlay == Overlay.NONE && !hideChromeForIme
                        val hasPlayer = showIcons && state.nowPlaying.hasMedia
                        val iconBlock = if (showIcons) layout.floatingNavButtonSize.dp + bottomPad else bottomPad
                        val otherTabLine = if (tab != 0 && hasPlayer) layout.miniPlayerBarHeight.dp else 0.dp
                        val chrome = iconBlock + otherTabLine
                        val playerBar: (@Composable () -> Unit)? = if (hasPlayer) {
                            {
                                CompactMiniPlayer(
                                    state = state,
                                    viewModel = viewModel,
                                    onOpen = { overlay = Overlay.NOW_PLAYING },
                                )
                            }
                        } else {
                            null
                        }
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
                                                playerBar = playerBar,
                                                onSearchImeVisible = { searchImeVisible = it },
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
                                                onOpenFolderFilters = {
                                                    tab = 0
                                                    showFolderFilters = true
                                                },
                                            )
                                            else -> LibraryScreen(
                                                state = state,
                                                viewModel = viewModel,
                                                onExportQueue = { exportM3u.launch("cadence-queue.m3u8") },
                                                showFolderFilters = showFolderFilters,
                                                onShowFolderFilters = { showFolderFilters = it },
                                                playerBar = playerBar,
                                                onSearchImeVisible = { searchImeVisible = it },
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
                                        .fillMaxWidth(),
                                ) {
                                    if (tab != 0 && playerBar != null) {
                                        Box(
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(start = leftInset.dp + 8.dp, end = 8.dp, bottom = 4.dp),
                                        ) { playerBar() }
                                    }
                                    if (showIcons) {
                                        Column(
                                            Modifier
                                                .fillMaxWidth()
                                                .background(MaterialTheme.colorScheme.surface)
                                                .padding(bottom = bottomPad),
                                        ) {
                                            BottomIconRow(
                                                tab = tab,
                                                libraryTabs = if (tab == 0) visibleTabs.take(tabsOnBottom) else emptyList(),
                                                destinations = destinations,
                                                showLibraryChrome = tab == 0,
                                                selectedLibraryTab = state.settings.libraryTabs.resolveActive(state.selectedLibraryTab),
                                                viewModel = viewModel,
                                                draggingId = draggingNavId,
                                                iconBounds = navIconBounds,
                                                onDragStart = { id ->
                                                    draggingNavId = id
                                                    dragMoved = false
                                                },
                                                onDrag = { id, root ->
                                                    dragMoved = true
                                                    if (id.startsWith("lib-")) {
                                                        val order = (libraryDragOrder ?: visibleTabs).toMutableList()
                                                        val from = order.indexOfFirst { "lib-${it.name}" == id }
                                                        val target = navIconBounds.entries.firstOrNull { (key, rect) ->
                                                            key.startsWith("lib-") && rect.contains(root)
                                                        }?.key
                                                        val to = order.indexOfFirst { "lib-${it.name}" == target }
                                                        if (from >= 0 && to >= 0 && from != to) {
                                                            val item = order.removeAt(from)
                                                            order.add(to, item)
                                                            libraryDragOrder = order
                                                        }
                                                    } else if (id.startsWith("dest-")) {
                                                        val order = (destinationDragOrder ?: destinations).toMutableList()
                                                        val from = order.indexOfFirst { "dest-${it.name}" == id }
                                                        val target = navIconBounds.entries.firstOrNull { (key, rect) ->
                                                            key.startsWith("dest-") && rect.contains(root)
                                                        }?.key
                                                        val to = order.indexOfFirst { "dest-${it.name}" == target }
                                                        if (from >= 0 && to >= 0 && from != to) {
                                                            val item = order.removeAt(from)
                                                            order.add(to, item)
                                                            destinationDragOrder = order
                                                        }
                                                    }
                                                },
                                                onDragEnd = { moved ->
                                                    if (moved) {
                                                        libraryDragOrder?.let(viewModel::setVisibleLibraryTabOrder)
                                                        destinationDragOrder?.let(viewModel::setDestinationOrder)
                                                    }
                                                    libraryDragOrder = null
                                                    destinationDragOrder = null
                                                    draggingNavId = null
                                                },
                                                onLibrary = { tab = 0 },
                                                onSearch = { tab = 1 },
                                                onQueues = { tab = 2; overlay = Overlay.QUEUES },
                                                onSettings = { tab = 3 },
                                            )
                                        }
                                    }
                                }
                                if (showIcons && overflowTabs.isNotEmpty()) {
                                    LeftOverflowColumn(
                                        tabs = overflowTabs,
                                        selectedLibraryTab = state.settings.libraryTabs.resolveActive(state.selectedLibraryTab),
                                        viewModel = viewModel,
                                        draggingId = draggingNavId,
                                        iconBounds = navIconBounds,
                                        onDragStart = { id ->
                                            draggingNavId = id
                                            dragMoved = false
                                        },
                                        onDrag = { id, root ->
                                            dragMoved = true
                                            val order = (libraryDragOrder ?: visibleTabs).toMutableList()
                                            val from = order.indexOfFirst { "lib-${it.name}" == id }
                                            val target = navIconBounds.entries.firstOrNull { (key, rect) ->
                                                key.startsWith("lib-") && rect.contains(root)
                                            }?.key
                                            val to = order.indexOfFirst { "lib-${it.name}" == target }
                                            if (from >= 0 && to >= 0 && from != to) {
                                                val item = order.removeAt(from)
                                                order.add(to, item)
                                                libraryDragOrder = order
                                            }
                                        },
                                        onDragEnd = { moved ->
                                            if (moved) libraryDragOrder?.let(viewModel::setVisibleLibraryTabOrder)
                                            libraryDragOrder = null
                                            draggingNavId = null
                                        },
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(bottom = iconBlock)
                                            .heightIn(max = (availableHeight - iconBlock).coerceAtLeast(layout.floatingNavButtonSize.dp))
                                            .background(MaterialTheme.colorScheme.surface),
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
    destinations: List<Destination>,
    showLibraryChrome: Boolean,
    selectedLibraryTab: LibraryTab,
    viewModel: MainViewModel,
    draggingId: String?,
    iconBounds: MutableMap<String, Rect>,
    onDragStart: (String) -> Unit,
    onDrag: (String, Offset) -> Unit,
    onDragEnd: (Boolean) -> Unit,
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
                id = "lib-${libraryTab.name}",
                selected = selectedLibraryTab == libraryTab,
                label = libraryTab.label,
                icon = libraryTabIcon(libraryTab),
                pressedLabel = pressedLabel,
                dragging = draggingId == "lib-${libraryTab.name}",
                iconBounds = iconBounds,
                onPressedLabel = { pressedLabel = it },
                onClick = { viewModel.selectLibraryTab(libraryTab) },
                onDragStart = onDragStart,
                onDrag = onDrag,
                onDragEnd = onDragEnd,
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
        destinations.forEach { destination ->
            val selected = when (destination) {
                Destination.LIBRARY -> tab == 0
                Destination.SEARCH -> tab == 1
                Destination.QUEUES -> tab == 2
                Destination.SETTINGS -> tab == 3
            }
            val icon = when (destination) {
                Destination.LIBRARY -> CadenceIcons.LibraryMusic
                Destination.SEARCH -> Icons.Rounded.Search
                Destination.QUEUES -> CadenceIcons.QueueMusic
                Destination.SETTINGS -> Icons.Rounded.Settings
            }
            NamedIcon(
                id = "dest-${destination.name}",
                selected = selected,
                label = destination.label,
                icon = icon,
                pressedLabel = pressedLabel,
                dragging = draggingId == "dest-${destination.name}",
                iconBounds = iconBounds,
                onPressedLabel = { pressedLabel = it },
                onClick = {
                    when (destination) {
                        Destination.LIBRARY -> onLibrary()
                        Destination.SEARCH -> onSearch()
                        Destination.QUEUES -> onQueues()
                        Destination.SETTINGS -> onSettings()
                    }
                },
                onDragStart = onDragStart,
                onDrag = onDrag,
                onDragEnd = onDragEnd,
            )
        }
    }
}

@Composable
private fun LeftOverflowColumn(
    tabs: List<LibraryTab>,
    selectedLibraryTab: LibraryTab,
    viewModel: MainViewModel,
    draggingId: String?,
    iconBounds: MutableMap<String, Rect>,
    onDragStart: (String) -> Unit,
    onDrag: (String, Offset) -> Unit,
    onDragEnd: (Boolean) -> Unit,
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
                id = "lib-${libraryTab.name}",
                selected = selectedLibraryTab == libraryTab,
                label = libraryTab.label,
                icon = libraryTabIcon(libraryTab),
                pressedLabel = pressedLabel,
                dragging = draggingId == "lib-${libraryTab.name}",
                iconBounds = iconBounds,
                onPressedLabel = { pressedLabel = it },
                onClick = { viewModel.selectLibraryTab(libraryTab) },
                onDragStart = onDragStart,
                onDrag = onDrag,
                onDragEnd = onDragEnd,
            )
        }
    }
}

@Composable
private fun NamedIcon(
    id: String,
    selected: Boolean,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    pressedLabel: String?,
    dragging: Boolean,
    iconBounds: MutableMap<String, Rect>,
    onPressedLabel: (String?) -> Unit,
    onClick: () -> Unit,
    onDragStart: (String) -> Unit,
    onDrag: (String, Offset) -> Unit,
    onDragEnd: (Boolean) -> Unit,
) {
    Box {
        FloatingNavIcon(
            id = id,
            selected = selected,
            label = label,
            icon = icon,
            dragging = dragging,
            iconBounds = iconBounds,
            onClick = onClick,
            onLongClick = { onPressedLabel(label) },
            onDragStart = onDragStart,
            onDrag = onDrag,
            onDragEnd = onDragEnd,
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
    id: String,
    selected: Boolean,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    dragging: Boolean,
    iconBounds: MutableMap<String, Rect>,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onDragStart: (String) -> Unit,
    onDrag: (String, Offset) -> Unit,
    onDragEnd: (Boolean) -> Unit,
) {
    val layout = LocalCadenceLayout.current
    val haptic = LocalHapticFeedback.current
    val tint = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    Box(
        Modifier
            .size(layout.floatingNavButtonSize.dp)
            .zIndex(if (dragging) 1f else 0f)
            .graphicsLayer {
                val scale = if (dragging) 1.15f else 1f
                scaleX = scale
                scaleY = scale
            }
            .onGloballyPositioned { coords ->
                coordinates = coords
                iconBounds[id] = coords.boundsInRoot()
            }
            .pointerInput(id) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val released = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        waitForUpOrCancellation()
                    }
                    if (released != null) {
                        onClick()
                        return@awaitEachGesture
                    }
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onDragStart(id)
                    var moved = false
                    val slop = viewConfiguration.touchSlop
                    val start = down.position
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        if ((change.position - start).getDistance() > slop) moved = true
                        if (moved) {
                            val root = coordinates?.localToRoot(change.position) ?: change.position
                            onDrag(id, root)
                        }
                        change.consume()
                    }
                    if (!moved) onLongClick?.invoke()
                    onDragEnd(moved)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(layout.floatingNavGlyphSize.dp),
        )
    }
}

@Composable
private fun CompactMiniPlayer(
    state: LibraryUiState,
    viewModel: MainViewModel,
    onOpen: () -> Unit,
) {
    val layout = LocalCadenceLayout.current
    val progress by viewModel.positionMs.collectAsStateWithLifecycle()
    val duration = state.nowPlaying.durationMs.coerceAtLeast(1L)
    val fraction = (progress.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    val shape = RoundedCornerShape(8.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .height(layout.miniPlayerBarHeight.dp)
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f), shape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.68f))
            .clickable(onClick = onOpen),
    ) {
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.fillMaxWidth().height(2.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
        )
        Row(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AlbumArt(
                viewModel.currentTrack(),
                Modifier.size(layout.miniPlayerBarArt.dp),
                corner = 6.dp,
                sizeHint = layout.miniPlayerBarArt.dp,
            )
            Column(Modifier.weight(1f).padding(horizontal = if (layout.isCompact) 4.dp else 8.dp)) {
                Text(
                    state.nowPlaying.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    state.nowPlaying.artist,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            val queue = state.activeQueue
            val order = if (queue != null && queue.shuffleEnabled && queue.shuffleOrder.size == queue.trackIds.size) {
                queue.shuffleOrder
            } else {
                queue?.trackIds?.indices?.toList().orEmpty()
            }
            val orderPos = order.indexOf(queue?.currentIndex ?: -1)
            val repeatAll = queue?.repeatMode == RepeatMode.ALL
            val canPrevious = progress > 3000L || repeatAll || orderPos > 0
            val canNext = repeatAll || (orderPos >= 0 && orderPos < order.lastIndex)
            val transport = if (layout.isCompact) 40.dp else 44.dp
            val glyph = if (layout.isCompact) 22.dp else 24.dp
            MiniTransportButton(
                enabled = canPrevious,
                onClick = viewModel::previous,
                size = transport,
            ) {
                Icon(
                    CadenceIcons.SkipPrevious,
                    contentDescription = "Previous",
                    tint = transportTint(canPrevious),
                    modifier = Modifier.size(glyph),
                )
            }
            MiniTransportButton(
                enabled = true,
                onClick = viewModel::playPause,
                size = transport,
            ) {
                Icon(
                    if (state.nowPlaying.isPlaying) CadenceIcons.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.nowPlaying.isPlaying) "Pause" else "Play",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(glyph),
                )
            }
            MiniTransportButton(
                enabled = canNext,
                onClick = viewModel::next,
                size = transport,
            ) {
                Icon(
                    CadenceIcons.SkipNext,
                    contentDescription = "Next",
                    tint = transportTint(canNext),
                    modifier = Modifier.size(glyph),
                )
            }
        }
    }
}

@Composable
private fun transportTint(enabled: Boolean) = if (enabled) {
    MaterialTheme.colorScheme.onSurface
} else {
    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
}

@Composable
private fun MiniTransportButton(
    enabled: Boolean,
    onClick: () -> Unit,
    size: androidx.compose.ui.unit.Dp,
    content: @Composable () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(size),
    ) { content() }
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
