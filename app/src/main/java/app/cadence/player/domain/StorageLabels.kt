package app.cadence.player.domain

/**
 * User-facing storage names. Canonical filesystem paths stay unchanged for
 * scanning, grouping, and playback; this only maps those paths to labels.
 */
data class StorageVolumeLabel(
    val rootPath: String,
    val label: String,
    val removable: Boolean = false,
    val aliases: List<String> = emptyList(),
)

data class FolderBreadcrumb(
    val path: String,
    val label: String,
)

object StorageLabels {
    private val fatUuid = Regex("^[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}$")
    private val primaryRoots = setOf(
        "/storage/emulated/0",
        "/storage/self/primary",
        "/sdcard",
        "/mnt/sdcard",
        "/storage/sdcard0",
    )

    fun volumeRoot(path: String?): String? {
        val normalized = FolderPaths.normalize(path)
        if (normalized.isEmpty() || !normalized.startsWith("/")) return null
        val parts = normalized.split('/').filter { it.isNotBlank() }
        if (parts.isEmpty()) return null
        return when {
            parts[0] == "sdcard" -> "/sdcard"
            parts.size >= 2 && parts[0] == "mnt" && parts[1] == "sdcard" -> "/mnt/sdcard"
            parts.size >= 3 && parts[0] == "mnt" && parts[1] == "media_rw" -> "/mnt/media_rw/${parts[2]}"
            parts.size >= 3 && parts[0] == "storage" && parts[1] == "emulated" && parts[2].all(Char::isDigit) ->
                "/storage/emulated/${parts[2]}"
            parts.size >= 3 && parts[0] == "storage" && parts[1] == "self" -> "/storage/self/${parts[2]}"
            parts.size >= 2 && parts[0] == "storage" && parts[1] !in setOf("emulated", "self") ->
                "/storage/${parts[1]}"
            else -> null
        }
    }

    fun primaryAliases(primaryPath: String?): List<String> {
        val normalized = FolderPaths.normalize(primaryPath)
        return (primaryRoots + normalized).filter { it.isNotBlank() }.distinct()
    }

    fun isPrimaryRoot(root: String?): Boolean {
        val normalized = FolderPaths.normalize(root)
        if (normalized in primaryRoots) return true
        val parts = normalized.split('/').filter { it.isNotBlank() }
        return parts.size == 3 && parts[0] == "storage" && parts[1] == "emulated" && parts[2] == "0"
    }

    fun isRemovableRoot(root: String?): Boolean {
        val normalized = FolderPaths.normalize(root)
        if (normalized.isEmpty() || isPrimaryRoot(normalized)) return false
        return volumeRoot(normalized) == normalized
    }

    fun inferFromPaths(paths: Collection<String>): List<StorageVolumeLabel> {
        val roots = paths.mapNotNull { volumeRoot(it) }.distinct()
        return disambiguate(
            roots.map { root ->
                if (isPrimaryRoot(root)) {
                    StorageVolumeLabel(rootPath = root, label = "Phone", removable = false)
                } else {
                    StorageVolumeLabel(rootPath = root, label = "SD card", removable = true)
                }
            },
        )
    }

    fun merge(
        known: List<StorageVolumeLabel>,
        discoveredPaths: Collection<String>,
    ): List<StorageVolumeLabel> {
        val inferred = inferFromPaths(discoveredPaths)
        if (known.isEmpty()) return inferred
        val merged = known.toMutableList()
        inferred.forEach { discovered ->
            val alreadyKnown = merged.any { volume -> matches(volume, discovered.rootPath) }
            if (!alreadyKnown) merged += discovered
        }
        return disambiguate(merged)
    }

    fun disambiguate(volumes: List<StorageVolumeLabel>): List<StorageVolumeLabel> {
        val used = mutableMapOf<String, Int>()
        return volumes.map { volume ->
            val base = volume.label.ifBlank { if (volume.removable) "SD card" else "Phone" }
            val count = used.getOrDefault(base, 0) + 1
            used[base] = count
            if (count == 1) volume.copy(label = base) else volume.copy(label = "$base $count")
        }
    }

