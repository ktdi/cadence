package app.cadence.player.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SeekGestureSessionTest {
    @Test
    fun releaseTargetEqualsTheLastValueUnderTheFinger() {
        val session = SeekGestureSession()
        assertThat(
            session.onDown(
                pointerId = 1L,
                xPx = 20f,
                widthPx = 100f,
                durationMs = 10_000L,
                originMs = 1_000L,
                nowMs = 0L,
                changedToDown = true,
                previouslyPressed = false,
            ),
        ).isTrue()
        session.onMove(1L, 70f, 100f, 10_000L)
        assertThat(session.lastTargetMs).isEqualTo(7_000L)
        assertThat(session.onUp(1L, nowMs = 40L, pressed = false)).isEqualTo(7_000L)
    }

    @Test
    fun cancellationDoesNotSeekAndARestartNeedsAFreshDown() {
        val session = SeekGestureSession()
        session.onDown(1L, 40f, 100f, 10_000L, originMs = 2_000L, nowMs = 0L, changedToDown = true, previouslyPressed = false)
        session.onMove(1L, 80f, 100f, 10_000L)
        session.onCancel()
        assertThat(session.dragging).isFalse()
        // Handler restarted while the same pointer is still down.
        assertThat(
            session.onDown(1L, 80f, 100f, 10_000L, originMs = 2_000L, nowMs = 10L, changedToDown = false, previouslyPressed = true),
        ).isFalse()
        assertThat(session.onUp(1L, nowMs = 20L, pressed = false)).isNull()
    }

    @Test
    fun releaseFollowedByImmediateRestartIsIgnored() {
        val session = SeekGestureSession()
        session.onDown(3L, 10f, 100f, 10_000L, originMs = 500L, nowMs = 1_000L, changedToDown = true, previouslyPressed = false)
        assertThat(session.onUp(3L, nowMs = 1_050L, pressed = false)).isEqualTo(1_000L)
        assertThat(
            session.onDown(3L, 12f, 100f, 10_000L, originMs = 500L, nowMs = 1_052L, changedToDown = true, previouslyPressed = false),
        ).isFalse()
        assertThat(
            session.onDown(3L, 12f, 100f, 10_000L, originMs = 9_000L, nowMs = 1_200L, changedToDown = true, previouslyPressed = false),
        ).isTrue()
        assertThat(session.originMs).isEqualTo(9_000L)
    }

    @Test
    fun staleOriginIsNotReusedAfterANewDown() {
        val session = SeekGestureSession()
        session.onDown(1L, 10f, 100f, 10_000L, originMs = 28_543_490L, nowMs = 0L, changedToDown = true, previouslyPressed = false)
        session.onUp(1L, nowMs = 30L, pressed = false)
        session.onDown(2L, 50f, 100f, 10_000L, originMs = 16_645_362L, nowMs = 200L, changedToDown = true, previouslyPressed = false)
        assertThat(session.originMs).isEqualTo(16_645_362L)
        assertThat(session.originMs).isNotEqualTo(28_543_490L)
    }
}
