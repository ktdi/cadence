package app.cadence.player.domain

/**
 * Canonical folder-path helpers shared by MediaStore scanning, library grouping,
 * and the Folders UI. Paths are slash-separated, have no trailing slash, and keep
 * a leading slash when the source path was absolute.
 */
object FolderPaths {
    fun normalize(path: String?): String {
        val raw = path?.trim().orEmpty().replace('\\', '/')
        if (raw.isEmpty()) return ""
        val absolute = raw.startsWith("/")
        val parts = raw.split('/').filter { it.isNotBlank() && it != "." }
        if (parts.isEmpty()) return if (absolute) "/" else ""
        val joined = parts.joinToString("/")
        return if (absolute) "/$joined" else joined
    }

    fun parent(path: String?): String {
        val normalized = normalize(path)
        if (normalized.isEmpty() || normalized == "/") return ""
        val index = normalized.lastIndexOf('/')
        return when {
            index < 0 -> ""
            index == 0 -> "/"
            else -> normalized.substring(0, index)
        }
    }

    fun name(path: String?): String {
        val normalized = normalize(path)
        if (normalized.isEmpty() || normalized == "/") return ""
        return normalized.substringAfterLast('/')
    }

    fun isSameOrDescendant(folder: String?, candidate: String?): Boolean {
        val root = normalize(folder)
        val path = normalize(candidate)
        if (root.isEmpty()) return true
        return path == root || path.startsWith("$root/")
    }

    fun fromMediaStore(
        dataPath: String?,
        relativePath: String? = null,
        volumeRoot: String? = null,
    ): String {
        val data = dataPath?.trim().orEmpty()
        if (data.isNotBlank()) return parent(data)
        val relative = normalize(relativePath)
        val root = normalize(volumeRoot)
        return when {
            relative.isBlank() -> root
            root.isBlank() -> relative
            relative.startsWith("/") -> relative
            else -> normalize("$root/$relative")
        }
    }

    fun filePath(
        dataPath: String?,
        relativePath: String? = null,
        displayName: String? = null,
        volumeRoot: String? = null,
    ): String {
        val data = dataPath?.trim().orEmpty()
        if (data.isNotBlank()) return data.replace('\\', '/')
        val folder = fromMediaStore(null, relativePath, volumeRoot)
        val name = displayName?.trim().orEmpty()
        return when {
            folder.isBlank() -> name
            name.isBlank() -> folder
            else -> "$folder/$name"
        }
    }

    fun treePath(parentPath: String, childName: String, absolute: Boolean): String {
        val parent = normalize(parentPath)
        val child = childName.trim().trim('/')
        if (child.isEmpty()) return parent
        return when {
            parent.isEmpty() && absolute -> "/$child"
            parent.isEmpty() -> child
            else -> "$parent/$child"
        }
    }

    fun breadcrumbPaths(path: String?): List<String> {
        val normalized = normalize(path)
        if (normalized.isEmpty()) return emptyList()
        val absolute = normalized.startsWith("/")
        val parts = normalized.split('/').filter { it.isNotBlank() }
        val crumbs = ArrayList<String>(parts.size)
        var built = ""
        parts.forEach { part ->
            built = treePath(built, part, absolute)
            crumbs += built
        }
        return crumbs
    }

    fun canonicalize(track: Track): Track {
        val folder = if (track.path.isNotBlank()) {
            parent(track.path)
        } else {
            normalize(track.folderPath)
        }
        val folderName = name(folder).ifBlank { track.folderName }.ifBlank { "Music" }
        return if (folder == track.folderPath && folderName == track.folderName) {
            track
        } else {
            track.copy(folderPath = folder, folderName = folderName)
        }
    }
}
