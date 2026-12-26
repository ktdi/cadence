package app.cadence.player.domain

object LrcParser {
    private val timeTag = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val offsetTag = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)
    private val metaTag = Regex("""\[(ar|ti|al|by|offset):([^]]*)]""", RegexOption.IGNORE_CASE)

    fun parse(content: String): LrcDocument {
        if (content.isBlank()) {
            return LrcDocument(lines = emptyList(), synced = false, raw = content)
        }
        var offset = 0L
        var title: String? = null
        var artist: String? = null
        var album: String? = null
        val lines = mutableListOf<LyricLine>()
        var sawTimestamp = false

        content.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach
            offsetTag.find(line)?.let {
                offset = it.groupValues[1].toLongOrNull() ?: offset
            }
            metaTag.findAll(line).forEach { match ->
                when (match.groupValues[1].lowercase()) {
                    "ti" -> title = match.groupValues[2].trim()
                    "ar" -> artist = match.groupValues[2].trim()
                    "al" -> album = match.groupValues[2].trim()
                }
            }
            val stamps = timeTag.findAll(line).toList()
            if (stamps.isEmpty()) return@forEach
            sawTimestamp = true
            val text = timeTag.replace(line, "").trim()
            stamps.forEach { stamp ->
                lines += LyricLine(timeMs = stampToMs(stamp), text = text)
            }
        }

        if (!sawTimestamp) {
            val unsynced = content.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !metaTag.matches(it) }
                .mapIndexed { index, text -> LyricLine(timeMs = index * 0L, text = text) }
                .toList()
            return LrcDocument(
                lines = unsynced,
                offsetMs = offset,
                title = title,
                artist = artist,
                album = album,
                synced = false,
                raw = content,
            )
        }

        return LrcDocument(
            lines = lines.sortedBy { it.timeMs },
            offsetMs = offset,
            title = title,
            artist = artist,
            album = album,
            synced = true,
            raw = content,
        )
    }

    fun serialize(document: LrcDocument): String {
        val builder = StringBuilder()
        document.title?.let { builder.appendLine("[ti:$it]") }
        document.artist?.let { builder.appendLine("[ar:$it]") }
        document.album?.let { builder.appendLine("[al:$it]") }
        if (document.offsetMs != 0L) builder.appendLine("[offset:${document.offsetMs}]")
        document.lines.forEach { line ->
            if (document.synced) {
                builder.appendLine("${formatTimestamp(line.timeMs)}${line.text}")
            } else {
                builder.appendLine(line.text)
            }
        }
        return builder.toString().trimEnd() + "\n"
    }

    fun formatTimestamp(timeMs: Long): String {
        val clamped = timeMs.coerceAtLeast(0L)
        val minutes = clamped / 60_000
        val seconds = (clamped % 60_000) / 1000
        val centis = (clamped % 1000) / 10
        return "[%02d:%02d.%02d]".format(minutes, seconds, centis)
    }

    private fun stampToMs(match: MatchResult): Long {
        val minutes = match.groupValues[1].toLong()
        val seconds = match.groupValues[2].toLong()
        val fraction = match.groupValues[3]
        val millis = when (fraction.length) {
            0 -> 0L
            1 -> fraction.toLong() * 100
            2 -> fraction.toLong() * 10
            else -> fraction.take(3).toLong()
        }
        return minutes * 60_000 + seconds * 1000 + millis
    }
}

object LrcSynchronizer {
    fun activeIndex(document: LrcDocument, positionMs: Long, userOffsetMs: Long = 0L): Int {
        if (!document.synced || document.lines.isEmpty()) return -1
        val t = positionMs + document.offsetMs + userOffsetMs
        var index = -1
        document.lines.forEachIndexed { i, line ->
            if (line.timeMs <= t) index = i else return index
        }
        return index
    }

    fun seekPositionForLine(document: LrcDocument, index: Int, userOffsetMs: Long = 0L): Long {
        val line = document.lines.getOrNull(index) ?: return 0L
        return (line.timeMs - document.offsetMs - userOffsetMs).coerceAtLeast(0L)
    }
}