    fun labelForPath(path: String?, volumes: List<StorageVolumeLabel>): String? {
        val root = volumeRoot(path) ?: return null
        val match = volumes.firstOrNull { matches(it, root) }
        if (match != null) return match.label
        return if (isPrimaryRoot(root)) "Phone" else "SD card"
    }

    fun displayName(
        path: String?,
        fallbackName: String,
        volumes: List<StorageVolumeLabel>,
    ): String {
        val normalized = FolderPaths.normalize(path)
        val root = volumeRoot(normalized)
        if (root != null && normalized == root) {
            return labelForPath(root, volumes) ?: fallbackName
        }
        return fallbackName.ifBlank { FolderPaths.name(normalized) }.ifBlank { "Music" }
    }

    fun displayPath(path: String?, volumes: List<StorageVolumeLabel>): String {
        val normalized = FolderPaths.normalize(path)
        if (normalized.isEmpty()) return "Music"
        val root = volumeRoot(normalized) ?: return normalized
        val label = labelForPath(root, volumes) ?: return normalized
        val remainder = normalized.removePrefix(root).trim('/')
        return if (remainder.isBlank()) label else "$label/$remainder"
    }

    fun breadcrumbs(path: String?, volumes: List<StorageVolumeLabel>): List<FolderBreadcrumb> {
        val normalized = FolderPaths.normalize(path)
        if (normalized.isEmpty()) return emptyList()
        val root = volumeRoot(normalized)
        if (root == null) {
            return FolderPaths.breadcrumbPaths(normalized).map { crumb ->
                FolderBreadcrumb(crumb, FolderPaths.name(crumb))
            }
        }
        val crumbs = ArrayList<FolderBreadcrumb>()
        crumbs += FolderBreadcrumb(root, labelForPath(root, volumes) ?: "Phone")
        val remainder = normalized.removePrefix(root).trim('/')
        if (remainder.isNotBlank()) {
            var built = root
            remainder.split('/').filter { it.isNotBlank() }.forEach { part ->
                built = "$built/$part"
                crumbs += FolderBreadcrumb(built, part)
            }
        }
        return crumbs
    }

    fun browseParent(path: String?): String {
        val normalized = FolderPaths.normalize(path)
        if (normalized.isEmpty()) return ""
        val root = volumeRoot(normalized)
        if (root != null && normalized == root) return ""
        return FolderPaths.parent(normalized)
    }

    fun treeSegments(folderPath: String): List<Pair<String, String>> {
        val folder = FolderPaths.normalize(folderPath)
        if (folder.isEmpty()) return emptyList()
        val root = volumeRoot(folder)
        if (root == null) {
            val absolute = folder.startsWith("/")
            val parts = folder.split('/').filter { it.isNotBlank() }
            var built = ""
            return parts.map { part ->
                built = FolderPaths.treePath(built, part, absolute)
                built to part
            }
        }
        val segments = ArrayList<Pair<String, String>>()
        segments += root to FolderPaths.name(root)
        val remainder = folder.removePrefix(root).trim('/')
        if (remainder.isNotBlank()) {
            var built = root
            remainder.split('/').filter { it.isNotBlank() }.forEach { part ->
                built = "$built/$part"
                segments += built to part
            }
        }
        return segments
    }

    private fun matches(volume: StorageVolumeLabel, root: String): Boolean {
        val normalized = FolderPaths.normalize(root)
        if (FolderPaths.normalize(volume.rootPath) == normalized) return true
        if (volume.aliases.any { FolderPaths.normalize(it) == normalized }) return true
        return isPrimaryRoot(volume.rootPath) && isPrimaryRoot(normalized)
    }
}
