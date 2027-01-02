package app.cadence.player.domain

/**
 * Pure seek-bar state so the thumb can follow the finger without fighting
 * the player ticker, then hold the release target until playback settles.
 */
data class SeekUiState(
    val dragging: Boolean = false,
    val dragPositionMs: Long = 0L,
    val holdTargetMs: Long? = null,
    val holdUntilElapsedMs: Long = 0L,
    val scrubRate: Float = 1f,
) {
    fun displayedPositionMs(playerPositionMs: Long, nowElapsedMs: Long): Long {
        if (dragging) return dragPositionMs
        val hold = holdTargetMs ?: return playerPositionMs
        if (nowElapsedMs >= holdUntilElapsedMs) return playerPositionMs
        if (kotlin.math.abs(playerPositionMs - hold) <= SETTLE_TOLERANCE_MS) return playerPositionMs
        return hold
    }

    fun isHolding(playerPositionMs: Long, nowElapsedMs: Long): Boolean {
        val hold = holdTargetMs ?: return false
        if (dragging) return false
        if (nowElapsedMs >= holdUntilElapsedMs) return false
        return kotlin.math.abs(playerPositionMs - hold) > SETTLE_TOLERANCE_MS
    }

    companion object {
        const val SETTLE_TOLERANCE_MS = 750L
        const val HOLD_TIMEOUT_MS = 1_000L
        const val FINE_SCRUB_LABEL = "Fine scrubbing"

        fun startDrag(positionMs: Long): SeekUiState = SeekUiState(
            dragging = true,
            dragPositionMs = positionMs.coerceAtLeast(0L),
            scrubRate = 1f,
        )

        fun scrubRateForVerticalDistance(distanceDp: Float): Float = when {
            distanceDp < 28f -> 1f
            distanceDp < 72f -> 0.5f
            distanceDp < 120f -> 0.25f
            else -> 0.1f
        }

        fun dragBy(
            state: SeekUiState,
            deltaXPx: Float,
            widthPx: Float,
            durationMs: Long,
            verticalDistanceDp: Float,
        ): SeekUiState {
            if (!state.dragging || widthPx <= 0f || durationMs <= 0L) return state
            val rate = scrubRateForVerticalDistance(verticalDistanceDp)
            val deltaMs = (deltaXPx / widthPx) * durationMs.toFloat() * rate
            val next = (state.dragPositionMs + deltaMs.toLong()).coerceIn(0L, durationMs)
            return state.copy(dragPositionMs = next, scrubRate = rate)
        }

        fun release(state: SeekUiState, nowElapsedMs: Long): SeekUiState = state.copy(
            dragging = false,
            holdTargetMs = state.dragPositionMs,
            holdUntilElapsedMs = nowElapsedMs + HOLD_TIMEOUT_MS,
            scrubRate = 1f,
        )

        fun tap(positionMs: Long, nowElapsedMs: Long): SeekUiState = SeekUiState(
            dragging = false,
            dragPositionMs = positionMs,
            holdTargetMs = positionMs,
            holdUntilElapsedMs = nowElapsedMs + HOLD_TIMEOUT_MS,
        )

        fun clearHoldIfSettled(state: SeekUiState, playerPositionMs: Long, nowElapsedMs: Long): SeekUiState {
            if (state.dragging || state.holdTargetMs == null) return state
            return if (state.isHolding(playerPositionMs, nowElapsedMs)) state
            else state.copy(holdTargetMs = null)
        }
    }
}

object SeekDuration {
    fun known(durationMs: Long): Boolean = durationMs > 0L && durationMs != Long.MAX_VALUE

    fun resolve(playerDurationMs: Long, mediaStoreDurationMs: Long, indexDurationMs: Long): Long {
        if (known(playerDurationMs)) return playerDurationMs
        if (known(indexDurationMs)) return indexDurationMs
        if (known(mediaStoreDurationMs)) return mediaStoreDurationMs
        return 0L
    }

    fun sliderEnabled(playerDurationMs: Long, mediaStoreDurationMs: Long, indexDurationMs: Long, seekable: Boolean): Boolean {
        // The bar stays usable whenever any duration source is known, even if the
        // player currently reports the item as unseekable.
        return resolve(playerDurationMs, mediaStoreDurationMs, indexDurationMs) > 0L || seekable
    }
}

object SeekTime {
    fun parse(raw: String): Long? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        val parts = text.split(':')
        if (parts.size !in 2..3) return null
        if (parts.any { it.isEmpty() || it.any { ch -> !ch.isDigit() } }) return null
        val numbers = parts.map { it.toLong() }
        val hours: Long
        val minutes: Long
        val seconds: Long
        if (numbers.size == 3) {
            hours = numbers[0]
            minutes = numbers[1]
            seconds = numbers[2]
        } else {
            hours = 0L
            minutes = numbers[0]
            seconds = numbers[1]
        }
        if (minutes > 59L || seconds > 59L) return null
        return ((hours * 3600L) + (minutes * 60L) + seconds) * 1000L
    }
}
