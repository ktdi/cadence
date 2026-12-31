package app.cadence.player.playback

/**
 * Compact media-notification rules for 3- and 4-inch screens.
 * The collapsed notification keeps previous / play-pause / next only.
 */
object PlaybackNotificationPolicy {
    const val ARTWORK_PX = 256
    const val TITLE_MAX_CHARS = 42
    const val ARTIST_MAX_CHARS = 36
    val COMPACT_ACTIONS: List<String> = listOf("previous", "play_pause", "next")

    fun concise(text: String?, fallback: String, maxChars: Int): String {
        val value = text?.trim().orEmpty().ifBlank { fallback }
        if (value.length <= maxChars) return value
        return value.take((maxChars - 1).coerceAtLeast(1)).trimEnd() + "…"
    }

    fun title(raw: String?): String = concise(raw, "Cadence", TITLE_MAX_CHARS)

    fun artist(raw: String?): String = concise(raw, "Unknown artist", ARTIST_MAX_CHARS)

    fun artworkSizePx(requested: Int = ARTWORK_PX): Int = requested.coerceIn(96, ARTWORK_PX)
}
