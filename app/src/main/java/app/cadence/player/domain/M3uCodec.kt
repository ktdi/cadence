package app.cadence.player.domain

import java.io.File

object M3uCodec {
    fun parse(content: String, playlistDir: String? = null): List<M3uEntry> {
        val entries = mutableListOf<M3uEntry>()
        var pendingTitle: String? = null
        var pendingDuration: Int? = null
        content.lineSequence().forEach { raw ->
            val line = raw.trim().removePrefix("\uFEFF")
            if (line.isEmpty()) return@forEach
            if (line.startsWith("#EXTM3U", ignoreCase = true)) return@forEach
            if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                val payload = line.substringAfter(':')
                val durationPart = payload.substringBefore(',').trim()
                pendingDuration = durationPart.toDoubleOrNull()?.toInt()
                pendingTitle = payload.substringAfter(',', missingDelimiterValue = "").trim().ifBlank { null }
                return@forEach
            }
            if (line.startsWith("#")) return@forEach
            val resolved = resolvePath(line, playlistDir)
            entries += M3uEntry(path = resolved, title = pendingTitle, durationSec = pendingDuration)
            pendingTitle = null
            pendingDuration = null
        }
        return entries
    }

    fun export(tracks: List<Track>, relativeTo: String? = null): String {
        val builder = StringBuilder()
        builder.appendLine("#EXTM3U")
        tracks.forEach { track ->
            val seconds = (track.durationMs / 1000L).toInt()
            val label = listOf(track.artist, track.title).filter { it.isNotBlank() }.joinToString(" - ")
            builder.appendLine("#EXTINF:$seconds,$label")
            builder.appendLine(relativize(track.path.ifBlank { track.uri }, relativeTo))
        }
        return builder.toString()
    }

    fun matchTracks(entries: List<M3uEntry>, library: List<Track>): List<Track> {
        val byPath = library.associateBy { normalize(it.path) }
        val byName = library.groupBy { File(it.path).name.lowercase() }
        val byTitle = library.groupBy { it.title.lowercase() }
        return entries.mapNotNull { entry ->
            val normalized = normalize(entry.path)
            byPath[normalized]
                ?: byName[File(entry.path).name.lowercase()]?.firstOrNull()
                ?: entry.title?.let { title -> byTitle[title.lowercase()]?.firstOrNull() }
        }
    }

    private fun resolvePath(path: String, playlistDir: String?): String {
        val cleaned = path.removePrefix("file://")
        if (cleaned.startsWith("/") || cleaned.matches(Regex("^[A-Za-z]:[\\\\/].*"))) return cleaned
        if (playlistDir.isNullOrBlank()) return cleaned
        return File(playlistDir, cleaned).normalize().path
    }

    private fun relativize(path: String, relativeTo: String?): String {
        if (relativeTo.isNullOrBlank()) return path
        return try {
            File(relativeTo).toPath().relativize(File(path).toPath()).toString()
        } catch (_: Exception) {
            path
        }
    }

    private fun normalize(path: String): String = path.replace('\\', '/').trim().lowercase()
}
