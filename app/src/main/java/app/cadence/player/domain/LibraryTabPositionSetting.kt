package app.cadence.player.domain

object LibraryTabPositionSetting {
    fun parse(raw: String?): LibraryTabPosition =
        raw?.let { runCatching { LibraryTabPosition.valueOf(it.trim().uppercase()) }.getOrNull() }
            ?: LibraryTabPosition.TOP

    fun restore(current: LibraryTabPosition, raw: String?, present: Boolean): LibraryTabPosition =
        if (present) parse(raw) else current
}
