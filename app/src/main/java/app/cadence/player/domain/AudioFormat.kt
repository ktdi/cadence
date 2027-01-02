package app.cadence.player.domain

/**
 * File-type checks used to keep the MP3 seek index off every other container
 * and to pick seek parameters for MP4-family audiobooks.
 */
object AudioFormat {
    private val notMp3Extensions = listOf(
        ".m4b", ".m4a", ".mp4", ".aac", ".flac", ".ogg", ".opus", ".wav", ".wma",
    )

    fun isMp3(path: String, uri: String, mimeType: String): Boolean {
        if (isDefinitelyNotMp3(path, uri, mimeType)) return false
        val mime = mimeType.lowercase()
        val file = path.lowercase()
        val link = uri.lowercase().substringBefore('?')
        return mime == "audio/mpeg" ||
            mime == "audio/mp3" ||
            mime.contains("mp3") ||
            file.endsWith(".mp3") ||
            link.endsWith(".mp3")
    }

    fun isMp4Family(path: String, uri: String, mimeType: String): Boolean {
        val mime = mimeType.lowercase()
        val file = path.lowercase()
        val link = uri.lowercase().substringBefore('?')
        val named = listOf(".m4b", ".m4a", ".mp4").any { file.endsWith(it) || link.endsWith(it) }
        return named || mime.contains("mp4") || mime.contains("m4a") || mime.contains("m4b")
    }

    private fun isDefinitelyNotMp3(path: String, uri: String, mimeType: String): Boolean {
        val mime = mimeType.lowercase()
        val file = path.lowercase()
        val link = uri.lowercase().substringBefore('?')
        if (notMp3Extensions.any { file.endsWith(it) || link.endsWith(it) }) return true
        return mime.contains("mp4") ||
            mime.contains("m4a") ||
            mime.contains("m4b") ||
            mime.contains("flac") ||
            mime.contains("ogg") ||
            mime.contains("opus") ||
            mime.contains("wav") ||
            (mime.contains("aac") && !mime.contains("mpeg"))
    }
}
