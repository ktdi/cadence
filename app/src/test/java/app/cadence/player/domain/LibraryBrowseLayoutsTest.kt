package app.cadence.player.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LibraryBrowseLayoutsTest {
    @Test
    fun defaultsStayOnTheExistingGrid() {
        val layouts = LibraryBrowseLayouts()
        assertThat(layouts.albums).isEqualTo(LibraryBrowseLayout.GRID)
        assertThat(layouts.artists).isEqualTo(LibraryBrowseLayout.GRID)
        assertThat(layouts.albumArtists).isEqualTo(LibraryBrowseLayout.GRID)
        assertThat(layouts.genres).isEqualTo(LibraryBrowseLayout.GRID)
    }

    @Test
    fun parsesStoredValuesAndFallsBackToGrid() {
        assertThat(LibraryBrowseLayouts.parse("LIST")).isEqualTo(LibraryBrowseLayout.LIST)
        assertThat(LibraryBrowseLayouts.parse("grid")).isEqualTo(LibraryBrowseLayout.GRID)
        assertThat(LibraryBrowseLayouts.parse("unknown")).isEqualTo(LibraryBrowseLayout.GRID)
        assertThat(LibraryBrowseLayouts.parse(null)).isEqualTo(LibraryBrowseLayout.GRID)
        val stored = LibraryBrowseLayouts.fromStored("LIST", "LIST", null, "GRID")
        assertThat(stored.albums).isEqualTo(LibraryBrowseLayout.LIST)
        assertThat(stored.artists).isEqualTo(LibraryBrowseLayout.LIST)
        assertThat(stored.albumArtists).isEqualTo(LibraryBrowseLayout.GRID)
        assertThat(stored.genres).isEqualTo(LibraryBrowseLayout.GRID)
    }

    @Test
    fun restoreKeepsCurrentLayoutsWhenBackupOmitsTheNewFields() {
        val current = LibraryBrowseLayouts(
            albums = LibraryBrowseLayout.LIST,
            artists = LibraryBrowseLayout.LIST,
            albumArtists = LibraryBrowseLayout.GRID,
            genres = LibraryBrowseLayout.LIST,
        )
        val restored = LibraryBrowseLayouts.restore(
            current = current,
            albums = null,
            artists = null,
            albumArtists = null,
            genres = null,
            hasAlbums = false,
            hasArtists = false,
            hasAlbumArtists = false,
            hasGenres = false,
        )
        assertThat(restored).isEqualTo(current)
    }

    @Test
    fun restoreAppliesOnlyTheLayoutsPresentInTheBackup() {
        val current = LibraryBrowseLayouts(artists = LibraryBrowseLayout.GRID)
        val restored = LibraryBrowseLayouts.restore(
            current = current,
            albums = "LIST",
            artists = "LIST",
            albumArtists = null,
            genres = null,
            hasAlbums = true,
            hasArtists = true,
            hasAlbumArtists = false,
            hasGenres = false,
        )
        assertThat(restored.albums).isEqualTo(LibraryBrowseLayout.LIST)
        assertThat(restored.artists).isEqualTo(LibraryBrowseLayout.LIST)
        assertThat(restored.albumArtists).isEqualTo(LibraryBrowseLayout.GRID)
        assertThat(restored.genres).isEqualTo(LibraryBrowseLayout.GRID)
    }

    @Test
    fun artistsKeepArtworkAlbumIdForListRows() {
        val tracks = listOf(
            Track(
                id = 1,
                uri = "content://1",
                path = "/sdcard/Music/a.mp3",
                title = "A",
                artist = "Ann",
                album = "First",
                albumArtist = "Ann",
                genre = "Rock",
                durationMs = 120_000,
                trackNumber = 1,
                discNumber = 1,
                year = 2021,
                dateAddedSec = 1,
                sizeBytes = 1,
                mimeType = "audio/mpeg",
                folderPath = "/sdcard/Music",
                folderName = "Music",
                albumId = 42,
                artistId = 1,
            ),
        )
        val artist = LibraryOrganizer.artists(tracks).single()
        assertThat(artist.artworkAlbumId).isEqualTo(42)
        assertThat(artist.albumCount).isEqualTo(1)
        assertThat(artist.trackCount).isEqualTo(1)
    }
}
