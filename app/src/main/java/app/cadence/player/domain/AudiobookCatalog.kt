package app.cadence.player.domain

data class Audiobook(
    val id: String,
    val title: String,
    val author: String,
    val chapters: List<Track>,
) {
    val chapterCount: Int get() = chapters.size
    val durationMs: Long get() = chapters.sumOf { it.durationMs }
    val cover: Track? get() = chapters.firstOrNull()
}

data class AudiobookProgress(
    val bookId: String,
    val trackId: Long,
    val positionMs: Long,
)

object AudiobookCatalog {
    const val QUEUE_NAME = "Audiobook"

    fun isAudiobookTrack(track: Track, folders: Set<String>, files: Set<String> = emptySet()): Boolean {
        if (fileKey(track) in files || track.id.toString() in files) return true
        if (folders.isEmpty()) return false
        val path = FolderPaths.normalize(track.folderPath)
        return folders.any { FolderPaths.isSameOrDescendant(it, path) }
    }

    fun insideChosenFolder(track: Track, folders: Set<String>): Boolean {
        if (folders.isEmpty()) return false
        val path = FolderPaths.normalize(track.folderPath)
        return folders.any { FolderPaths.isSameOrDescendant(it, path) }
    }

    fun fileKey(track: Track): String = track.path.ifBlank { track.id.toString() }

    fun musicTracks(
        tracks: List<Track>,
        folders: Set<String>,
        hide: Boolean,
        files: Set<String> = emptySet(),
    ): List<Track> {
        if (!hide || (folders.isEmpty() && files.isEmpty())) return tracks
        return tracks.filterNot { isAudiobookTrack(it, folders, files) }
    }

    fun books(tracks: List<Track>, folders: Set<String>, files: Set<String> = emptySet()): List<Audiobook> {
        if (folders.isEmpty() && files.isEmpty()) return emptyList()
        val roots = folders.map { FolderPaths.normalize(it) }.filter { it.isNotEmpty() }.distinct()
        val result = mutableListOf<Audiobook>()
        roots.forEach { root ->
            val inRoot = tracks.filter { FolderPaths.isSameOrDescendant(root, it.folderPath) }
            val childFolders = inRoot
                .mapNotNull { directChild(root, it.folderPath) }
                .distinct()
                .sortedWith { left, right -> naturalCompare(FolderPaths.name(left), FolderPaths.name(right)) }
            childFolders.forEach { child ->
                val chapters = sortChapters(inRoot.filter { FolderPaths.isSameOrDescendant(child, it.folderPath) })
                if (chapters.isNotEmpty()) {
                    result += book("folder:$child", FolderPaths.name(child), chapters)
                }
            }
            val loose = inRoot.filter { FolderPaths.normalize(it.folderPath) == root }
            val namedAlbums = loose.filter { it.album.isNotBlank() && !it.album.equals("Unknown album", ignoreCase = true) }
            namedAlbums.groupBy { it.album.trim().lowercase() }.toSortedMap().forEach { (_, group) ->
                val chapters = sortChapters(group)
                result += book("album:$root:${chapters.first().album.trim().lowercase()}", chapters.first().album, chapters)
            }
            loose.filter { it.album.isBlank() || it.album.equals("Unknown album", ignoreCase = true) }
                .sortedWith(chapterOrder)
                .forEach { track ->
                    result += book("file:${track.id}", track.title.ifBlank { track.path.substringAfterLast('/') }, listOf(track))
                }
        }
        tracks.filter { fileKey(it) in files || it.id.toString() in files }
            .filterNot { insideChosenFolder(it, folders) }
            .forEach { track ->
                val title = track.title.ifBlank { track.path.substringAfterLast('/') }
                result += book("file:${fileKey(track)}", title, listOf(track))
            }
        return result.sortedBy { it.title.lowercase() }
    }

    fun sortChapters(tracks: List<Track>): List<Track> = tracks.sortedWith(chapterOrder)

    fun resume(chapters: List<Track>, progress: AudiobookProgress?): Pair<Int, Long> {
        if (chapters.isEmpty()) return 0 to 0L
        if (progress == null) return 0 to 0L
        val index = chapters.indexOfFirst { it.id == progress.trackId }
        if (index < 0) return 0 to 0L
        val duration = chapters[index].durationMs.coerceAtLeast(0L)
        val position = progress.positionMs.coerceIn(0L, duration)
        return index to position
    }

    fun remainingMs(book: Audiobook, progress: AudiobookProgress?): Long {
        if (progress == null) return book.durationMs
        val index = book.chapters.indexOfFirst { it.id == progress.trackId }
        if (index < 0) return book.durationMs
        val currentLeft = (book.chapters[index].durationMs - progress.positionMs).coerceAtLeast(0L)
        val later = book.chapters.drop(index + 1).sumOf { it.durationMs }
        return currentLeft + later
    }

    fun remainingLabel(remainingMs: Long): String {
        val totalMinutes = (remainingMs / 60_000L).coerceAtLeast(0L)
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m left"
            hours > 0 -> "${hours}h left"
            else -> "${minutes}m left"
        }
    }

    private fun directChild(root: String, folderPath: String): String? {
        val folder = FolderPaths.normalize(folderPath)
        if (folder == root || !FolderPaths.isSameOrDescendant(root, folder)) return null
        val rest = folder.removePrefix(root).trim('/')
        val first = rest.substringBefore('/')
        if (first.isBlank()) return null
        return "$root/$first"
    }

    private fun book(id: String, title: String, chapters: List<Track>): Audiobook {
        val author = chapters.map { it.albumArtist.ifBlank { it.artist } }
            .filter { it.isNotBlank() && !it.equals("Unknown artist", ignoreCase = true) }
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
            .orEmpty()
        return Audiobook(id = id, title = title.ifBlank { "Audiobook" }, author = author, chapters = chapters)
    }

    private val chapterOrder = Comparator<Track> { left, right ->
        val disc = left.discNumber.compareTo(right.discNumber)
        if (disc != 0) return@Comparator disc
        val track = left.trackNumber.compareTo(right.trackNumber)
        if (track != 0 && left.trackNumber > 0 && right.trackNumber > 0) return@Comparator track
        naturalCompare(fileName(left), fileName(right))
    }

    private fun fileName(track: Track): String =
        track.path.substringAfterLast('/').ifBlank { track.title }

    fun naturalCompare(left: String, right: String): Int {
        val a = left.lowercase()
        val b = right.lowercase()
        var i = 0
        var j = 0
        while (i < a.length && j < b.length) {
            val aDigit = a[i].isDigit()
            val bDigit = b[j].isDigit()
            if (aDigit && bDigit) {
                val aStart = i
                val bStart = j
                while (i < a.length && a[i].isDigit()) i++
                while (j < b.length && b[j].isDigit()) j++
                val aNum = a.substring(aStart, i).trimStart('0').ifEmpty { "0" }
                val bNum = b.substring(bStart, j).trimStart('0').ifEmpty { "0" }
                if (aNum.length != bNum.length) return aNum.length - bNum.length
                val cmp = aNum.compareTo(bNum)
                if (cmp != 0) return cmp
            } else {
                val cmp = a[i].compareTo(b[j])
                if (cmp != 0) return cmp
                i++
                j++
            }
        }
        return (a.length - i) - (b.length - j)
    }
}
