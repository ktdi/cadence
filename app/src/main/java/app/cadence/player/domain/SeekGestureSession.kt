package app.cadence.player.domain

/**
 * Tracks one seek-bar pointer. A release seeks only when the same pointer
 * actually lifts. Cancellation, a restarted handler, or a repeated down
 * within the debounce window does not seek.
 */
class SeekGestureSession(
    private val debounceMs: Long = 100L,
    private val touchSlopPx: Float = 8f,
) {
    var activePointerId: Long? = null
        private set
    var dragging: Boolean = false
        private set
    var movedBeyondSlop: Boolean = false
        private set
    var lastTargetMs: Long = 0L
        private set
    var originMs: Long = 0L
        private set
    var downX: Float = 0f
        private set

    private var lastReleasePointerId: Long? = null
    private var lastReleaseAtMs: Long = Long.MIN_VALUE / 4

    fun onDown(
        pointerId: Long,
        xPx: Float,
        widthPx: Float,
        durationMs: Long,
        originMs: Long,
        nowMs: Long,
        changedToDown: Boolean,
        previouslyPressed: Boolean,
    ): Boolean {
        if (!changedToDown || previouslyPressed) return false
        if (activePointerId != null) return false
        if (pointerId == lastReleasePointerId && nowMs - lastReleaseAtMs < debounceMs) return false
        if (durationMs <= 0L || widthPx <= 0f) return false
        activePointerId = pointerId
        dragging = true
        movedBeyondSlop = false
        downX = xPx
        this.originMs = originMs
        lastTargetMs = SeekUiState.positionForX(xPx, widthPx, durationMs)
        return true
    }

    fun onMove(pointerId: Long, xPx: Float, widthPx: Float, durationMs: Long): Boolean {
        if (!dragging || pointerId != activePointerId) return false
        if (kotlin.math.abs(xPx - downX) > touchSlopPx) movedBeyondSlop = true
        lastTargetMs = SeekUiState.positionForX(xPx, widthPx, durationMs)
        return true
    }

    fun onUp(pointerId: Long, nowMs: Long, pressed: Boolean): Long? {
        if (!dragging || pointerId != activePointerId || pressed) return null
        val target = lastTargetMs
        lastReleasePointerId = pointerId
        lastReleaseAtMs = nowMs
        clearActive()
        return target
    }

    fun onCancel() {
        clearActive()
    }

    private fun clearActive() {
        activePointerId = null
        dragging = false
        movedBeyondSlop = false
    }
}
