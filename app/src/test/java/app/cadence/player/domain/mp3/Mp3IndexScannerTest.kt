package app.cadence.player.domain.mp3

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class Mp3IndexScannerTest {
    @Test
    fun parsesMpegLayer3HeadersIncludingPadding() {
        val mpeg1 = Mp3FrameHeader.parse(header(version = 0x03, bitrateIndex = 9, sampleRateIndex = 0, padding = false))
        assertThat(mpeg1).isNotNull()
        assertThat(mpeg1!!.version).isEqualTo(MpegVersion.MPEG1)
        assertThat(mpeg1.bitrateKbps).isEqualTo(128)
        assertThat(mpeg1.sampleRateHz).isEqualTo(44100)
        assertThat(mpeg1.frameLength).isEqualTo(417)
        assertThat(mpeg1.samplesPerFrame).isEqualTo(1152)

        val padded = Mp3FrameHeader.parse(header(version = 0x03, bitrateIndex = 9, sampleRateIndex = 0, padding = true))
        assertThat(padded!!.frameLength).isEqualTo(418)

        val mpeg2 = Mp3FrameHeader.parse(header(version = 0x02, bitrateIndex = 8, sampleRateIndex = 0, padding = false))
        assertThat(mpeg2!!.version).isEqualTo(MpegVersion.MPEG2)
        assertThat(mpeg2.samplesPerFrame).isEqualTo(576)
        assertThat(mpeg2.sampleRateHz).isEqualTo(22050)

        val mpeg25 = Mp3FrameHeader.parse(header(version = 0x00, bitrateIndex = 8, sampleRateIndex = 0, padding = false))
        assertThat(mpeg25!!.version).isEqualTo(MpegVersion.MPEG25)
        assertThat(mpeg25.sampleRateHz).isEqualTo(11025)
    }

    @Test
    fun skipsId3v2AndIndexesSyntheticVbrStream() {
        val id3 = ByteArray(10 + 32)
        id3[0] = 'I'.code.toByte()
        id3[1] = 'D'.code.toByte()
        id3[2] = '3'.code.toByte()
        id3[3] = 3
        id3[9] = 32
        assertThat(Mp3IndexScanner.id3v2Size(id3)).isEqualTo(42L)

        val frames = buildList {
            repeat(80) { index ->
                val bitrateIndex = if (index % 2 == 0) 9 else 11 // 128k / 192k
                add(frame(bitrateIndex))
            }
        }
        val audio = frames.fold(ByteArray(0)) { acc, bytes -> acc + bytes }
        val file = id3 + audio
        val index = Mp3IndexScanner.scan(ArraySource(file))
        assertThat(index).isNotNull()
        assertThat(index!!.points.first().offset).isEqualTo(42L)
        val mid = index.pointAtOrBefore(1_000_000L)
        assertThat(mid.timeUs).isAtMost(1_000_000L)
        assertThat(mid.offset).isGreaterThan(42L)
        assertThat(index.durationUs).isGreaterThan(1_500_000L)
        val expected = frames.sumOf { Mp3FrameHeader.parse(it)!!.durationUs }
        assertThat(index.durationUs).isEqualTo(expected)
    }

    private fun header(version: Int, bitrateIndex: Int, sampleRateIndex: Int, padding: Boolean): ByteArray {
        val b1 = 0xE0 or (version shl 3) or (0x01 shl 1) or 0x01
        val b2 = (bitrateIndex shl 4) or (sampleRateIndex shl 2) or (if (padding) 0x02 else 0x00)
        return byteArrayOf(0xFF.toByte(), b1.toByte(), b2.toByte(), 0x00)
    }

    private fun frame(bitrateIndex: Int): ByteArray {
        val header = header(version = 0x03, bitrateIndex = bitrateIndex, sampleRateIndex = 0, padding = false)
        val parsed = Mp3FrameHeader.parse(header)!!
        return header + ByteArray(parsed.frameLength - 4)
    }

    private class ArraySource(private val bytes: ByteArray) : Mp3ByteSource {
        override val size: Long = bytes.size.toLong()
        override fun read(offset: Long, dest: ByteArray, length: Int): Int {
            if (offset >= bytes.size) return -1
            val count = minOf(length, bytes.size - offset.toInt())
            System.arraycopy(bytes, offset.toInt(), dest, 0, count)
            return count
        }
    }
}
