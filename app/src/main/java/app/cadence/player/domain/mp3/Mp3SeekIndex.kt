package app.cadence.player.domain.mp3

data class Mp3SeekPoint(
    val timeUs: Long,
    val offset: Long,
)

data class Mp3SeekIndex(
    val durationUs: Long,
    val points: List<Mp3SeekPoint>,
) {
    fun pointAtOrBefore(timeUs: Long): Mp3SeekPoint {
        if (points.isEmpty()) return Mp3SeekPoint(0L, 0L)
        var low = 0
        var high = points.lastIndex
        var best = points.first()
        while (low <= high) {
            val mid = (low + high) ushr 1
            val point = points[mid]
            if (point.timeUs <= timeUs) {
                best = point
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return best
    }

    fun sanitized(fileSize: Long): Mp3SeekIndex? {
        if (durationUs <= 0L || points.isEmpty() || fileSize <= 0L) return null
        val clean = ArrayList<Mp3SeekPoint>(points.size)
        var lastTime = -1L
        var lastOffset = -1L
        for (point in points) {
            if (point.timeUs < 0L || point.offset < 0L || point.offset >= fileSize) continue
            if (point.timeUs < lastTime || point.offset < lastOffset) continue
            if (point.timeUs == lastTime && point.offset == lastOffset) continue
            clean.add(point)
            lastTime = point.timeUs
            lastOffset = point.offset
        }
        if (clean.isEmpty()) return null
        val duration = durationUs.coerceAtLeast(clean.last().timeUs)
        return Mp3SeekIndex(duration, clean)
    }
}

interface Mp3ByteSource {
    val size: Long
    fun read(offset: Long, dest: ByteArray, length: Int): Int
}

object Mp3IndexScanner {
    const val POINT_INTERVAL_US = 500_000L
    const val MAX_POINTS = 200_000

    fun id3v2Size(header: ByteArray): Long? {
        if (header.size < 10) return null
        if (header[0] != 'I'.code.toByte() || header[1] != 'D'.code.toByte() || header[2] != '3'.code.toByte()) return null
        val size = ((header[6].toInt() and 0x7F) shl 21) or
            ((header[7].toInt() and 0x7F) shl 14) or
            ((header[8].toInt() and 0x7F) shl 7) or
            (header[9].toInt() and 0x7F)
        val footer = if ((header[5].toInt() and 0x10) != 0) 10 else 0
        return 10L + size + footer
    }

    fun scan(source: Mp3ByteSource): Mp3SeekIndex? {
        return try {
            scanOrNull(source)
        } catch (_: Exception) {
            null
        }
    }

    private fun scanOrNull(source: Mp3ByteSource): Mp3SeekIndex? {
        val size = source.size
        if (size < 4L || size == Long.MAX_VALUE) return null
        val header = ByteArray(10)
        var offset = 0L
        if (source.read(0, header, 10) == 10) {
            val tagSize = id3v2Size(header)
            if (tagSize != null && tagSize in 10 until size) offset = tagSize
        }
        val end = audioEnd(source, size)
        if (offset + 4 > end) return null
        val points = ArrayList<Mp3SeekPoint>()
        var timeUs = 0L
        var nextPointUs = 0L
        var frames = 0
        val scratch = ByteArray(4)
        while (offset + 4 <= end) {
            if (source.read(offset, scratch, 4) < 4) break
            val frame = Mp3FrameHeader.parse(scratch)
            val frameLength = frame?.frameLength?.toLong() ?: -1L
            if (frame == null || frame.sampleRateHz <= 0 || frameLength < 4L || offset + frameLength > end) {
                offset = resync(source, offset + 1, end) ?: break
                continue
            }
            if (timeUs >= nextPointUs && points.size < MAX_POINTS) {
                points.add(Mp3SeekPoint(timeUs, offset))
                nextPointUs = timeUs + POINT_INTERVAL_US
            }
            timeUs += frame.durationUs
            if (timeUs < 0L) break
            offset += frameLength
            frames += 1
        }
        if (frames == 0 || points.isEmpty()) return null
        if (points.first().timeUs != 0L) points.add(0, points.first().copy(timeUs = 0L))
        return Mp3SeekIndex(timeUs, points).sanitized(size)
    }

    private fun audioEnd(source: Mp3ByteSource, size: Long): Long {
        var end = size
        if (end >= 128) {
            val tag = ByteArray(3)
            if (source.read(end - 128, tag, 3) == 3 &&
                tag[0] == 'T'.code.toByte() && tag[1] == 'A'.code.toByte() && tag[2] == 'G'.code.toByte()
            ) {
                end -= 128
            }
        }
        if (end >= 32) {
            val ape = ByteArray(32)
            if (source.read(end - 32, ape, 32) == 32 && ape.copyOfRange(0, 8).decodeToString() == "APETAGEX") {
                val tagSize = (ape[12].toLong() and 0xFF) or
                    ((ape[13].toLong() and 0xFF) shl 8) or
                    ((ape[14].toLong() and 0xFF) shl 16) or
                    ((ape[15].toLong() and 0xFF) shl 24)
                val total = if (tagSize in 32 until end) tagSize else 32L
                end -= total
            }
        }
        return end.coerceAtLeast(0L)
    }

    private fun resync(source: Mp3ByteSource, start: Long, end: Long): Long? {
        val scratch = ByteArray(4)
        var offset = start
        val limit = minOf(end, start + 64 * 1024)
        while (offset + 4 <= limit) {
            if (source.read(offset, scratch, 4) < 4) return null
            val frame = Mp3FrameHeader.parse(scratch)
            if (frame != null && offset + frame.frameLength <= end) return offset
            offset += 1
        }
        return null
    }
}
