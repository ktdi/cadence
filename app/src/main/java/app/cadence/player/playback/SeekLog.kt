package app.cadence.player.playback

import android.os.SystemClock
import android.util.Log

/**
 * Ring buffer of seek diagnostics. Tag is CadenceSeek so a logcat capture and
 * Settings > About > Seek log show the same lines.
 */
object SeekLog {
    const val TAG = "CadenceSeek"
    private const val MAX_LINES = 240
    private const val TRACE_MS = 5_000L

    private val lines = ArrayDeque<String>()
    private var traceUntilElapsedMs = 0L

    @Synchronized
    fun log(message: String) {
        Log.i(TAG, message)
        lines.addLast("${SystemClock.elapsedRealtime()} $message")
        while (lines.size > MAX_LINES) lines.removeFirst()
    }

    fun beginPositionTrace() {
        traceUntilElapsedMs = SystemClock.elapsedRealtime() + TRACE_MS
    }

    fun tracePosition(positionMs: Long, playbackState: Int, playWhenReady: Boolean) {
        if (SystemClock.elapsedRealtime() > traceUntilElapsedMs) return
        log("position pos=$positionMs state=$playbackState playWhenReady=$playWhenReady")
    }

    @Synchronized
    fun dump(): String = if (lines.isEmpty()) "No seek events yet." else lines.joinToString("\n")
}
