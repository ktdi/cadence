package app.cadence.player.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cadence.player.domain.StorageLabels
import app.cadence.player.ui.LibraryUiState
import app.cadence.player.ui.MainViewModel
import app.cadence.player.ui.layout.LocalBottomChrome
import app.cadence.player.ui.layout.LocalCadenceLayout
import app.cadence.player.ui.layout.listBottomClearance

@Composable
fun FolderFilterScreen(
    state: LibraryUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit,
) {
    val layout = LocalCadenceLayout.current
    val volumes = state.storageVolumes.ifEmpty {
        StorageLabels.inferFromPaths(state.folders.map { it.path })
    }
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) { Text("Back") }
            Text(
                "Folder filters",
                style = if (layout.isCompact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TextButton(onClick = viewModel::rescan) { Text("Rescan") }
        }
        Text(
            "Tap a folder to exclude it from the library. Tap again to include it.",
            modifier = Modifier.padding(horizontal = layout.screenPadding.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
        )
        if (state.folders.isEmpty()) {
            Text(
                if (state.scanning) "Scanning folders…" else "No folders found",
                modifier = Modifier.padding(layout.screenPadding.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = layout.listHorizontalPadding.dp,
                    end = layout.listHorizontalPadding.dp,
                    bottom = listBottomClearance(LocalBottomChrome.current),
                ),
                verticalArrangement = Arrangement.spacedBy(if (layout.isCompact) 4.dp else 6.dp),
            ) {
                items(state.folders, key = { it.path.ifBlank { it.name } }) { folder ->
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
                        modifier = Modifier.fillMaxWidth(),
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
        }
    }
}
