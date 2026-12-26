package app.cadence.player.domain

/**
 * Precomputed library groupings so Compose screens never regroup thousands of
 * tracks on the main thread during recomposition.
 */
data class LibraryIndex(
    val tracks: List<Track> = emptyList(),
    val byId: Map<Long, Track> = emptyMap(),
    val albums: List<AlbumGroup> = emptyList(),
    val artists: List<ArtistGroup> = emptyList(),
    val albumArtists: List<ArtistGroup> = emptyList(),
    val genres: List<GenreGroup> = emptyList(),
    val folders: List<FolderGroup> = emptyList(),
    val folderTree: FolderNode = FolderNode(path = "", name = "Music", children = emptyList(), trackCount = 0),
) {
    fun track(id: Long): Track? = byId[id]

    fun tracksByIds(ids: List<Long>): List<Track> = ids.mapNotNull { byId[it] }

    fun tracksInFolder(path: String): List<Track> =
        tracks.filter { it.folderPath == path || it.folderPath.startsWith("$path/") }

    fun tracksInAlbum(albumId: Long): List<Track> =
        tracks.filter { it.albumId == albumId }.sortedBy { it.trackNumber }

    fun tracksByArtist(name: String): List<Track> = tracks.filter { it.artist == name }

    fun tracksByAlbumArtist(name: String): List<Track> =
        tracks.filter { it.albumArtist.ifBlank { it.artist } == name }

    fun tracksByGenre(name: String): List<Track> =
        tracks.filter { it.genre.ifBlank { "Unknown genre" } == name }

    companion object {
        val EMPTY = LibraryIndex()

        fun from(tracks: List<Track>): LibraryIndex = LibraryIndex(
            tracks = tracks,
            byId = tracks.associateBy { it.id },
            albums = LibraryOrganizer.albums(tracks),
            artists = LibraryOrganizer.artists(tracks),
            albumArtists = LibraryOrganizer.albumArtists(tracks),
            genres = LibraryOrganizer.genres(tracks),
            folders = LibraryOrganizer.folders(tracks),
            folderTree = LibraryOrganizer.folderTree(tracks),
        )
    }
}
