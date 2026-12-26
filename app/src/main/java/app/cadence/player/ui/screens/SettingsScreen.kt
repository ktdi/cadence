package app.cadence.player.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.unit.dp
import app.cadence.player.domain.FolderBrowseMode
import app.cadence.player.domain.HeadsetAction
import app.cadence.player.domain.ThemeMode
import app.cadence.player.ui.LibraryUiState
import app.cadence.player.ui.MainViewModel
import app.cadence.player.ui.theme.AccentChoices

@Composable
fun SettingsScreen(
    state: LibraryUiState,
    viewModel: MainViewModel,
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
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Appearance", style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.entries.forEach { mode ->
                FilterChip(selected = state.settings.themeMode == mode, onClick = { viewModel.setTheme(mode) }, label = { Text(mode.name.lowercase()) })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Material You colors", modifier = Modifier.weight(1f))
            Switch(state.settings.dynamicColor, { viewModel.updateSettings { s -> s.copy(dynamicColor = it) } })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
        Text("Minimum duration ${(state.settings.minDurationMs / 1000)}s")
        Slider(
            value = state.settings.minDurationMs.toFloat(),
            onValueChange = { viewModel.updateSettings { s -> s.copy(minDurationMs = it.toLong()) } },
            valueRange = 0f..120_000f,
        )
        TextButton(onClick = viewModel::rescan) { Text("Rescan library") }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(state.settings.folderBrowseMode == FolderBrowseMode.TREE, { viewModel.setFolderMode(FolderBrowseMode.TREE) }, label = { Text("Folder tree") })
            FilterChip(state.settings.folderBrowseMode == FolderBrowseMode.FLAT, { viewModel.setFolderMode(FolderBrowseMode.FLAT) }, label = { Text("Flat folders") })
        }
        Text("Folder filters", style = MaterialTheme.typography.titleMedium)
        Text("Tap a folder to exclude it from the library. Tap again to include it.", style = MaterialTheme.typography.bodySmall)
        viewModel.folders().take(40).forEach { folder ->
            val excluded = folder.path in state.settings.excludedFolders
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
                label = { Text(if (excluded) "Excluded · ${folder.name}" else folder.name) },
            )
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
        TextButton(onClick = { m3uImport.launch(arrayOf("audio/x-mpegurl", "audio/mpegurl", "application/vnd.apple.mpegurl", "*/*")) }) { Text("Import M3U / M3U8") }
        TextButton(onClick = { backupExport.launch("cadence-backup.json") }) { Text("Export backup") }
        TextButton(onClick = { backupImport.launch(arrayOf("application/json", "*/*")) }) { Text("Restore backup") }
        Text("Cadence is fully offline. No internet permission is requested.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
    }
}

@Composable
private fun HeadsetPicker(label: String, value: HeadsetAction, onChange: (HeadsetAction) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            HeadsetAction.entries.forEach { action ->
                FilterChip(selected = value == action, onClick = { onChange(action) }, label = { Text(action.name.lowercase().replace('_', ' ')) })
            }
        }
    }
}
