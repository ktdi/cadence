package app.cadence.player.domain

data class LibraryBrowseLayouts(
    val albums: LibraryBrowseLayout = LibraryBrowseLayout.GRID,
    val artists: LibraryBrowseLayout = LibraryBrowseLayout.GRID,
    val albumArtists: LibraryBrowseLayout = LibraryBrowseLayout.GRID,
    val genres: LibraryBrowseLayout = LibraryBrowseLayout.GRID,
) {
    fun layoutFor(tab: LibraryTab): LibraryBrowseLayout = when (tab) {
        LibraryTab.ALBUMS -> albums
        LibraryTab.ARTISTS -> artists
        LibraryTab.ALBUM_ARTISTS -> albumArtists
        LibraryTab.GENRES -> genres
        else -> LibraryBrowseLayout.GRID
    }

    fun withLayout(tab: LibraryTab, layout: LibraryBrowseLayout): LibraryBrowseLayouts = when (tab) {
        LibraryTab.ALBUMS -> copy(albums = layout)
        LibraryTab.ARTISTS -> copy(artists = layout)
        LibraryTab.ALBUM_ARTISTS -> copy(albumArtists = layout)
        LibraryTab.GENRES -> copy(genres = layout)
        else -> this
    }

    companion object {
        val GRID_TABS: List<LibraryTab> = listOf(
            LibraryTab.ALBUMS,
            LibraryTab.ARTISTS,
            LibraryTab.ALBUM_ARTISTS,
            LibraryTab.GENRES,
        )

        fun parse(raw: String?): LibraryBrowseLayout =
            raw?.let { runCatching { LibraryBrowseLayout.valueOf(it.trim().uppercase()) }.getOrNull() }
                ?: LibraryBrowseLayout.GRID

        fun fromStored(
            albums: String?,
            artists: String?,
            albumArtists: String?,
            genres: String?,
        ): LibraryBrowseLayouts = LibraryBrowseLayouts(
            albums = parse(albums),
            artists = parse(artists),
            albumArtists = parse(albumArtists),
            genres = parse(genres),
        )

        fun restore(
            current: LibraryBrowseLayouts,
            albums: String?,
            artists: String?,
            albumArtists: String?,
            genres: String?,
            hasAlbums: Boolean,
            hasArtists: Boolean,
            hasAlbumArtists: Boolean,
            hasGenres: Boolean,
        ): LibraryBrowseLayouts = current.copy(
            albums = if (hasAlbums) parse(albums) else current.albums,
            artists = if (hasArtists) parse(artists) else current.artists,
            albumArtists = if (hasAlbumArtists) parse(albumArtists) else current.albumArtists,
            genres = if (hasGenres) parse(genres) else current.genres,
        )
    }
}
