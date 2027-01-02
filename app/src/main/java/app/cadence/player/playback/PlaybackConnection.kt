package app.cadence.player.playback

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import app.cadence.player.domain.PlaybackUiPolicy
import app.cadence.player.domain.Track
import com.google.common.util.concurrent.FutureCallback
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NowPlayingState(
    val trackId: Long? = null,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val speed: Float = 1f,
    val pitch: Float = 1f,
    val hasMedia: Boolean = false,
)

data class SeekStatus(
    val generation: Int = 0,
    val acked: Boolean = false,
    val playbackState: Int = Player.STATE_IDLE,
    val playWhenReady: Boolean = false,
    val buffering: Boolean = false,
    val ready: Boolean = false,
)

class PlaybackConnection(private val context: Context) {
    private var controller: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var pendingReloadPlay: Boolean? = null
    private val _state = MutableStateFlow(NowPlayingState())
    val state: StateFlow<NowPlayingState> = _state.asStateFlow()
    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()
    private val seekAck = SeekAckTracker()
    private val _seekStatus = MutableStateFlow(SeekStatus())
    val seekStatus: StateFlow<SeekStatus> = _seekStatus.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            publish(player)
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            seekAck.onPositionDiscontinuity(reason)
            publishSeekStatus()
            SeekLog.log(
                "discontinuity reason=$reason from=${oldPosition.positionMs} to=${newPosition.positionMs} acked=${seekAck.seekAcked}",
            )
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val player = controller ?: return
            seekAck.onPlaybackState(playbackState, player.playWhenReady)
            publishSeekStatus()
            SeekLog.log("state=$playbackState playWhenReady=${player.playWhenReady} pos=${player.currentPosition}")
        }
    }

    fun connect() {
        if (controller != null || controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        Futures.addCallback(
            future,
            object : FutureCallback<MediaController> {
                override fun onSuccess(result: MediaController) {
                    if (controllerFuture !== future) {
                        MediaController.releaseFuture(future)
                        return
                    }
                    controller = result
                    result.addListener(listener)
                    seekAck.onPlaybackState(result.playbackState, result.playWhenReady)
                    publish(result)
                    pendingReloadPlay?.let { play ->
                        pendingReloadPlay = null
                        reloadQueue(play)
                    }
                }

                override fun onFailure(t: Throwable) {
                    if (controllerFuture === future) {
                        controllerFuture = null
                    }
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    fun release() {
        controller?.removeListener(listener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controller = null
        controllerFuture = null
    }

    fun playPause() {
        val player = controller ?: return
        if (player.isPlaying) player.pause() else player.play()
    }

    fun play() = controller?.play()
    fun pause() = controller?.pause()
    fun next() = controller?.seekToNext()
    fun previous() {
        val player = controller ?: return
        if (player.currentPosition > 3000) {
            seekTo(0L, caller = "previous-restart")
        } else {
            SeekLog.log("seekToPrevious caller=previous")
            player.seekToPrevious()
        }
    }

    fun seekTo(positionMs: Long, caller: String = "ui") {
        val player = controller ?: return
        val generation = seekAck.onSeekRequested()
        seekAck.onPlaybackState(player.playbackState, player.playWhenReady)
        publishSeekStatus()
        SeekLog.log(
            "seekTo caller=$caller target=$positionMs gen=$generation from=${player.currentPosition} playWhenReady=${player.playWhenReady}",
        )
        SeekLog.beginPositionTrace()
        player.seekTo(positionMs)
    }
    fun seekToIndex(index: Int) {
        SeekLog.log("seekToIndex caller=seekToIndex index=$index")
        controller?.seekTo(index, 0L)
        controller?.play()
    }

    fun setShuffle(enabled: Boolean) {
        controller?.shuffleModeEnabled = enabled
    }

    fun setRepeat(mode: Int) {
        controller?.repeatMode = mode
    }

    fun send(action: String, extras: Bundle = Bundle.EMPTY) {
        controller?.sendCustomCommand(SessionCommand(action, Bundle.EMPTY), extras)
    }

    fun playTracks(ids: List<Long>, startIndex: Int = 0) {
        val extras = Bundle().apply {
            putLongArray("ids", ids.toLongArray())
            putInt("start", startIndex)
        }
        send(PlaybackService.ACTION_PLAY_TRACKS, extras)
    }

    fun reloadQueue(play: Boolean = true) {
        if (controller == null) {
            pendingReloadPlay = play
            connect()
            return
        }
        send(PlaybackService.ACTION_RELOAD_QUEUE, Bundle().apply { putBoolean("play", play) })
    }

    fun refreshPosition() {
        val player = controller ?: return
        val position = player.currentPosition.coerceAtLeast(0L)
        _positionMs.value = position
        seekAck.onPlaybackState(player.playbackState, player.playWhenReady)
        publishSeekStatus()
        SeekLog.tracePosition(position, player.playbackState, player.playWhenReady)
        val next = snapshot(player)
        val current = _state.value
        if (!PlaybackUiPolicy.isPositionOnlyChange(current, next) && current != next) {
            _state.value = next
        }
    }

    private fun publish(player: Player) {
        val next = snapshot(player)
        _positionMs.value = next.positionMs
        seekAck.onPlaybackState(player.playbackState, player.playWhenReady)
        publishSeekStatus()
        SeekLog.tracePosition(next.positionMs, player.playbackState, player.playWhenReady)
        val current = _state.value
        if (!PlaybackUiPolicy.isPositionOnlyChange(current, next) && current != next) {
            _state.value = next
        }
    }

    private fun publishSeekStatus() {
        _seekStatus.value = SeekStatus(
            generation = seekAck.generation,
            acked = seekAck.seekAcked,
            playbackState = seekAck.playbackState,
            playWhenReady = seekAck.playWhenReady,
            buffering = seekAck.buffering,
            ready = seekAck.playerReady,
        )
    }

    private fun snapshot(player: Player): NowPlayingState {
        val metadata: MediaMetadata = player.mediaMetadata
        return NowPlayingState(
            trackId = player.currentMediaItem?.mediaId?.toLongOrNull(),
            title = metadata.title?.toString().orEmpty(),
            artist = metadata.artist?.toString().orEmpty(),
            album = metadata.albumTitle?.toString().orEmpty(),
            isPlaying = player.isPlaying,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L,
            shuffle = player.shuffleModeEnabled,
            repeatMode = player.repeatMode,
            speed = player.playbackParameters.speed,
            pitch = player.playbackParameters.pitch,
            hasMedia = player.mediaItemCount > 0,
        )
    }
}

fun Track.displaySubtitle(): String = listOf(artist, album).filter { it.isNotBlank() }.joinToString(" · ")
