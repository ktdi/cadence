package app.cadence.player.playback

import android.os.SystemClock
import android.util.Log
import java.util.concurrent.ConcurrentLinkedDeque

/**
 * Ring buffer of seek diagnostics. Tag is CadenceSeek so a logcat capture and
 * Settings > About > Seek log show the same lines.
 */
object SeekLog {
    const val TAG = "CadenceSeek"
    private const val MAX_LINES = 240
    private const val TRACE_MS = 5_000L

    private val lines = ConcurrentLinkedDeque<String>()
    @Volatile private var traceUntilElapsedMs = 0L

    fun log(message: String) {
        Log.i(TAG, message)
        lines.addLast("${SystemClock.elapsedRealtime()} $message")
        while (lines.size > MAX_LINES) lines.pollFirst()
    }

    fun beginPositionTrace() {
        traceUntilElapsedMs = SystemClock.elapsedRealtime() + TRACE_MS
    }

    fun tracePosition(positionMs: Long, playbackState: Int, playWhenReady: Boolean) {
        if (SystemClock.elapsedRealtime() > traceUntilElapsedMs) return
        log("position pos=$positionMs state=$playbackState playWhenReady=$playWhenReady")
    }

    fun dump(): String {
        val snapshot = lines.toList()
        return if (snapshot.isEmpty()) "No seek events yet." else snapshot.joinToString("\n")
    }
}
