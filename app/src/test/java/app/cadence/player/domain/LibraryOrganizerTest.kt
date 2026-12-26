package app.cadence.player.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LibraryOrganizerTest {
    private val tracks = listOf(
        track(1, "Alpha", "Ann", "First", "Rock", "Music/Ann", duration = 120_000, albumId = 1),
        track(2, "Beta", "Ann", "First", "Rock", "Music/Ann", duration = 10_000, albumId = 1),
        track(3, "Gamma", "Bob", "Second", "Jazz", "Music/Bob/Live", duration = 180_000, albumId = 2),
    )

    @Test
    fun groupsAlbumsArtistsGenresAndFolders() {
        assertThat(LibraryOrganizer.albums(tracks).map { it.name }).containsExactly("First", "Second")
        assertThat(LibraryOrganizer.artists(tracks).map { it.name }).containsExactly("Ann", "Bob")
        assertThat(LibraryOrganizer.genres(tracks).map { it.name }).containsExactly("Jazz", "Rock")
        assertThat(LibraryOrganizer.folders(tracks)).hasSize(2)
    }

    @Test
    fun folderTreeNestsChildren() {
        val tree = LibraryOrganizer.folderTree(tracks)
        assertThat(tree.trackCount).isEqualTo(3)
        val music = tree.children.single { it.name == "Music" }
        assertThat(music.children.map { it.name }).containsExactly("Ann", "Bob")
    }

    @Test
    fun searchFindsSongsAndFiltersDuration() {
        val results = LibraryOrganizer.search(tracks, "bob")
        assertThat(results.songs.map { it.id }).containsExactly(3L)
        val filtered = LibraryOrganizer.applyFilters(tracks, LibraryFilters(minDurationMs = 30_000))
        assertThat(filtered.map { it.id }).containsExactly(1L, 3L).inOrder()
    }

    private fun track(
        id: Long,
        title: String,
        artist: String,
        album: String,
        genre: String,
        folder: String,
        duration: Long,
        albumId: Long,
    ) = Track(
        id = id,
        uri = "content://$id",
        path = "/sdcard/$folder/$title.mp3",
        title = title,
        artist = artist,
        album = album,
        albumArtist = artist,
        genre = genre,
        durationMs = duration,
        trackNumber = 1,
        discNumber = 1,
        year = 2021,
        dateAddedSec = id,
        sizeBytes = 1,
        mimeType = "audio/mpeg",
        folderPath = folder,
        folderName = folder.substringAfterLast('/'),
        albumId = albumId,
        artistId = id,
    )
}
