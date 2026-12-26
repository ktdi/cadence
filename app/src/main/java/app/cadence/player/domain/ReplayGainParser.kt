package app.cadence.player.domain

object ReplayGainParser {
    private val gainRegex = Regex("""([+-]?\d+(?:\.\d+)?)\s*dB""", RegexOption.IGNORE_CASE)
    private val peakRegex = Regex("""(\d+(?:\.\d+)?)""")

    fun parse(tags: Map<String, String>): ReplayGainInfo {
        val normalized = tags.mapKeys { it.key.trim().uppercase().replace(' ', '_') }
        return ReplayGainInfo(
            trackGainDb = parseGain(normalized["REPLAYGAIN_TRACK_GAIN"] ?: normalized["REPLAYGAIN_TRACK_GAIN_DB"]),
            albumGainDb = parseGain(normalized["REPLAYGAIN_ALBUM_GAIN"] ?: normalized["REPLAYGAIN_ALBUM_GAIN_DB"]),
            trackPeak = parsePeak(normalized["REPLAYGAIN_TRACK_PEAK"]),
            albumPeak = parsePeak(normalized["REPLAYGAIN_ALBUM_PEAK"]),
        )
    }

    fun parseFromText(raw: String): ReplayGainInfo {
        val map = mutableMapOf<String, String>()
        raw.lineSequence().forEach { line ->
            val idx = line.indexOf('=')
            if (idx > 0) {
                map[line.substring(0, idx).trim()] = line.substring(idx + 1).trim()
            } else {
                val colon = line.indexOf(':')
                if (colon > 0) map[line.substring(0, colon).trim()] = line.substring(colon + 1).trim()
            }
        }
        return parse(map)
    }

    /**
     * Convert ReplayGain into a linear volume multiplier in 0..1, honouring peak to avoid clipping.
     */
    fun volumeMultiplier(
        info: ReplayGainInfo,
        useAlbumGain: Boolean,
        preampDb: Float = 0f,
        preventClip: Boolean = true,
    ): Float {
        val gain = when {
            useAlbumGain && info.albumGainDb != null -> info.albumGainDb
            info.trackGainDb != null -> info.trackGainDb
            info.albumGainDb != null -> info.albumGainDb
            else -> return 1f
        } ?: return 1f
        var linear = dbToLinear(gain + preampDb)
        if (preventClip) {
            val peak = when {
                useAlbumGain && info.albumPeak != null -> info.albumPeak
                info.trackPeak != null -> info.trackPeak
                else -> info.albumPeak
            }
            if (peak != null && peak > 0f && linear * peak > 1f) {
                linear = 1f / peak
            }
        }
        return linear.coerceIn(0f, 1f)
    }

    fun dbToLinear(db: Float): Float = Math.pow(10.0, (db / 20.0)).toFloat()

    private fun parseGain(value: String?): Float? {
        if (value.isNullOrBlank()) return null
        gainRegex.find(value)?.groupValues?.getOrNull(1)?.toFloatOrNull()?.let { return it }
        return value.trim().removeSuffix("dB").trim().toFloatOrNull()
    }

    private fun parsePeak(value: String?): Float? {
        if (value.isNullOrBlank()) return null
        return peakRegex.find(value)?.groupValues?.getOrNull(1)?.toFloatOrNull()
    }
}
