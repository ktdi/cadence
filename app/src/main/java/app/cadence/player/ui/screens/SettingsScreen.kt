package app.cadence.player.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import app.cadence.player.data.CrashLog
import app.cadence.player.playback.SeekLog
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cadence.player.domain.FolderBrowseMode
import app.cadence.player.domain.HeadsetAction
import app.cadence.player.domain.LibraryBrowseLayout
import app.cadence.player.domain.LibraryBrowseLayouts
import app.cadence.player.domain.Destination
import app.cadence.player.domain.LibraryTab
import app.cadence.player.domain.ThemeMode
import app.cadence.player.ui.LibraryUiState
import app.cadence.player.ui.MainViewModel
import app.cadence.player.ui.layout.LocalBottomChrome
import app.cadence.player.ui.layout.LocalCadenceLayout
import app.cadence.player.ui.layout.listBottomClearance
import app.cadence.player.ui.theme.AccentChoices

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: LibraryUiState,
    viewModel: MainViewModel,
    onExportQueue: () -> Unit = {},
    onOpenFolderFilters: () -> Unit = {},
    onOpenAudiobookFolders: () -> Unit = {},
) {
    val backupExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let(viewModel::exportBackup)
    }
    val backupImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::importBackup)
    }
    val m3uImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::importM3u)
    }
    val layout = LocalCadenceLayout.current
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(layout.screenPadding.dp)
            .padding(bottom = listBottomClearance(LocalBottomChrome.current)),
        verticalArrangement = Arrangement.spacedBy(if (layout.isCompact) 10.dp else 14.dp),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(onClick = onOpenFolderFilters) { Text("Folder filters") }
            FilledTonalButton(onClick = onExportQueue) { Text("Export queue") }
        }
        Text("Appearance", style = MaterialTheme.typography.titleLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ThemeMode.entries.forEach { mode ->
                FilterChip(selected = state.settings.themeMode == mode, onClick = { viewModel.setTheme(mode) }, label = { Text(mode.name.lowercase()) })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Material You colors", modifier = Modifier.weight(1f))
            Switch(state.settings.dynamicColor, { viewModel.updateSettings { s -> s.copy(dynamicColor = it) } })
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentChoices.forEach { color ->
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(color)
                        .clickable { viewModel.updateSettings { it.copy(accentArgb = color.toArgb(), dynamicColor = false) } },
                )
            }
        }
        Text("Library", style = MaterialTheme.typography.titleLarge)
        LibraryTabsSettings(state, viewModel)
        Text("Audiobooks", style = MaterialTheme.typography.titleLarge)
        Text(
            "Pick the folders that hold audiobooks. Each folder inside one of those is treated as a book.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
        )
        TextButton(onClick = onOpenAudiobookFolders) { Text("Audiobook folders") }
        if (state.settings.audiobookFolders.isNotEmpty()) {
            Text(
                "${state.settings.audiobookFolders.size} folder${if (state.settings.audiobookFolders.size == 1) "" else "s"} selected",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (state.settings.audiobookFiles.isNotEmpty()) {
            Text("Added files", style = MaterialTheme.typography.labelLarge)
            state.settings.audiobookFiles.sorted().forEach { file ->
                val track = state.tracks.firstOrNull { app.cadence.player.domain.AudiobookCatalog.fileKey(it) == file }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        track?.title?.ifBlank { file.substringAfterLast('/') } ?: file.substringAfterLast('/'),
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TextButton(onClick = {
                        viewModel.updateSettings { it.copy(audiobookFiles = it.audiobookFiles - file) }
                    }) { Text("Remove") }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Hide audiobooks from music library", modifier = Modifier.weight(1f))
            Switch(
                state.settings.hideAudiobooksFromLibrary,
                { viewModel.updateSettings { s -> s.copy(hideAudiobooksFromLibrary = it) } },
            )
        }
        LibraryLayoutSettings(state, viewModel)
        Text("Minimum duration ${(state.settings.minDurationMs / 1000)}s")
        Slider(
            value = state.settings.minDurationMs.toFloat(),
            onValueChange = { viewModel.updateSettings { s -> s.copy(minDurationMs = it.toLong()) } },
            valueRange = 0f..120_000f,
        )
        TextButton(onClick = viewModel::rescan) { Text("Rescan library") }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FilterChip(state.settings.folderBrowseMode == FolderBrowseMode.TREE, { viewModel.setFolderMode(FolderBrowseMode.TREE) }, label = { Text("Folder tree") })
            FilterChip(state.settings.folderBrowseMode == FolderBrowseMode.FLAT, { viewModel.setFolderMode(FolderBrowseMode.FLAT) }, label = { Text("Flat folders") })
        }
        Text("Playback", style = MaterialTheme.typography.titleLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Skip silence", modifier = Modifier.weight(1f))
            Switch(state.settings.skipSilence, { viewModel.updateSettings { s -> s.copy(skipSilence = it) } })
        }
        Text("Crossfade ${state.settings.crossfadeMs / 1000f}s")
        Slider(
            value = state.settings.crossfadeMs.toFloat(),
            onValueChange = { viewModel.updateSettings { s -> s.copy(crossfadeMs = it.toInt()) } },
            valueRange = 0f..12_000f,
        )
        HeadsetPicker("Single click", state.settings.headsetSingle) { viewModel.updateSettings { s -> s.copy(headsetSingle = it) } }
        HeadsetPicker("Double click", state.settings.headsetDouble) { viewModel.updateSettings { s -> s.copy(headsetDouble = it) } }
        HeadsetPicker("Triple click", state.settings.headsetTriple) { viewModel.updateSettings { s -> s.copy(headsetTriple = it) } }
        Text("Playlists & backup", style = MaterialTheme.typography.titleLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { m3uImport.launch(arrayOf("audio/x-mpegurl", "audio/mpegurl", "application/vnd.apple.mpegurl", "*/*")) }) { Text("Import M3U / M3U8") }
            TextButton(onClick = { backupExport.launch("cadence-backup.json") }) { Text("Export backup") }
            TextButton(onClick = { backupImport.launch(arrayOf("application/json", "*/*")) }) { Text("Restore backup") }
        }
        Text("About", style = MaterialTheme.typography.titleLarge)
        Text("Cadence is fully offline. No internet permission is requested.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        val context = LocalContext.current
        val crash = remember { CrashLog.read(context) }
        if (!crash.isNullOrBlank()) {
            Text("Last crash", style = MaterialTheme.typography.titleMedium)
            Text(crash, style = MaterialTheme.typography.bodySmall, maxLines = 12, overflow = TextOverflow.Ellipsis)
        }
        val clipboard = LocalClipboardManager.current
        var seekLog by remember { mutableStateOf(SeekLog.dump()) }
        Text("Seek log", style = MaterialTheme.typography.titleMedium)
        Text(
            "Drag, seek, and player events from the current session. Copy this if seeking jumps.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { seekLog = SeekLog.dump() }) { Text("Refresh seek log") }
            TextButton(onClick = {
                seekLog = SeekLog.dump()
                clipboard.setText(AnnotatedString(seekLog))
            }) { Text("Copy seek log") }
        }
        Text(seekLog, style = MaterialTheme.typography.bodySmall, maxLines = 16, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.padding(bottom = 96.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LibraryLayoutSettings(
    state: LibraryUiState,
    viewModel: MainViewModel,
) {
    val layout = LocalCadenceLayout.current
    Column(verticalArrangement = Arrangement.spacedBy(if (layout.isCompact) 4.dp else 6.dp)) {
        Text("Library layout", style = MaterialTheme.typography.titleMedium)
        Text(
            "Choose a two-column grid or a one-per-row list for Albums, Artists, Album artists, and Genres.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
        )
        LibraryBrowseLayouts.GRID_TABS.forEach { tab ->
            val selected = state.settings.libraryBrowseLayouts.layoutFor(tab)
            Text(tab.label, style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(
                    selected = selected == LibraryBrowseLayout.GRID,
                    onClick = {
                        viewModel.updateSettings { settings ->
                            settings.copy(libraryBrowseLayouts = settings.libraryBrowseLayouts.withLayout(tab, LibraryBrowseLayout.GRID))
                        }
                    },
                    label = { Text("Grid") },
                )
                FilterChip(
                    selected = selected == LibraryBrowseLayout.LIST,
                    onClick = {
                        viewModel.updateSettings { settings ->
                            settings.copy(libraryBrowseLayouts = settings.libraryBrowseLayouts.withLayout(tab, LibraryBrowseLayout.LIST))
                        }
                    },
                    label = { Text("List") },
                )
            }
        }
    }
}

@Composable
private fun LibraryTabsSettings(
    state: LibraryUiState,
    viewModel: MainViewModel,
) {
    val layout = LocalCadenceLayout.current
    val tabs = state.settings.libraryTabs.normalized()
    val visibleCount = tabs.visibleTabs().size
    Column(verticalArrangement = Arrangement.spacedBy(if (layout.isCompact) 4.dp else 6.dp)) {
        Text("Library Tabs", style = MaterialTheme.typography.titleMedium)
        Text(
            "Show or hide Songs, Folders, Albums, Artists, Album artists, Genres, Playlists, Audiobooks, and Queues. Long-press and drag icons on the bottom row to reorder them. At least one library tab stays visible.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
        )
        tabs.order.forEach { tab ->
            LibraryTabSettingsRow(
                label = tab.label,
                visible = tab !in tabs.hidden,
                canHide = tabs.canHide(tab),
                compact = layout.isCompact,
                minHeight = layout.settingsTabRowMinHeight,
                onVisible = { viewModel.setLibraryTabVisible(tab, it) },
            )
        }
        state.settings.destinationOrder.normalized().order.forEach { destination ->
            val locked = destination == Destination.SETTINGS
            LibraryTabSettingsRow(
                label = destination.label,
                visible = locked || state.settings.destinationOrder.isVisible(destination),
                canHide = !locked,
                compact = layout.isCompact,
                minHeight = layout.settingsTabRowMinHeight,
                onVisible = { viewModel.setDestinationVisible(destination, it) },
            )
        }
        if (visibleCount == 1) {
            Text(
                "Keep at least one library tab visible.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            )
        }
        TextButton(onClick = viewModel::resetLibraryTabs) { Text("Reset to default") }
    }
}

@Composable
private fun LibraryTabSettingsRow(
    label: String,
    visible: Boolean,
    canHide: Boolean,
    compact: Boolean,
    minHeight: Float,
    onVisible: (Boolean) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = minHeight.dp)
            .defaultMinSize(minHeight = minHeight.dp)
            .padding(vertical = if (compact) 2.dp else 4.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).widthIn(min = 0.dp)) {
                Text(
                    label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!visible) {
                    Text(
                        "Hidden",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    )
                }
            }
            Switch(
                checked = visible,
                onCheckedChange = { checked ->
                    if (checked || canHide) onVisible(checked)
                },
                enabled = !visible || canHide,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeadsetPicker(label: String, value: HeadsetAction, onChange: (HeadsetAction) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            HeadsetAction.entries.forEach { action ->
                FilterChip(selected = value == action, onClick = { onChange(action) }, label = { Text(action.name.lowercase().replace('_', ' ')) })
            }
        }
    }
}
