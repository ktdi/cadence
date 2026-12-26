package app.cadence.player.playback

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import app.cadence.player.domain.Track
import com.google.common.util.concurrent.MoreExecutors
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

class PlaybackConnection(private val context: Context) {
    private var controller: MediaController? = null
    private val _state = MutableStateFlow(NowPlayingState())
    val state: StateFlow<NowPlayingState> = _state.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            publish(player)
        }
    }

    fun connect() {
        if (controller != null) return
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {
                val mediaController = future.get()
                controller = mediaController
                mediaController.addListener(listener)
                publish(mediaController)
            },
            MoreExecutors.directExecutor(),
        )
    }

    fun release() {
        controller?.removeListener(listener)
        controller?.release()
        controller = null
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
        if (player.currentPosition > 3000) player.seekTo(0) else player.seekToPrevious()
    }

    fun seekTo(positionMs: Long) = controller?.seekTo(positionMs)
    fun seekToIndex(index: Int) {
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
        send(PlaybackService.ACTION_RELOAD_QUEUE, Bundle().apply { putBoolean("play", play) })
    }

    fun refreshPosition() {
        controller?.let { publish(it) }
    }

    private fun publish(player: Player) {
        val metadata: MediaMetadata = player.mediaMetadata
        _state.value = NowPlayingState(
            trackId = player.currentMediaItem?.mediaId?.toLongOrNull(),
            title = metadata.title?.toString().orEmpty(),
            artist = metadata.artist?.toString().orEmpty(),
            album = metadata.albumTitle?.toString().orEmpty(),
            isPlaying = player.isPlaying,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = player.duration.coerceAtLeast(0L),
            shuffle = player.shuffleModeEnabled,
            repeatMode = player.repeatMode,
            speed = player.playbackParameters.speed,
            pitch = player.playbackParameters.pitch,
            hasMedia = player.mediaItemCount > 0,
        )
    }
}

fun Track.displaySubtitle(): String = listOf(artist, album).filter { it.isNotBlank() }.joinToString(" · ")
