package app.cadence.player.domain

/**
 * Precomputed library groupings so Compose screens never regroup thousands of
 * tracks on the main thread during recomposition.
 *
 * Secondary tabs stay empty until [withTab] or [withAllTabs] runs, so the first
 * Songs frame is not blocked on indexing every grouping.
 */
data class LibraryIndex(
    val tracks: List<Track> = emptyList(),
    val musicTracks: List<Track> = tracks,
    val byId: Map<Long, Track> = emptyMap(),
    val albums: List<AlbumGroup> = emptyList(),
    val artists: List<ArtistGroup> = emptyList(),
    val albumArtists: List<ArtistGroup> = emptyList(),
    val genres: List<GenreGroup> = emptyList(),
    val folders: List<FolderGroup> = emptyList(),
    val folderTree: FolderNode = FolderNode(path = "", name = "Music", children = emptyList(), trackCount = 0),
    val indexedTabs: Set<LibraryTab> = emptySet(),
) {
    fun track(id: Long): Track? = byId[id]

    fun tracksByIds(ids: List<Long>): List<Track> = ids.mapNotNull { byId[it] }

    fun tracksInFolder(path: String): List<Track> {
        val folder = FolderPaths.normalize(path)
        val matches = if (folder.isEmpty()) tracks else tracks.filter { FolderPaths.isSameOrDescendant(folder, it.folderPath) }
        return matches.sortedWith(compareBy({ it.folderPath.lowercase() }, { it.discNumber }, { it.trackNumber }, { it.title.lowercase() }))
    }

    fun tracksDirectlyInFolder(path: String): List<Track> {
        val folder = FolderPaths.normalize(path)
        return tracks.filter { FolderPaths.normalize(it.folderPath) == folder }
            .sortedWith(compareBy({ it.discNumber }, { it.trackNumber }, { it.title.lowercase() }))
    }

    fun tracksForFolderPlayback(path: String, includeSubfolders: Boolean): List<Track> =
        if (includeSubfolders) tracksInFolder(path) else tracksDirectlyInFolder(path)

    fun tracksInAlbum(albumId: Long): List<Track> =
        musicTracks.filter { it.albumId == albumId }.sortedWith(compareBy({ it.discNumber }, { it.trackNumber }, { it.title.lowercase() }))

    fun tracksByArtist(name: String): List<Track> = musicTracks.filter { it.artist == name }

    fun tracksByAlbumArtist(name: String): List<Track> =
        musicTracks.filter { it.albumArtist.ifBlank { it.artist } == name }

    fun tracksByGenre(name: String): List<Track> =
        musicTracks.filter { it.genre.ifBlank { "Unknown genre" } == name }

    fun isIndexed(tab: LibraryTab): Boolean = tab in indexedTabs || tab == LibraryTab.SONGS || tab == LibraryTab.PLAYLISTS

    fun withTab(tab: LibraryTab, musicTracks: List<Track> = tracks): LibraryIndex {
        if (isIndexed(tab)) return this
        return when (tab) {
            LibraryTab.SONGS, LibraryTab.PLAYLISTS, LibraryTab.AUDIOBOOKS -> copy(indexedTabs = indexedTabs + tab)
            LibraryTab.ALBUMS -> copy(
                albums = LibraryOrganizer.albums(musicTracks),
                indexedTabs = indexedTabs + tab,
            )
            LibraryTab.ARTISTS -> copy(
                artists = LibraryOrganizer.artists(musicTracks),
                indexedTabs = indexedTabs + tab,
            )
            LibraryTab.ALBUM_ARTISTS -> copy(
                albumArtists = LibraryOrganizer.albumArtists(musicTracks),
                indexedTabs = indexedTabs + tab,
            )
            LibraryTab.GENRES -> copy(
                genres = LibraryOrganizer.genres(musicTracks),
                indexedTabs = indexedTabs + tab,
            )
            LibraryTab.FOLDERS -> copy(
                folders = LibraryOrganizer.folders(tracks),
                folderTree = LibraryOrganizer.folderTree(tracks),
                indexedTabs = indexedTabs + tab,
            )
        }
    }

    fun withAllTabs(): LibraryIndex =
        LibraryTab.DEFAULT_ORDER.fold(this) { index, tab -> index.withTab(tab, musicTracks) }

    companion object {
        val EMPTY = LibraryIndex(indexedTabs = setOf(LibraryTab.SONGS, LibraryTab.PLAYLISTS))

        fun skeleton(tracks: List<Track>, musicTracks: List<Track> = tracks): LibraryIndex = LibraryIndex(
            tracks = tracks,
            musicTracks = musicTracks,
            byId = tracks.associateBy { it.id },
            indexedTabs = setOf(LibraryTab.SONGS, LibraryTab.PLAYLISTS),
        )

        fun from(tracks: List<Track>): LibraryIndex = skeleton(tracks).withAllTabs()
    }
}
