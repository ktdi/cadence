package app.cadence.player.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import app.cadence.player.ui.icons.CadenceIcons
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import android.os.SystemClock
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CancellationException
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import app.cadence.player.domain.RepeatMode
import app.cadence.player.domain.SeekDuration
import app.cadence.player.domain.SeekGestureSession
import app.cadence.player.domain.SeekTime
import app.cadence.player.domain.SeekUiState
import app.cadence.player.playback.SeekLog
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
    val favorite = track?.id in state.favorites
    LaunchedEffect(track?.id) { viewModel.ensureMp3Index(track) }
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
            val panelsOpen = showSpeed || showSleep
            Column(
                Modifier
                    .fillMaxSize()
                    .then(if (panelsOpen) Modifier.verticalScroll(rememberScrollState()) else Modifier)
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
                Spacer(Modifier.height(if (metrics.isCompact) 4.dp else 8.dp))
                Column(
                    Modifier
                        .then(if (panelsOpen) Modifier.fillMaxWidth() else Modifier.weight(1f).fillMaxWidth()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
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
                    Spacer(Modifier.height(if (metrics.isCompact) 6.dp else 16.dp))
                    TrackMeta(now.title, now.artist, now.album, compact = metrics.isCompact, centered = true)
                }
                }
                NowPlayingSeekBar(
                    durationMs = app.cadence.player.domain.SeekDuration.resolve(
                        playerDurationMs = now.durationMs,
                        mediaStoreDurationMs = track?.durationMs ?: 0L,
                        indexDurationMs = viewModel.mp3IndexDurationMs(track),
                    ),
                    trackKey = track?.id,
                    edgeInset = (24f - metrics.nowPlayingHorizontalPadding).coerceAtLeast(0f).dp,
                    viewModel = viewModel,
                    onSeek = viewModel::seekTo,
                )
                val indexingUri = track?.uri
                val indexing by viewModel.mp3Indexing.collectAsStateWithLifecycle()
                if (indexingUri != null && indexingUri in indexing) {
                    Text(
                        "Indexing for precise seeking…",
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                if (state.activeQueue?.name == "Audiobook") {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        TextButton(onClick = { viewModel.seekBy(-30_000) }) { Text("-30s", color = Color.White, maxLines = 1) }
                        TextButton(onClick = { viewModel.seekBy(30_000) }) { Text("+30s", color = Color.White, maxLines = 1) }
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

@Composable
private fun NowPlayingSeekBar(
    durationMs: Long,
    trackKey: Long?,
    edgeInset: androidx.compose.ui.unit.Dp,
    viewModel: MainViewModel,
    onSeek: (Long) -> Unit,
) {
    var seekState by remember(trackKey) { mutableStateOf(SeekUiState()) }
    var showTimeDialog by remember { mutableStateOf(false) }
    var timeText by remember { mutableStateOf("") }
    var timeTapBlockedUntil by remember { mutableLongStateOf(0L) }
    val haptics = LocalHapticFeedback.current
    var lockedDurationMs by remember(trackKey) { mutableLongStateOf(durationMs.coerceAtLeast(0L)) }
    LaunchedEffect(durationMs, seekState.dragging) {
        lockedDurationMs = SeekDuration.locked(lockedDurationMs, durationMs.coerceAtLeast(0L), seekState.dragging)
    }
    val duration = lockedDurationMs
    val durationState = rememberUpdatedState(duration)
    val onSeekState = rememberUpdatedState(onSeek)
    val positionState = rememberUpdatedState(viewModel.positionMs)
    val gestureSession = remember(trackKey) { SeekGestureSession() }
    SeekHoldSync(
        positionMs = { viewModel.positionMs.value },
        seekStatus = { viewModel.seekStatus.value },
        seekState = seekState,
        onSettled = { seekState = it },
    )

    Column(Modifier.fillMaxWidth().padding(horizontal = edgeInset)) {
        if (seekState.dragging) {
            Text(
                formatDuration(seekState.dragPositionMs),
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .systemGestureExclusion()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        val started = gestureSession.onDown(
                            pointerId = down.id.value,
                            xPx = down.position.x,
                            widthPx = width,
                            durationMs = durationState.value,
                            originMs = positionState.value.value,
                            nowMs = SystemClock.elapsedRealtime(),
                            changedToDown = down.changedToDown(),
                            previouslyPressed = down.previousPressed,
                        )
                        if (!started) {
                            do {
                                val event = awaitPointerEvent()
                            } while (event.changes.any { it.id == down.id && it.pressed })
                            return@awaitEachGesture
                        }
                        down.consume()
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val originMs = gestureSession.originMs
                        var state = SeekUiState.startDrag(gestureSession.lastTargetMs).copy(seekOriginMs = originMs)
                        seekState = state
                        SeekLog.log("drag start origin=$originMs touch=${gestureSession.lastTargetMs} duration=${durationState.value} width=$width")
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: continue
                                if (change.changedToUp() || !change.pressed) {
                                    val dragged = gestureSession.movedBeyondSlop
                                    val targetMs = gestureSession.onUp(
                                        pointerId = down.id.value,
                                        nowMs = SystemClock.elapsedRealtime(),
                                        pressed = change.pressed,
                                    ) ?: return@awaitEachGesture
                                    change.consume()
                                    state = SeekUiState.release(
                                        state.copy(dragPositionMs = targetMs, dragging = true),
                                        SystemClock.elapsedRealtime(),
                                    )
                                    seekState = state
                                    val kind = if (dragged) "release" else "tap"
                                    SeekLog.log("drag end $kind target=$targetMs origin=$originMs")
                                    onSeekState.value(targetMs)
                                    timeTapBlockedUntil = SystemClock.elapsedRealtime() + 450L
                                    break
                                }
                                gestureSession.onMove(down.id.value, change.position.x, width, durationState.value)
                                state = state.copy(dragPositionMs = gestureSession.lastTargetMs, dragging = true)
                                seekState = state
                                change.consume()
                            }
                        } catch (cancelled: CancellationException) {
                            gestureSession.onCancel()
                            if (seekState.dragging) seekState = SeekUiState()
                            SeekLog.log("drag cancelled origin=$originMs")
                            throw cancelled
                        }
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            SeekThumb(viewModel = viewModel, seekState = seekState, durationMs = duration)
        }
        if (seekState.holdTargetMs != null && !seekState.dragging) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.CenterHorizontally).size(16.dp),
                color = Color.White,
                strokeWidth = 2.dp,
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth().height(32.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SeekTimeLabel(
                viewModel = viewModel,
                seekState = seekState,
                enabled = !seekState.dragging && SystemClock.elapsedRealtime() >= timeTapBlockedUntil,
                onOpen = { shown ->
                    timeText = formatDuration(shown)
                    showTimeDialog = true
                },
            )
            Text(formatDuration(duration), color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium)
        }
    }

    if (showTimeDialog) {
        AlertDialog(
            onDismissRequest = { showTimeDialog = false },
            title = { Text("Go to time") },
            text = {
                OutlinedTextField(
                    value = timeText,
                    onValueChange = { timeText = it },
                    singleLine = true,
                    label = { Text("h:mm:ss or mm:ss") },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val parsed = SeekTime.parse(timeText)
                    if (parsed != null) {
                        val target = parsed.coerceIn(0L, duration)
                        seekState = SeekUiState.tap(target, SystemClock.elapsedRealtime(), viewModel.positionMs.value)
                        SeekLog.log("drag end time-dialog target=$target")
                        onSeek(target)
                        showTimeDialog = false
                    }
                }) { Text("Seek") }
            },
            dismissButton = { TextButton(onClick = { showTimeDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SeekHoldSync(
    positionMs: () -> Long,
    seekStatus: () -> app.cadence.player.playback.SeekStatus,
    seekState: SeekUiState,
    onSettled: (SeekUiState) -> Unit,
) {
    val latestState = rememberUpdatedState(seekState)
    val latestSettled = rememberUpdatedState(onSettled)
    val latestPosition = rememberUpdatedState(positionMs)
    val latestStatus = rememberUpdatedState(seekStatus)
    LaunchedEffect(seekState.dragging, seekState.holdTargetMs, seekState.holdUntilElapsedMs) {
        val holdTarget = seekState.holdTargetMs
        val holdUntil = seekState.holdUntilElapsedMs
        if (seekState.dragging || holdTarget == null) return@LaunchedEffect
        while (true) {
            val now = SystemClock.elapsedRealtime()
            val status = latestStatus.value()
            val current = latestState.value
            // A newer drag or seek replaced this hold. Do not write the old state back.
            if (current.dragging || current.holdTargetMs != holdTarget || current.holdUntilElapsedMs != holdUntil) {
                return@LaunchedEffect
            }
            val next = SeekUiState.clearHoldIfSettled(
                current,
                latestPosition.value(),
                now,
                seekAcked = status.acked,
                playerReady = status.ready,
                buffering = status.buffering,
            )
            if (next.holdTargetMs == null) {
                SeekLog.log("hold cleared pos=${latestPosition.value()} acked=${status.acked} ready=${status.ready}")
                latestSettled.value(next)
                return@LaunchedEffect
            }
            kotlinx.coroutines.delay(50L)
        }
    }
}

@Composable
private fun SeekThumb(
    viewModel: MainViewModel,
    seekState: SeekUiState,
    durationMs: Long,
) {
    val playerPositionMs by viewModel.positionMs.collectAsStateWithLifecycle()
    val seekStatus by viewModel.seekStatus.collectAsStateWithLifecycle()
    val shownMs = seekState.displayedPositionMs(
        playerPositionMs,
        SystemClock.elapsedRealtime(),
        seekAcked = seekStatus.acked,
        playerReady = seekStatus.ready,
        buffering = seekStatus.buffering,
    )
    val thumb = remember { Animatable(0f) }
    LaunchedEffect(shownMs, seekState.dragging, durationMs) {
        val target = if (durationMs <= 0L) 0f else (shownMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        if (seekState.dragging) thumb.snapTo(target)
        else thumb.animateTo(target, tween(durationMillis = 180))
    }
    val fraction = thumb.value
    val thumbRadius = if (seekState.dragging) 10.dp else 7.dp
    Canvas(Modifier.fillMaxWidth().height(48.dp)) {
        val cy = size.height / 2f
        val trackHeight = 4.dp.toPx()
        drawLine(
            color = Color.White.copy(alpha = 0.28f),
            start = Offset(0f, cy),
            end = Offset(size.width, cy),
            strokeWidth = trackHeight,
        )
        drawLine(
            color = Color.White,
            start = Offset(0f, cy),
            end = Offset(size.width * fraction, cy),
            strokeWidth = trackHeight,
        )
        drawCircle(
            color = Color.White,
            radius = thumbRadius.toPx(),
            center = Offset(size.width * fraction, cy),
        )
    }
}

@Composable
private fun SeekTimeLabel(
    viewModel: MainViewModel,
    seekState: SeekUiState,
    enabled: Boolean,
    onOpen: (Long) -> Unit,
) {
    val playerPositionMs by viewModel.positionMs.collectAsStateWithLifecycle()
    val seekStatus by viewModel.seekStatus.collectAsStateWithLifecycle()
    val shownMs = seekState.displayedPositionMs(
        playerPositionMs,
        SystemClock.elapsedRealtime(),
        seekAcked = seekStatus.acked,
        playerReady = seekStatus.ready,
        buffering = seekStatus.buffering,
    )
    Text(
        formatDuration(shownMs),
        color = Color.White.copy(alpha = 0.8f),
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier
            .clickable(enabled = enabled) { onOpen(shownMs) }
            .padding(horizontal = 4.dp, vertical = 6.dp),
    )
}
