package app.cadence.player.playback

import androidx.media3.common.Player
import app.cadence.player.domain.SeekUiState
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Drives the seek bar state machine against a fake player whose seek finishes
 * seconds later, the way a large M4B on slow storage behaves.
 */
class SeekPlaybackHarnessTest {
    @Test
    fun m4bSeekStaysOnTargetUntilDiscontinuityAndReadyThenShowsLandedPosition() {
        val player = FakeSeekPlayer(positionMs = 120_000L, durationMs = 14_400_000L)
        val tracker = SeekAckTracker()
        tracker.onPlaybackState(Player.STATE_READY, playWhenReady = true)

        var ui = SeekUiState.startDrag(120_000L)
        ui = SeekUiState.dragBy(ui, deltaXPx = 50f, widthPx = 100f, durationMs = player.durationMs, verticalDistanceDp = 0f)
        val target = ui.dragPositionMs
        assertThat(target).isEqualTo(7_320_000L)

        ui = SeekUiState.release(ui, nowElapsedMs = 0L)
        player.seekTo(target, completeAtMs = 4_500L, landOffsetMs = -4_000L)
        tracker.onSeekRequested()
        tracker.onPlaybackState(Player.STATE_BUFFERING, playWhenReady = true)

        // Controller masks the seek target immediately, then falls back to the stale position.
        assertShown(ui, player.maskedPositionMs, 200L, tracker, target)
        player.reportStale = true
        assertShown(ui, 0L, 400L, tracker, target)
        assertShown(ui, player.positionMs, 1_000L, tracker, target)
        assertShown(ui, player.positionMs + 250L, 3_500L, tracker, target)

        player.advance(4_500L, tracker)
        assertThat(player.seekCalls).isEqualTo(1)
        assertThat(player.playWhenReady).isTrue()
        assertThat(tracker.seekAcked).isTrue()
        assertThat(tracker.playerReady).isTrue()
        // Landed 4s away from the target because the MP4 seek snapped to a sync sample.
        assertThat(player.positionMs).isEqualTo(target - 4_000L)
        val shown = ui.displayedPositionMs(
            player.positionMs,
            nowElapsedMs = 4_600L,
            seekAcked = tracker.seekAcked,
            playerReady = tracker.playerReady,
            buffering = tracker.buffering,
        )
        assertThat(shown).isEqualTo(player.positionMs)
        val cleared = SeekUiState.clearHoldIfSettled(
            ui,
            player.positionMs,
            nowElapsedMs = 4_600L,
            seekAcked = tracker.seekAcked,
            playerReady = tracker.playerReady,
            buffering = tracker.buffering,
        )
        assertThat(cleared.holdTargetMs).isNull()
    }

    @Test
    fun secondSeekIsNotAckedByThePreviousDiscontinuity() {
        val tracker = SeekAckTracker()
        tracker.onPlaybackState(Player.STATE_READY, playWhenReady = true)
        tracker.onSeekRequested()
        tracker.onSeekRequested()
        tracker.onPositionDiscontinuity(Player.DISCONTINUITY_REASON_SEEK)
        assertThat(tracker.seekAcked).isFalse()
        tracker.onPositionDiscontinuity(Player.DISCONTINUITY_REASON_SEEK)
        assertThat(tracker.seekAcked).isTrue()
        assertThat(tracker.playWhenReady).isTrue()
    }

    @Test
    fun maskedTargetWithoutSeekAckDoesNotReleaseTheHold() {
        val tracker = SeekAckTracker()
        tracker.onSeekRequested()
        tracker.onPlaybackState(Player.STATE_READY, playWhenReady = true)
        val ui = SeekUiState.tap(positionMs = 90_000L, nowElapsedMs = 0L, originMs = 10_000L)
        val shown = ui.displayedPositionMs(
            playerPositionMs = 90_000L,
            nowElapsedMs = 300L,
            seekAcked = tracker.seekAcked,
            playerReady = tracker.playerReady,
        )
        assertThat(shown).isEqualTo(90_000L)
        assertThat(tracker.seekAcked).isFalse()
        val stillHolding = SeekUiState.clearHoldIfSettled(
            ui,
            playerPositionMs = 10_250L,
            nowElapsedMs = 600L,
            seekAcked = tracker.seekAcked,
            playerReady = true,
        )
        assertThat(stillHolding.holdTargetMs).isEqualTo(90_000L)
    }

    private fun assertShown(
        ui: SeekUiState,
        playerPositionMs: Long,
        now: Long,
        tracker: SeekAckTracker,
        target: Long,
    ) {
        val shown = ui.displayedPositionMs(
            playerPositionMs,
            now,
            seekAcked = tracker.seekAcked,
            playerReady = tracker.playerReady,
            buffering = tracker.buffering,
        )
        assertThat(shown).isEqualTo(target)
    }
}

private class FakeSeekPlayer(
    var positionMs: Long,
    val durationMs: Long,
) {
    var playWhenReady: Boolean = true
    var playbackState: Int = Player.STATE_READY
    var seekCalls: Int = 0
    var reportStale: Boolean = false
    var maskedPositionMs: Long = positionMs
        private set
    private var pendingTarget: Long? = null
    private var completeAtMs: Long = 0L
    private var landAtMs: Long = 0L

    fun seekTo(targetMs: Long, completeAtMs: Long, landOffsetMs: Long) {
        seekCalls += 1
        pendingTarget = targetMs
        this.completeAtMs = completeAtMs
        landAtMs = (targetMs + landOffsetMs).coerceAtLeast(0L)
        maskedPositionMs = targetMs
        playbackState = Player.STATE_BUFFERING
        // playWhenReady stays true across the seek.
    }

    fun advance(nowMs: Long, tracker: SeekAckTracker) {
        if (pendingTarget == null || nowMs < completeAtMs) return
        positionMs = landAtMs
        maskedPositionMs = landAtMs
        playbackState = Player.STATE_READY
        pendingTarget = null
        reportStale = false
        tracker.onPositionDiscontinuity(Player.DISCONTINUITY_REASON_SEEK)
        tracker.onPlaybackState(Player.STATE_READY, playWhenReady)
    }
}
