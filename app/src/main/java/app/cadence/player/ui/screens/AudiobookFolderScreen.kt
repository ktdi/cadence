package app.cadence.player.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cadence.player.domain.AudiobookCatalog
import app.cadence.player.domain.FolderNode
import app.cadence.player.domain.FolderPaths
import app.cadence.player.domain.LibraryOrganizer
import app.cadence.player.domain.StorageLabels
import app.cadence.player.ui.LibraryUiState
import app.cadence.player.ui.MainViewModel
import app.cadence.player.ui.layout.LocalBottomChrome
import app.cadence.player.ui.layout.LocalCadenceLayout
import app.cadence.player.ui.layout.listBottomClearance

@Composable
fun AudiobookFolderScreen(
    state: LibraryUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit,
) {
    val layout = LocalCadenceLayout.current
    val volumes = state.storageVolumes.ifEmpty {
        StorageLabels.inferFromPaths(state.tracks.map { it.folderPath })
    }
    val tree = remember(state.folderTree, state.tracks) {
        if (state.folderTree.children.isNotEmpty() || state.tracks.isEmpty()) state.folderTree
        else LibraryOrganizer.folderTree(state.tracks)
    }
    var path by rememberSaveable { mutableStateOf("") }
    val chosen = state.settings.audiobookFolders
    BackHandler {
        if (path.isNotBlank()) path = StorageLabels.browseParent(path) else onBack()
    }
    val node = remember(tree, path) { findFolder(tree, path) ?: tree }
    val children = remember(node) {
        node.children.sortedWith { left, right ->
            AudiobookCatalog.naturalCompare(
                StorageLabels.displayName(left.path, left.name, volumes),
                StorageLabels.displayName(right.path, right.name, volumes),
            )
        }
    }
    val crumbs = remember(path, volumes) { StorageLabels.breadcrumbs(path, volumes) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = {
                if (path.isNotBlank()) path = StorageLabels.browseParent(path) else onBack()
            }) { Text(if (path.isNotBlank()) "Up" else "Back") }
            Text(
                "Audiobook folders",
                style = if (layout.isCompact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = layout.listHorizontalPadding.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Storage",
                modifier = Modifier.clickable { path = "" }.padding(vertical = 6.dp, horizontal = 4.dp),
                color = if (path.isBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                maxLines = 1,
            )
            crumbs.forEach { crumb ->
                Text(
                    " / ${crumb.label}",
                    modifier = Modifier.clickable { path = crumb.path }.padding(vertical = 6.dp),
                    color = if (crumb.path == path) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
            }
        }
        if (chosen.isNotEmpty() || state.settings.audiobookFiles.isNotEmpty()) {
            Column(Modifier.padding(horizontal = layout.screenPadding.dp, vertical = 4.dp)) {
                Text("Chosen folders", style = MaterialTheme.typography.labelLarge)
                chosen.sorted().forEach { folder ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            StorageLabels.displayPath(folder, volumes),
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        TextButton(onClick = { viewModel.setAudiobookFolder(folder, false) }) { Text("×") }
                    }
                }
                if (state.settings.audiobookFiles.isNotEmpty()) {
                    Text("Added files", style = MaterialTheme.typography.labelLarge)
                    state.settings.audiobookFiles.sorted().forEach { file ->
                        val track = state.tracks.firstOrNull { AudiobookCatalog.fileKey(it) == file || it.id.toString() == file }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                track?.title?.ifBlank { file.substringAfterLast('/') } ?: file.substringAfterLast('/'),
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            TextButton(onClick = {
                                if (track != null) viewModel.setAudiobookFile(track, false)
                                else viewModel.updateSettings { it.copy(audiobookFiles = it.audiobookFiles - file) }
                            }) { Text("×") }
                        }
                    }
                }
            }
        }
        if (children.isEmpty()) {
            Text(
                if (state.scanning) "Scanning folders…" else "No folders here",
                modifier = Modifier.padding(layout.screenPadding.dp),
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = layout.listHorizontalPadding.dp,
                    end = layout.listHorizontalPadding.dp,
                    bottom = listBottomClearance(LocalBottomChrome.current),
                ),
            ) {
                items(children, key = { it.path }) { child ->
                    val selected = child.path in chosen
                    val included = !selected && chosen.any { root ->
                        FolderPaths.isSameOrDescendant(root, child.path) && FolderPaths.normalize(root) != child.path
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { path = child.path }
                            .padding(vertical = layout.listVerticalPadding.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                StorageLabels.displayName(child.path, child.name, volumes),
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "${child.children.size} folders · ${child.trackCount} tracks",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                maxLines = 1,
                            )
                        }
                        when {
                            selected -> FilledTonalButton(onClick = { viewModel.setAudiobookFolder(child.path, false) }) {
                                Text("Chosen")
                            }
                            included -> Text(
                                "Included",
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                                modifier = Modifier.padding(horizontal = 12.dp),
                            )
                            else -> TextButton(onClick = { viewModel.setAudiobookFolder(child.path, true) }) {
                                Text("Choose")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun findFolder(node: FolderNode, path: String): FolderNode? {
    if (node.path == path) return node
    node.children.forEach { child ->
        findFolder(child, path)?.let { return it }
    }
    return null
}
