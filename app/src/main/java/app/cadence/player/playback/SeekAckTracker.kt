package app.cadence.player.playback

import androidx.media3.common.Player

/**
 * Tracks whether the player has actually processed the seek we issued.
 * MediaController may report the seek target immediately, then fall back to the
 * pre-seek position until the file seek finishes. Position alone is not an ack.
 */
class SeekAckTracker {
    var generation: Int = 0
        private set
    var ackedGeneration: Int = 0
        private set
    var playbackState: Int = Player.STATE_IDLE
        private set
    var playWhenReady: Boolean = false
        private set
    private var pendingDiscontinuities: Int = 0

    val seekAcked: Boolean
        get() = generation > 0 && ackedGeneration == generation && pendingDiscontinuities == 0

    val playerReady: Boolean
        get() = playbackState == Player.STATE_READY

    val buffering: Boolean
        get() = playbackState == Player.STATE_BUFFERING

    fun onSeekRequested(): Int {
        generation += 1
        pendingDiscontinuities += 1
        ackedGeneration = 0
        return generation
    }

    fun onPositionDiscontinuity(reason: Int) {
        if (reason != Player.DISCONTINUITY_REASON_SEEK &&
            reason != Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT
        ) {
            return
        }
        if (pendingDiscontinuities > 0) pendingDiscontinuities -= 1
        if (pendingDiscontinuities == 0 && generation > 0) {
            ackedGeneration = generation
        }
    }

    fun onPlaybackState(state: Int, playWhenReady: Boolean) {
        playbackState = state
        this.playWhenReady = playWhenReady
    }
}
