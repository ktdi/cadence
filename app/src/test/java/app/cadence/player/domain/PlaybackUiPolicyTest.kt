package app.cadence.player.domain

import app.cadence.player.playback.NowPlayingState
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PlaybackUiPolicyTest {
    @Test
    fun reloadsLyricsOnlyWhenTrackChanges() {
        assertThat(PlaybackUiPolicy.shouldReloadLyrics(null, 1L)).isTrue()
        assertThat(PlaybackUiPolicy.shouldReloadLyrics(1L, 1L)).isFalse()
        assertThat(PlaybackUiPolicy.shouldReloadLyrics(1L, 2L)).isTrue()
        assertThat(PlaybackUiPolicy.shouldReloadLyrics(1L, null)).isTrue()
    }

    @Test
    fun detectsPositionOnlyPlaybackTicks() {
        val previous = NowPlayingState(trackId = 9L, title = "Song", positionMs = 1_000L, isPlaying = true)
        val tick = previous.copy(positionMs = 1_400L)
        val paused = tick.copy(isPlaying = false)
        assertThat(PlaybackUiPolicy.isPositionOnlyChange(previous, tick)).isTrue()
        assertThat(PlaybackUiPolicy.isPositionOnlyChange(previous, paused)).isFalse()
        assertThat(PlaybackUiPolicy.isPositionOnlyChange(previous, previous)).isFalse()
    }

    @Test
    fun positionUpdatesDoNotChangeQueueTracks() {
        val engine = QueueEngine()
        engine.replaceActive(listOf(1L, 2L, 3L), startIndex = 1, positionMs = 0L)
        engine.setPosition(12_500L)
        assertThat(engine.active().trackIds).containsExactly(1L, 2L, 3L).inOrder()
        assertThat(engine.active().currentIndex).isEqualTo(1)
        assertThat(engine.active().positionMs).isEqualTo(12_500L)
    }
}
