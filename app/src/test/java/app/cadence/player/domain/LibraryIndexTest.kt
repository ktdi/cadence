package app.cadence.player.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LibraryIndexTest {
    private val tracks = listOf(
        track(1, "Alpha", "Ann", "First", "Rock", "Music/Ann", albumId = 1),
        track(2, "Beta", "Ann", "First", "Rock", "Music/Ann", albumId = 1),
        track(3, "Gamma", "Bob", "Second", "Jazz", "Music/Bob/Live", albumId = 2),
    )

    @Test
    fun indexesTracksAndPrecomputesGroups() {
        val index = LibraryIndex.from(tracks)
        assertThat(index.track(2)?.title).isEqualTo("Beta")
        assertThat(index.tracksByIds(listOf(3, 1)).map { it.id }).containsExactly(3L, 1L).inOrder()
        assertThat(index.albums.map { it.name }).containsExactly("First", "Second")
        assertThat(index.artists.map { it.name }).containsExactly("Ann", "Bob")
        assertThat(index.genres.map { it.name }).containsExactly("Jazz", "Rock")
        assertThat(index.tracksInAlbum(1).map { it.id }).containsExactly(1L, 2L)
        assertThat(index.tracksInFolder("Music/Bob").map { it.id }).containsExactly(3L)
        assertThat(index.folderTree.trackCount).isEqualTo(3)
    }

    private fun track(
        id: Long,
        title: String,
        artist: String,
        album: String,
        genre: String,
        folder: String,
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
        durationMs = 120_000,
        trackNumber = id.toInt(),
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
