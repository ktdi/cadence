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
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import app.cadence.player.domain.LibraryTab
import app.cadence.player.domain.LibraryTabPosition
import app.cadence.player.domain.StorageLabels
import app.cadence.player.domain.ThemeMode
import app.cadence.player.ui.LibraryUiState
import app.cadence.player.ui.MainViewModel
import app.cadence.player.ui.layout.LocalCadenceLayout
import app.cadence.player.ui.theme.AccentChoices

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: LibraryUiState,
    viewModel: MainViewModel,
    onExportQueue: () -> Unit = {},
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
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(layout.screenPadding.dp),
        verticalArrangement = Arrangement.spacedBy(if (layout.isCompact) 10.dp else 14.dp),
    ) {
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
        LibraryTabPositionSettings(state, viewModel)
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
        Text("Folder filters", style = MaterialTheme.typography.titleMedium)
        Text("Tap a folder to exclude it from the library. Tap again to include it.", style = MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val volumes = state.storageVolumes.ifEmpty {
                StorageLabels.inferFromPaths(state.folders.map { it.path })
            }
            state.folders.take(40).forEach { folder ->
                val excluded = folder.path in state.settings.excludedFolders
                val displayName = StorageLabels.displayPath(folder.path, volumes)
                FilterChip(
                    selected = excluded,
                    onClick = {
                        viewModel.updateSettings { settings ->
                            val next = settings.excludedFolders.toMutableSet()
                            if (!next.add(folder.path)) next.remove(folder.path)
                            settings.copy(excludedFolders = next)
                        }
                        viewModel.rescan()
                    },
                    label = {
                        Text(
                            if (excluded) "Excluded · $displayName" else displayName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }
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
            TextButton(onClick = onExportQueue) { Text("Export queue") }
            TextButton(onClick = { backupExport.launch("cadence-backup.json") }) { Text("Export backup") }
            TextButton(onClick = { backupImport.launch(arrayOf("application/json", "*/*")) }) { Text("Restore backup") }
        }
        Text("Cadence is fully offline. No internet permission is requested.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        Spacer(Modifier.padding(bottom = 96.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LibraryTabPositionSettings(
    state: LibraryUiState,
    viewModel: MainViewModel,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Library tabs position", style = MaterialTheme.typography.titleMedium)
        Text(
            "Show Songs, Folders, Albums, Artists, Album artists, Genres, and Playlists at the top or just above the mini-player.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FilterChip(
                selected = state.settings.libraryTabPosition == LibraryTabPosition.TOP,
                onClick = { viewModel.updateSettings { it.copy(libraryTabPosition = LibraryTabPosition.TOP) } },
                label = { Text("Top") },
            )
            FilterChip(
                selected = state.settings.libraryTabPosition == LibraryTabPosition.BOTTOM,
                onClick = { viewModel.updateSettings { it.copy(libraryTabPosition = LibraryTabPosition.BOTTOM) } },
                label = { Text("Bottom") },
            )
        }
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
            "Show, hide, and reorder Songs, Folders, Albums, Artists, Album artists, Genres, and Playlists. At least one tab stays visible.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
        )
        tabs.order.forEachIndexed { index, tab ->
            LibraryTabSettingsRow(
                tab = tab,
                visible = tab !in tabs.hidden,
                canHide = tabs.canHide(tab),
                canMoveUp = index > 0,
                canMoveDown = index < tabs.order.lastIndex,
                compact = layout.isCompact,
                minHeight = layout.settingsTabRowMinHeight,
                onVisible = { viewModel.setLibraryTabVisible(tab, it) },
                onMoveUp = { viewModel.moveLibraryTab(tab, -1) },
                onMoveDown = { viewModel.moveLibraryTab(tab, 1) },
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
    tab: LibraryTab,
    visible: Boolean,
    canHide: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    compact: Boolean,
    minHeight: Float,
    onVisible: (Boolean) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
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
                    tab.label,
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
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onMoveUp,
                enabled = canMoveUp,
                modifier = Modifier.weight(1f).heightIn(min = 40.dp),
            ) {
                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Move Up", maxLines = 1)
            }
            TextButton(
                onClick = onMoveDown,
                enabled = canMoveDown,
                modifier = Modifier.weight(1f).heightIn(min = 40.dp),
            ) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Move Down", maxLines = 1)
            }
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
