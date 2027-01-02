package app.cadence.player.domain.mp3

data class Mp3FrameHeader(
    val version: MpegVersion,
    val bitrateKbps: Int,
    val sampleRateHz: Int,
    val padding: Boolean,
    val frameLength: Int,
    val samplesPerFrame: Int,
) {
    val durationUs: Long
        get() = samplesPerFrame * 1_000_000L / sampleRateHz

    companion object {
        fun parse(b0: Int, b1: Int, b2: Int, b3: Int): Mp3FrameHeader? {
            if (b0 != 0xFF || (b1 and 0xE0) != 0xE0) return null
            val versionBits = (b1 shr 3) and 0x03
            val layerBits = (b1 shr 1) and 0x03
            if (layerBits != 0x01) return null // Layer III only
            val version = when (versionBits) {
                0x03 -> MpegVersion.MPEG1
                0x02 -> MpegVersion.MPEG2
                0x00 -> MpegVersion.MPEG25
                else -> return null
            }
            val bitrateIndex = (b2 shr 4) and 0x0F
            val sampleRateIndex = (b2 shr 2) and 0x03
            if (bitrateIndex == 0 || bitrateIndex == 0x0F || sampleRateIndex == 0x03) return null
            val bitrate = version.layer3Bitrates[bitrateIndex]
            val sampleRate = version.sampleRates[sampleRateIndex]
            if (bitrate <= 0 || sampleRate <= 0) return null
            val padding = (b2 shr 1) and 0x01 == 1
            val samples = if (version == MpegVersion.MPEG1) 1152 else 576
            val coefficient = if (version == MpegVersion.MPEG1) 144 else 72
            val frameLength = (coefficient * bitrate * 1000) / sampleRate + if (padding) 1 else 0
            if (frameLength < 4) return null
            return Mp3FrameHeader(version, bitrate, sampleRate, padding, frameLength, samples)
        }

        fun parse(bytes: ByteArray, offset: Int = 0): Mp3FrameHeader? {
            if (offset + 4 > bytes.size) return null
            return parse(
                bytes[offset].toInt() and 0xFF,
                bytes[offset + 1].toInt() and 0xFF,
                bytes[offset + 2].toInt() and 0xFF,
                bytes[offset + 3].toInt() and 0xFF,
            )
        }
    }
}

enum class MpegVersion(
    val layer3Bitrates: IntArray,
    val sampleRates: IntArray,
) {
    MPEG1(
        intArrayOf(0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, 0),
        intArrayOf(44100, 48000, 32000),
    ),
    MPEG2(
        intArrayOf(0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160, 0),
        intArrayOf(22050, 24000, 16000),
    ),
    MPEG25(
        intArrayOf(0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160, 0),
        intArrayOf(11025, 12000, 8000),
    ),
}
