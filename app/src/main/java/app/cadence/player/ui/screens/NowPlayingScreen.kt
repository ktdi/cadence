package app.cadence.player.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import app.cadence.player.ui.icons.CadenceIcons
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
import app.cadence.player.ui.layout.CadenceLayout
import app.cadence.player.ui.layout.LocalCadenceLayout

@OptIn(ExperimentalLayoutApi::class)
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
    val layout = LocalCadenceLayout.current
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(colors.dominant, colors.muted, MaterialTheme.colorScheme.background))),
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            val metrics = CadenceLayout.metrics(maxWidth.value, maxHeight.value)
            val artSize = metrics.nowPlayingArtSizeDp(maxWidth.value, maxHeight.value).dp
            val artModifier = Modifier
                .size(artSize)
                .pointerInput(track?.id) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (drag > 80) viewModel.previous()
                            if (drag < -80) viewModel.next()
                            drag = 0f
                        },
                        onHorizontalDrag = { _, amount -> drag += amount },
                    )
                }
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        horizontal = metrics.nowPlayingHorizontalPadding.dp,
                        vertical = metrics.nowPlayingVerticalPadding.dp,
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(metrics.actionIconSize.dp),
                    ) { Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close", tint = Color.White) }
                    Text(
                        "Now playing",
                        color = Color.White,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(
                        onClick = onOpenQueue,
                        modifier = Modifier.size(metrics.actionIconSize.dp),
                    ) { Icon(CadenceIcons.QueueMusic, contentDescription = "Queues", tint = Color.White) }
                }
                Spacer(Modifier.height(if (metrics.isCompact) 6.dp else 12.dp))
                if (metrics.useHorizontalNowPlaying) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AlbumArt(
                            track = track,
                            modifier = artModifier,
                            corner = metrics.nowPlayingArtCorner.dp,
                            onColors = { colors = it },
                            sizeHint = artSize,
                        )
                        Column(Modifier.weight(1f)) {
                            TrackMeta(now.title, now.artist, now.album, compact = true, centered = false)
                        }
                    }
                } else {
                    AlbumArt(
                        track = track,
                        modifier = artModifier,
                        corner = metrics.nowPlayingArtCorner.dp,
                        onColors = { colors = it },
                        sizeHint = artSize,
                    )
                    Spacer(Modifier.height(if (metrics.isCompact) 10.dp else 24.dp))
                    TrackMeta(now.title, now.artist, now.album, compact = metrics.isCompact, centered = true)
                }
                Spacer(Modifier.height(if (metrics.isCompact) 8.dp else 16.dp))
                val duration = now.durationMs.coerceAtLeast(1L).toFloat()
                Slider(
                    value = positionMs.toFloat().coerceIn(0f, duration),
                    onValueChange = { viewModel.seekTo(it.toLong()) },
                    valueRange = 0f..duration,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatDuration(positionMs), color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium)
                    Text(formatDuration(now.durationMs), color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium)
                }
                if (state.activeQueue?.name == "Audiobook") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { viewModel.seekBy(-30_000) }) { Text("-30s", color = Color.White) }
                        TextButton(onClick = { viewModel.seekBy(30_000) }) { Text("+30s", color = Color.White) }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(metrics.transportSpacing.dp),
                ) {
                    IconButton(onClick = viewModel::toggleShuffle, modifier = Modifier.size(metrics.actionIconSize.dp)) {
                        Icon(CadenceIcons.Shuffle, null, tint = if (state.activeQueue?.shuffleEnabled == true) colors.vibrant else Color.White)
                    }
                    IconButton(onClick = viewModel::previous, modifier = Modifier.size(metrics.actionIconSize.dp)) {
                        Icon(CadenceIcons.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(metrics.skipIconSize.dp))
                    }
                    FilledIconButton(onClick = viewModel::playPause, modifier = Modifier.size(metrics.playButtonSize.dp), shape = CircleShape) {
                        Icon(if (now.isPlaying) CadenceIcons.Pause else Icons.Rounded.PlayArrow, null, modifier = Modifier.size(metrics.playIconSize.dp))
                    }
                    IconButton(onClick = viewModel::next, modifier = Modifier.size(metrics.actionIconSize.dp)) {
                        Icon(CadenceIcons.SkipNext, null, tint = Color.White, modifier = Modifier.size(metrics.skipIconSize.dp))
                    }
                    IconButton(onClick = viewModel::cycleRepeat, modifier = Modifier.size(metrics.actionIconSize.dp)) {
                        val repeat = state.activeQueue?.repeatMode ?: RepeatMode.OFF
                        Icon(
                            if (repeat == RepeatMode.ONE) CadenceIcons.RepeatOne else CadenceIcons.Repeat,
                            null,
                            tint = if (repeat == RepeatMode.OFF) Color.White else colors.vibrant,
                        )
                    }
                }
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalArrangement = Arrangement.Center,
                ) {
                    IconButton(onClick = { track?.let { viewModel.toggleFavorite(it.id) } }, modifier = Modifier.size(metrics.actionIconSize.dp)) {
                        Icon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Favorite", tint = Color.White)
                    }
                    IconButton(onClick = onOpenLyrics, modifier = Modifier.size(metrics.actionIconSize.dp)) { Icon(CadenceIcons.Lyrics, "Lyrics", tint = Color.White) }
                    IconButton(onClick = onOpenEq, modifier = Modifier.size(metrics.actionIconSize.dp)) { Icon(CadenceIcons.Equalizer, "Equalizer", tint = Color.White) }
                    IconButton(onClick = { showSleep = !showSleep }, modifier = Modifier.size(metrics.actionIconSize.dp)) { Icon(CadenceIcons.Bedtime, "Sleep", tint = Color.White) }
                    IconButton(onClick = { showSpeed = !showSpeed }, modifier = Modifier.size(metrics.actionIconSize.dp)) { Icon(CadenceIcons.Speed, "Speed", tint = Color.White) }
                    IconButton(onClick = onOpenTags, modifier = Modifier.size(metrics.actionIconSize.dp)) { Icon(CadenceIcons.Tune, "Tags", tint = Color.White) }
                }
                AnimatedVisibility(showSpeed) {
                    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        Text("Speed ${"%.2f".format(state.settings.playbackSpeed)}x", color = Color.White)
                        Slider(
                            value = state.settings.playbackSpeed,
                            onValueChange = { viewModel.applySpeed(it, state.settings.playbackPitch) },
                            valueRange = if (state.activeQueue?.name == "Audiobook") 0.75f..2f else 0.5f..2f,
                        )
                        Text("Pitch ${"%.2f".format(state.settings.playbackPitch)}x", color = Color.White)
                        Slider(value = state.settings.playbackPitch, onValueChange = { viewModel.applySpeed(state.settings.playbackSpeed, it) }, valueRange = 0.5f..2f)
                    }
                }
                AnimatedVisibility(showSleep) {
                    Column(Modifier.fillMaxWidth()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(5, 15, 30, 45, 60).forEach { min ->
                                TextButton(onClick = { viewModel.sleepMinutes(min) }) { Text("${min}m", color = Color.White) }
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { viewModel.sleepTracks(1) }) { Text("After 1 track", color = Color.White) }
                            TextButton(onClick = viewModel::sleepEndOfTrack) { Text("End of track", color = Color.White) }
                            TextButton(onClick = viewModel::cancelSleep) { Text("Cancel", color = Color.White) }
                        }
                    }
                }
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    TextButton(onClick = viewModel::setAbA) { Text("A ${state.abRepeat.pointAMs?.let { formatDuration(it) } ?: "—"}", color = Color.White) }
                    TextButton(onClick = viewModel::setAbB) { Text("B ${state.abRepeat.pointBMs?.let { formatDuration(it) } ?: "—"}", color = Color.White) }
                    TextButton(onClick = viewModel::clearAb) { Text("Clear A-B", color = Color.White) }
                }
                if (now.repeatMode == Player.REPEAT_MODE_ONE) {
                    Text("Repeating this track", color = Color.White.copy(alpha = 0.7f))
                }
                Spacer(Modifier.height(if (layout.isCompact) 8.dp else 12.dp))
            }
        }
    }
}

@Composable
private fun TrackMeta(
    title: String,
    artist: String,
    album: String,
    compact: Boolean,
    centered: Boolean,
) {
    val align = if (centered) TextAlign.Center else TextAlign.Start
    val modifier = Modifier.fillMaxWidth()
    Text(
        title.ifBlank { "Nothing playing" },
        color = Color.White,
        style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
        maxLines = if (compact) 1 else 2,
        overflow = TextOverflow.Ellipsis,
        textAlign = align,
        modifier = modifier,
    )
    Text(
        artist,
        color = Color.White.copy(alpha = 0.8f),
        style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = align,
        modifier = modifier,
    )
    Text(
        album,
        color = Color.White.copy(alpha = 0.6f),
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = align,
        modifier = modifier,
    )
}
