package app.cadence.player.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cadence.player.domain.QueueSnapshot
import app.cadence.player.domain.Track
import app.cadence.player.ui.layout.LocalCadenceLayout

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRow(
    track: Track,
    selected: Boolean,
    selectionMode: Boolean,
    favorite: Boolean,
    queues: List<QueueSnapshot>,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onSendToQueue: (Long) -> Unit,
    onFavorite: () -> Unit,
    onEditTags: () -> Unit,
    audiobookAction: String? = null,
    audiobookEnabled: Boolean = true,
    onAudiobookAction: (() -> Unit)? = null,
) {
    val layout = LocalCadenceLayout.current
    var menu by remember { mutableStateOf(false) }
    var sendMenu by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    if (audiobookAction != null) menu = true else onLongClick()
                },
            )
            .padding(horizontal = layout.listHorizontalPadding.dp, vertical = layout.listVerticalPadding.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArt(
            track,
            Modifier.size(layout.trackArtSize.dp),
            corner = layout.trackArtCorner.dp,
            sizeHint = layout.trackArtSize.dp,
        )
        Spacer(Modifier.width(if (layout.isCompact) 8.dp else 12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
            Text(
                "${track.artist} · ${track.album}",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            )
        }
        if (!layout.isExtraCompact) {
            Text(formatDuration(track.durationMs), style = MaterialTheme.typography.labelSmall)
        }
        if (favorite) {
            Icon(
                Icons.Rounded.Favorite,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 4.dp).size(16.dp),
            )
        }
        if (selectionMode) {
            if (selected) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        } else {
            IconButton(
                onClick = { menu = true },
                modifier = Modifier.size(layout.actionIconSize.dp),
            ) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Track actions")
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Play next") }, onClick = { menu = false; onPlayNext() })
                DropdownMenuItem(text = { Text("Add to queue") }, onClick = { menu = false; onAddToQueue() })
                DropdownMenuItem(text = { Text("Send to another queue") }, onClick = { menu = false; sendMenu = true })
                DropdownMenuItem(text = { Text(if (favorite) "Remove favorite" else "Favorite") }, onClick = { menu = false; onFavorite() })
                DropdownMenuItem(text = { Text("Edit tags") }, onClick = { menu = false; onEditTags() })
                if (audiobookAction != null) {
                    DropdownMenuItem(
                        text = { Text(audiobookAction) },
                        enabled = audiobookEnabled,
                        onClick = {
                            menu = false
                            onAudiobookAction?.invoke()
                        },
                    )
                }
            }
            DropdownMenu(expanded = sendMenu, onDismissRequest = { sendMenu = false }) {
                queues.forEach { queue ->
                    DropdownMenuItem(text = { Text(queue.name) }, onClick = { sendMenu = false; onSendToQueue(queue.id) })
                }
            }
        }
    }
}
