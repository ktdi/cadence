package app.cadence.player.domain

import app.cadence.player.playback.NowPlayingState

/**
 * Pure helpers that keep high-frequency playback ticks from triggering expensive
 * work on the main thread.
 */
object PlaybackUiPolicy {
    fun shouldReloadLyrics(previousTrackId: Long?, newTrackId: Long?): Boolean =
        previousTrackId != newTrackId

    fun isPositionOnlyChange(previous: NowPlayingState, next: NowPlayingState): Boolean =
        previous.copy(positionMs = 0L) == next.copy(positionMs = 0L) &&
            previous.positionMs != next.positionMs
}
