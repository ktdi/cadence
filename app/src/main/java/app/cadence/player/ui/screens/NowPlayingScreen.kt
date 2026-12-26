package app.cadence.player.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import app.cadence.player.domain.RepeatMode
import app.cadence.player.domain.Track
import app.cadence.player.ui.LibraryUiState
import app.cadence.player.ui.MainViewModel
import app.cadence.player.ui.components.AlbumArt
import app.cadence.player.ui.components.ArtColors
import app.cadence.player.ui.components.formatDuration

@Composable
fun NowPlayingScreen(
    state: LibraryUiState,
    track: Track?,
    viewModel: MainViewModel,
    onClose: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenEq: () -> Unit,
    onOpenTags: () -> Unit,
) {
    var colors by remember { mutableStateOf(ArtColors(Color(0xFF1B1424), Color(0xFFE8B86D), Color(0xFF2A2430))) }
    var drag by remember { mutableFloatStateOf(0f) }
    var showSpeed by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }
    val now = state.nowPlaying
    val positionMs by viewModel.positionMs.collectAsStateWithLifecycle()
    val favorite = track?.id in state.favorites
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(colors.dominant, colors.muted, MaterialTheme.colorScheme.background))),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close", tint = Color.White) }
                Text("Now playing", color = Color.White, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
                IconButton(onClick = onOpenQueue) { Icon(Icons.Rounded.QueueMusic, contentDescription = "Queues", tint = Color.White) }
            }
            Spacer(Modifier.height(12.dp))
            AlbumArt(
                track = track,
                modifier = Modifier
                    .size(300.dp)
                    .pointerInput(track?.id) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (drag > 80) viewModel.previous()
                                if (drag < -80) viewModel.next()
                                drag = 0f
                            },
                            onHorizontalDrag = { _, amount -> drag += amount },
                        )
                    },
                corner = 28.dp,
                onColors = { colors = it },
            )
            Spacer(Modifier.height(24.dp))
            Text(now.title.ifBlank { "Nothing playing" }, color = Color.White, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            Text(now.artist, color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.titleMedium)
            Text(now.album, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(16.dp))
            val duration = now.durationMs.coerceAtLeast(1L).toFloat()
            Slider(
                value = positionMs.toFloat().coerceIn(0f, duration),
                onValueChange = { viewModel.seekTo(it.toLong()) },
                valueRange = 0f..duration,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDuration(positionMs), color = Color.White.copy(alpha = 0.8f))
                Text(formatDuration(now.durationMs), color = Color.White.copy(alpha = 0.8f))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconButton(onClick = viewModel::toggleShuffle) {
                    Icon(Icons.Rounded.Shuffle, null, tint = if (state.activeQueue?.shuffleEnabled == true) colors.vibrant else Color.White)
                }
                IconButton(onClick = viewModel::previous) { Icon(Icons.Rounded.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(36.dp)) }
                FilledIconButton(onClick = viewModel::playPause, modifier = Modifier.size(72.dp), shape = CircleShape) {
                    Icon(if (now.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, modifier = Modifier.size(36.dp))
                }
                IconButton(onClick = viewModel::next) { Icon(Icons.Rounded.SkipNext, null, tint = Color.White, modifier = Modifier.size(36.dp)) }
                IconButton(onClick = viewModel::cycleRepeat) {
                    val repeat = state.activeQueue?.repeatMode ?: RepeatMode.OFF
                    Icon(
                        if (repeat == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        null,
                        tint = if (repeat == RepeatMode.OFF) Color.White else colors.vibrant,
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                IconButton(onClick = { track?.let { viewModel.toggleFavorite(it.id) } }) {
                    Icon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Favorite", tint = Color.White)
                }
                IconButton(onClick = onOpenLyrics) { Icon(Icons.Rounded.Lyrics, "Lyrics", tint = Color.White) }
                IconButton(onClick = onOpenEq) { Icon(Icons.Rounded.Equalizer, "Equalizer", tint = Color.White) }
                IconButton(onClick = { showSleep = !showSleep }) { Icon(Icons.Rounded.Bedtime, "Sleep", tint = Color.White) }
                IconButton(onClick = { showSpeed = !showSpeed }) { Icon(Icons.Rounded.Speed, "Speed", tint = Color.White) }
                IconButton(onClick = onOpenTags) { Icon(Icons.Rounded.Tune, "Tags", tint = Color.White) }
            }
            AnimatedVisibility(showSpeed) {
                Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text("Speed ${"%.2f".format(state.settings.playbackSpeed)}x", color = Color.White)
                    Slider(value = state.settings.playbackSpeed, onValueChange = { viewModel.applySpeed(it, state.settings.playbackPitch) }, valueRange = 0.5f..2f)
                    Text("Pitch ${"%.2f".format(state.settings.playbackPitch)}x", color = Color.White)
                    Slider(value = state.settings.playbackPitch, onValueChange = { viewModel.applySpeed(state.settings.playbackSpeed, it) }, valueRange = 0.5f..2f)
                }
            }
            AnimatedVisibility(showSleep) {
                Column {
                    Row {
                        listOf(5, 15, 30, 45, 60).forEach { min ->
                            TextButton(onClick = { viewModel.sleepMinutes(min) }) { Text("${min}m", color = Color.White) }
                        }
                    }
                    Row {
                        TextButton(onClick = { viewModel.sleepTracks(1) }) { Text("After 1 track", color = Color.White) }
                        TextButton(onClick = viewModel::sleepEndOfTrack) { Text("End of track", color = Color.White) }
                        TextButton(onClick = viewModel::cancelSleep) { Text("Cancel", color = Color.White) }
                    }
                }
            }
            Row {
                TextButton(onClick = viewModel::setAbA) { Text("A ${state.abRepeat.pointAMs?.let { formatDuration(it) } ?: "—"}", color = Color.White) }
                TextButton(onClick = viewModel::setAbB) { Text("B ${state.abRepeat.pointBMs?.let { formatDuration(it) } ?: "—"}", color = Color.White) }
                TextButton(onClick = viewModel::clearAb) { Text("Clear A-B", color = Color.White) }
            }
            if (now.repeatMode == Player.REPEAT_MODE_ONE) {
                Text("Repeating this track", color = Color.White.copy(alpha = 0.7f))
            }
        }
    }
}
