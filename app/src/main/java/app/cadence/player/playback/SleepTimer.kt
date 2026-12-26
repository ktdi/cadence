package app.cadence.player.playback

import app.cadence.player.domain.SleepTimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class SleepTimer(
    private val scope: CoroutineScope,
    private val onFade: (Float) -> Unit,
    private val onExpire: () -> Unit,
) {
    private val _state = MutableStateFlow(SleepTimerState())
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()
    private var job: Job? = null

    fun startMinutes(minutes: Int, fadeOut: Boolean = true) {
        cancel(resetVolume = false)
        val total = minutes.coerceAtLeast(1) * 60_000L
        _state.value = SleepTimerState(active = true, remainingMs = total, fadeOut = fadeOut)
        job = scope.launch {
            var remaining = total
            while (isActive && remaining > 0) {
                delay(500)
                remaining -= 500
                _state.value = _state.value.copy(remainingMs = remaining.coerceAtLeast(0L))
                if (fadeOut && remaining <= 30_000L) {
                    onFade((remaining / 30_000f).coerceIn(0f, 1f))
                }
            }
            if (isActive) expire()
        }
    }

    fun startAfterTracks(count: Int, fadeOut: Boolean = true) {
        cancel(resetVolume = false)
        _state.value = SleepTimerState(active = true, tracksRemaining = count.coerceAtLeast(1), fadeOut = fadeOut)
    }

    fun startEndOfTrack(fadeOut: Boolean = true) {
        cancel(resetVolume = false)
        _state.value = SleepTimerState(active = true, endOfTrack = true, fadeOut = fadeOut)
    }

    fun onTrackEnded() {
        val current = _state.value
        if (!current.active) return
        if (current.endOfTrack) {
            expire()
            return
        }
        val left = current.tracksRemaining ?: return
        val next = left - 1
        if (next <= 0) expire() else _state.value = current.copy(tracksRemaining = next)
    }

    fun cancel(resetVolume: Boolean = true) {
        job?.cancel()
        job = null
        _state.value = SleepTimerState()
        if (resetVolume) onFade(1f)
    }

    private fun expire() {
        job?.cancel()
        job = null
        _state.value = SleepTimerState()
        onExpire()
        onFade(1f)
    }
}
