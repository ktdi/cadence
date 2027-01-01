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
    fun previewSongs(): List<Track> = songs.take(SONG_LIMIT)
    fun previewAlbums(): List<AlbumGroup> = albums.take(GROUP_LIMIT)
    fun previewArtists(): List<ArtistGroup> = artists.take(GROUP_LIMIT)
    fun previewAlbumArtists(): List<ArtistGroup> = albumArtists.take(GROUP_LIMIT)
    fun previewFolders(): List<FolderGroup> = folders.take(GROUP_LIMIT)
    fun previewPlaylists(): List<Playlist> = playlists.take(GROUP_LIMIT)
    fun previewAudiobooks(): List<Audiobook> = audiobooks.take(GROUP_LIMIT)

    fun isEmpty(): Boolean =
        songs.isEmpty() && albums.isEmpty() && artists.isEmpty() && albumArtists.isEmpty() &&
            folders.isEmpty() && playlists.isEmpty() && audiobooks.isEmpty()

    companion object {
        const val SONG_LIMIT = 5
        const val GROUP_LIMIT = 3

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
