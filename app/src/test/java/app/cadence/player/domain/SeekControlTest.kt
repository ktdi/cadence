package app.cadence.player.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SeekControlTest {
    @Test
    fun parsesHourAndMinuteTimes() {
        assertThat(SeekTime.parse("1:02:03")).isEqualTo(3_723_000L)
        assertThat(SeekTime.parse("12:34")).isEqualTo(754_000L)
        assertThat(SeekTime.parse("0:05")).isEqualTo(5_000L)
        assertThat(SeekTime.parse("1:60:00")).isNull()
        assertThat(SeekTime.parse("abc")).isNull()
        assertThat(SeekTime.parse("")).isNull()
    }

    @Test
    fun dragIgnoresPlayerPositionAndHoldsTargetUntilSettled() {
        var state = SeekUiState.startDrag(10_000L)
        state = SeekUiState.dragBy(state, deltaXPx = 50f, widthPx = 100f, durationMs = 100_000L, verticalDistanceDp = 0f)
        assertThat(state.dragPositionMs).isEqualTo(60_000L)
        assertThat(state.displayedPositionMs(playerPositionMs = 12_000L, nowElapsedMs = 0L)).isEqualTo(60_000L)

        state = SeekUiState.release(state, nowElapsedMs = 1_000L)
        assertThat(state.displayedPositionMs(playerPositionMs = 12_000L, nowElapsedMs = 1_200L)).isEqualTo(60_000L)
        // A masked controller position equal to the target is not a settle by itself.
        assertThat(
            state.displayedPositionMs(
                playerPositionMs = 60_200L,
                nowElapsedMs = 1_300L,
                seekAcked = false,
                playerReady = true,
            ),
        ).isEqualTo(60_000L)
        assertThat(
            state.displayedPositionMs(
                playerPositionMs = 60_200L,
                nowElapsedMs = 1_400L,
                seekAcked = true,
                playerReady = true,
            ),
        ).isEqualTo(60_200L)
        assertThat(state.displayedPositionMs(playerPositionMs = 12_000L, nowElapsedMs = 9_100L)).isEqualTo(12_000L)
    }

    @Test
    fun fineScrubScalesLaterMovementWithoutJumping() {
        var state = SeekUiState.startDrag(20_000L)
        state = SeekUiState.dragBy(state, deltaXPx = 10f, widthPx = 100f, durationMs = 100_000L, verticalDistanceDp = 0f)
        val afterNormal = state.dragPositionMs
        state = SeekUiState.dragBy(state, deltaXPx = 10f, widthPx = 100f, durationMs = 100_000L, verticalDistanceDp = 80f)
        assertThat(afterNormal).isEqualTo(30_000L)
        assertThat(state.scrubRate).isEqualTo(0.25f)
        assertThat(state.dragPositionMs).isEqualTo(32_500L)
    }

    @Test
    fun sliderStaysDraggableWhenPlayerDurationIsUnknownOrUnseekable() {
        assertThat(SeekDuration.resolve(playerDurationMs = 0L, mediaStoreDurationMs = 3_600_000L, indexDurationMs = 0L))
            .isEqualTo(3_600_000L)
        assertThat(SeekDuration.resolve(playerDurationMs = Long.MIN_VALUE, mediaStoreDurationMs = 0L, indexDurationMs = 7_200_000L))
            .isEqualTo(7_200_000L)
        assertThat(SeekDuration.resolve(playerDurationMs = 14_400_000L, mediaStoreDurationMs = 14_000_000L, indexDurationMs = 0L))
            .isEqualTo(14_400_000L)
        assertThat(SeekDuration.locked(currentLockMs = 14_000_000L, resolvedMs = 14_400_000L, dragging = true))
            .isEqualTo(14_000_000L)
        assertThat(SeekDuration.locked(currentLockMs = 14_000_000L, resolvedMs = 14_400_000L, dragging = false))
            .isEqualTo(14_400_000L)
        assertThat(SeekDuration.sliderEnabled(0L, 3_600_000L, 0L, seekable = false)).isTrue()
        assertThat(SeekDuration.sliderEnabled(0L, 0L, 0L, seekable = false)).isFalse()

        var state = SeekUiState.startDrag(0L)
        state = SeekUiState.dragBy(
            state,
            deltaXPx = 50f,
            widthPx = 100f,
            durationMs = SeekDuration.resolve(0L, 3_600_000L, 0L),
            verticalDistanceDp = 0f,
        )
        assertThat(state.dragPositionMs).isEqualTo(1_800_000L)

        state = SeekUiState.release(state, nowElapsedMs = 0L)
        assertThat(state.displayedPositionMs(playerPositionMs = 0L, nowElapsedMs = 500L)).isEqualTo(1_800_000L)
        val released = SeekUiState.clearHoldIfSettled(state, playerPositionMs = 0L, nowElapsedMs = 8_500L)
        assertThat(released.holdTargetMs).isNull()
        assertThat(released.displayedPositionMs(playerPositionMs = 0L, nowElapsedMs = 8_500L)).isEqualTo(0L)
    }

    @Test
    fun playbackTicksDoNotMoveTheThumbDuringDragOrBeforeTheSeekSettles() {
        var state = SeekUiState.startDrag(10_000L).copy(seekOriginMs = 8_000L)
        state = SeekUiState.dragBy(state, deltaXPx = 40f, widthPx = 100f, durationMs = 100_000L, verticalDistanceDp = 0f)
        assertThat(state.displayedPositionMs(playerPositionMs = 8_400L, nowElapsedMs = 100L)).isEqualTo(50_000L)

        state = SeekUiState.release(state, nowElapsedMs = 200L)
        assertThat(state.displayedPositionMs(playerPositionMs = 8_400L, nowElapsedMs = 400L)).isEqualTo(50_000L)
        assertThat(state.displayedPositionMs(playerPositionMs = 0L, nowElapsedMs = 500L)).isEqualTo(50_000L)
        assertThat(
            state.displayedPositionMs(
                playerPositionMs = 50_200L,
                nowElapsedMs = 700L,
                seekAcked = true,
                playerReady = true,
            ),
        ).isEqualTo(50_200L)
        val settled = SeekUiState.clearHoldIfSettled(
            state,
            playerPositionMs = 50_200L,
            nowElapsedMs = 700L,
            seekAcked = true,
            playerReady = true,
        )
        assertThat(settled.holdTargetMs).isNull()
        assertThat(state.displayedPositionMs(playerPositionMs = 8_900L, nowElapsedMs = 8_300L)).isEqualTo(8_900L)
    }

    @Test
    fun tapHoldsTargetThroughStalePlaybackTicks() {
        val state = SeekUiState.tap(positionMs = 40_000L, nowElapsedMs = 0L, originMs = 5_000L)
        assertThat(state.displayedPositionMs(playerPositionMs = 5_250L, nowElapsedMs = 250L)).isEqualTo(40_000L)
        assertThat(state.displayedPositionMs(playerPositionMs = 0L, nowElapsedMs = 400L)).isEqualTo(40_000L)
        assertThat(
            state.displayedPositionMs(
                playerPositionMs = 36_000L,
                nowElapsedMs = 800L,
                seekAcked = true,
                playerReady = true,
            ),
        ).isEqualTo(36_000L)
    }

    @Test
    fun bufferingKeepsTheThumbOnTheTargetPastTheNormalTimeout() {
        val state = SeekUiState.tap(positionMs = 3_600_000L, nowElapsedMs = 0L, originMs = 10_000L)
        assertThat(
            state.displayedPositionMs(
                playerPositionMs = 10_250L,
                nowElapsedMs = 9_000L,
                seekAcked = false,
                playerReady = false,
                buffering = true,
            ),
        ).isEqualTo(3_600_000L)
        assertThat(
            state.displayedPositionMs(
                playerPositionMs = 10_250L,
                nowElapsedMs = 15_100L,
                buffering = true,
            ),
        ).isEqualTo(10_250L)
    }

    @Test
    fun touchXMapsToTimeAcrossThePaddedTrack() {
        assertThat(SeekUiState.positionForX(0f, 200f, 10_000L)).isEqualTo(0L)
        assertThat(SeekUiState.positionForX(100f, 200f, 10_000L)).isEqualTo(5_000L)
        assertThat(SeekUiState.positionForX(200f, 200f, 10_000L)).isEqualTo(10_000L)
        assertThat(SeekUiState.positionForX(-12f, 200f, 10_000L)).isEqualTo(0L)
        assertThat(SeekUiState.positionForX(240f, 200f, 10_000L)).isEqualTo(10_000L)
    }

    @Test
    fun mp3IndexIsNotAppliedToOtherContainers() {
        assertThat(AudioFormat.isMp3("/sd/book.mp3", "content://media/1", "audio/mpeg")).isTrue()
        assertThat(AudioFormat.isMp3("/sd/book.m4b", "content://media/2", "audio/mp4")).isFalse()
        assertThat(AudioFormat.isMp3("/sd/book.m4b", "content://media/2", "audio/mpeg")).isFalse()
        assertThat(AudioFormat.isMp3("/sd/song.flac", "content://media/3", "audio/flac")).isFalse()
        assertThat(AudioFormat.isMp3("/sd/song.ogg", "content://media/4", "audio/ogg")).isFalse()
        assertThat(AudioFormat.isMp3("/sd/song.aac", "content://media/5", "audio/aac")).isFalse()
        assertThat(AudioFormat.isMp4Family("/sd/book.m4b", "content://media/2", "audio/mp4")).isTrue()
    }
}
