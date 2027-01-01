package app.cadence.player.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cadence.player.ui.LibraryUiState
import app.cadence.player.ui.MainViewModel
import app.cadence.player.ui.components.AlbumArt
import app.cadence.player.ui.components.formatDuration
import app.cadence.player.ui.layout.LocalCadenceLayout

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
    BackHandler(onBack = onBack)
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
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            itemsIndexed(state.queues) { index, queue ->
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
            val activeTracks = viewModel.tracksByIds(state.activeQueue?.trackIds.orEmpty())
            item {
                Text(
                    "Now in ${state.activeQueue?.name ?: "queue"}",
                    modifier = Modifier.padding(layout.screenPadding.dp),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            itemsIndexed(activeTracks) { index, track ->
                Row(
                    Modifier.fillMaxWidth().clickable { viewModel.playTracks(activeTracks, index) }.padding(horizontal = layout.listHorizontalPadding.dp, vertical = layout.listVerticalPadding.dp),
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
