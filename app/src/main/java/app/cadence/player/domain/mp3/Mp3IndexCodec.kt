package app.cadence.player.domain.mp3

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream

object Mp3IndexCodec {
    const val MAGIC = 0x4D503349
    const val VERSION = 1
    const val HEADER_BYTES = 20

    fun encode(index: Mp3SeekIndex): ByteArray {
        val snapshot = index.points.toList()
        val out = ByteArrayOutputStream(HEADER_BYTES + snapshot.size * 16)
        DataOutputStream(out).use { data ->
            data.writeInt(MAGIC)
            data.writeInt(VERSION)
            data.writeLong(index.durationUs)
            data.writeInt(snapshot.size)
            snapshot.forEach { point ->
                data.writeLong(point.timeUs)
                data.writeLong(point.offset)
            }
        }
        return out.toByteArray()
    }

    fun decode(bytes: ByteArray, fileSize: Long = Long.MAX_VALUE): Mp3SeekIndex? {
        if (bytes.size < HEADER_BYTES) return null
        return try {
            DataInputStream(ByteArrayInputStream(bytes)).use { data ->
                if (data.readInt() != MAGIC || data.readInt() != VERSION) return null
                val durationUs = data.readLong()
                val count = data.readInt()
                if (count <= 0 || count > Mp3IndexScanner.MAX_POINTS) return null
                if (bytes.size < HEADER_BYTES + count * 16) return null
                val points = ArrayList<Mp3SeekPoint>(count)
                repeat(count) { points.add(Mp3SeekPoint(data.readLong(), data.readLong())) }
                Mp3SeekIndex(durationUs, points).sanitized(fileSize)
            }
        } catch (_: Exception) {
            null
        }
    }
}
