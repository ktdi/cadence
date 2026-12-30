package app.cadence.player.domain

object LibraryOrganizer {
    fun albums(tracks: List<Track>): List<AlbumGroup> =
        tracks.groupBy { it.albumId to it.album.ifBlank { "Unknown album" } }
            .map { (key, items) ->
                AlbumGroup(
                    albumId = key.first,
                    name = key.second,
                    artist = items.first().albumArtist.ifBlank { items.first().artist }.ifBlank { "Unknown artist" },
                    year = items.maxOf { it.year },
                    trackCount = items.size,
                    durationMs = items.sumOf { it.durationMs },
                )
            }
            .sortedBy { it.name.lowercase() }

    fun artists(tracks: List<Track>): List<ArtistGroup> =
        tracks.groupBy { it.artist.ifBlank { "Unknown artist" } }
            .map { (name, items) ->
                ArtistGroup(
                    name = name,
                    trackCount = items.size,
                    albumCount = items.map { it.albumId }.toSet().size,
                )
            }
            .sortedBy { it.name.lowercase() }

    fun albumArtists(tracks: List<Track>): List<ArtistGroup> =
        tracks.groupBy { it.albumArtist.ifBlank { it.artist }.ifBlank { "Unknown artist" } }
            .map { (name, items) ->
                ArtistGroup(
                    name = name,
                    trackCount = items.size,
                    albumCount = items.map { it.albumId }.toSet().size,
                )
            }
            .sortedBy { it.name.lowercase() }

    fun genres(tracks: List<Track>): List<GenreGroup> =
        tracks.groupBy { it.genre.ifBlank { "Unknown genre" } }
            .map { (name, items) -> GenreGroup(name, items.size) }
            .sortedBy { it.name.lowercase() }

    fun folders(tracks: List<Track>): List<FolderGroup> =
        tracks.groupBy { FolderPaths.normalize(it.folderPath) }
            .map { (path, items) ->
                FolderGroup(
                    path = path,
                    name = FolderPaths.name(path).ifBlank { items.first().folderName }.ifBlank { "Music" },
                    trackCount = items.size,
                    parentPath = FolderPaths.parent(path),
                )
            }
            .sortedWith(compareBy({ it.name.lowercase() }, { it.path.lowercase() }))

    fun folderTree(tracks: List<Track>): FolderNode {
        data class MutableNode(
            val path: String,
            val name: String,
            val children: MutableMap<String, MutableNode> = linkedMapOf(),
            var trackCount: Int = 0,
        )

        val root = MutableNode(path = "", name = "Music")
        tracks.forEach { track ->
            val folder = FolderPaths.normalize(track.folderPath)
            val absolute = folder.startsWith("/")
            val parts = folder.split('/').filter { it.isNotBlank() }
            var node = root
            var built = ""
            parts.forEach { part ->
                built = FolderPaths.treePath(built, part, absolute)
                node = node.children.getOrPut(part) { MutableNode(built, part) }
            }
            node.trackCount += 1
        }

        fun freeze(node: MutableNode): FolderNode {
            val children = node.children.values.map { freeze(it) }.sortedBy { it.name.lowercase() }
            val total = node.trackCount + children.sumOf { it.trackCount }
            return FolderNode(node.path, node.name, children, total)
        }
        return freeze(root)
    }

    fun search(tracks: List<Track>, query: String): SearchResults {
        val q = query.trim()
        if (q.isEmpty()) return SearchResults()
        fun hit(value: String) = value.contains(q, ignoreCase = true)
        val songs = tracks.filter {
            hit(it.title) || hit(it.artist) || hit(it.album) || hit(it.albumArtist) ||
                hit(it.genre) || hit(it.folderName) || hit(it.composer)
        }
        return SearchResults(
            songs = songs,
            albums = albums(songs).filter { hit(it.name) || hit(it.artist) }.ifEmpty { albums(songs) },
            artists = artists(songs).filter { hit(it.name) }.ifEmpty { artists(songs) },
            folders = folders(songs).filter { hit(it.name) || hit(it.path) }.ifEmpty { folders(songs) },
            genres = genres(songs).filter { hit(it.name) }.ifEmpty { genres(songs) },
        )
    }

    fun applyFilters(tracks: List<Track>, filters: LibraryFilters): List<Track> {
        return tracks.filter { track ->
            if (track.durationMs < filters.minDurationMs) return@filter false
            val folder = FolderPaths.normalize(track.folderPath)
            if (filters.excludedFolders.any { excluded ->
                    val root = FolderPaths.normalize(excluded)
                    FolderPaths.isSameOrDescendant(root, folder) || track.path.startsWith(excluded)
                }
            ) {
                return@filter false
            }
            if (filters.includedFolders.isNotEmpty()) {
                filters.includedFolders.any { included ->
                    val root = FolderPaths.normalize(included)
                    FolderPaths.isSameOrDescendant(root, folder) || track.path.startsWith(included)
                }
            } else {
                true
            }
        }
    }
}
