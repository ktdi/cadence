package app.cadence.player.domain

data class EverythingResults(
    val songs: List<Track> = emptyList(),
    val albums: List<AlbumGroup> = emptyList(),
    val artists: List<ArtistGroup> = emptyList(),
    val albumArtists: List<ArtistGroup> = emptyList(),
    val folders: List<FolderGroup> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val audiobooks: List<Audiobook> = emptyList(),
) {
    fun isEmpty(): Boolean =
        songs.isEmpty() && albums.isEmpty() && artists.isEmpty() && albumArtists.isEmpty() &&
            folders.isEmpty() && playlists.isEmpty() && audiobooks.isEmpty()

    companion object {
        fun build(
            normalizedQuery: String,
            songs: List<Track>,
            albums: List<AlbumGroup>,
            artists: List<ArtistGroup>,
            albumArtists: List<ArtistGroup>,
            folders: List<FolderGroup>,
            playlists: List<Playlist>,
            audiobooks: List<Audiobook>,
        ): EverythingResults {
            if (normalizedQuery.isEmpty()) return EverythingResults()
            return EverythingResults(
                songs = songs,
                albums = albums.filter {
                    ListSearch.matchesName(normalizedQuery, it.name) || ListSearch.matchesName(normalizedQuery, it.artist)
                },
                artists = artists.filter { ListSearch.matchesName(normalizedQuery, it.name) },
                albumArtists = albumArtists.filter { ListSearch.matchesName(normalizedQuery, it.name) },
                folders = folders.filter {
                    ListSearch.matchesName(normalizedQuery, it.name) || ListSearch.matchesName(normalizedQuery, it.path)
                },
                playlists = playlists.filter { ListSearch.matchesName(normalizedQuery, it.name) },
                audiobooks = audiobooks.filter {
                    ListSearch.matchesName(normalizedQuery, it.title) || ListSearch.matchesName(normalizedQuery, it.author)
                },
            )
        }
    }
}
