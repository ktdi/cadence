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
        assertThat(state.displayedPositionMs(playerPositionMs = 60_200L, nowElapsedMs = 1_300L)).isEqualTo(60_200L)
        assertThat(state.displayedPositionMs(playerPositionMs = 12_000L, nowElapsedMs = 2_100L)).isEqualTo(12_000L)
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
}
