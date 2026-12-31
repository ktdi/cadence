package app.cadence.player.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ArtistAlbumGroupingTest {
    @Test
    fun ordersAlbumsByYearThenNameAndUnknownYearsLast() {
        val tracks = listOf(
            track(1, "Later", album = "Zebra", albumId = 3, year = 2020, disc = 1, number = 1),
            track(2, "Early", album = "Alpha", albumId = 1, year = 1999, disc = 1, number = 1),
            track(3, "NoYearB", album = "Beta", albumId = 4, year = 0, disc = 1, number = 1),
            track(4, "SameYear", album = "Middle", albumId = 2, year = 1999, disc = 1, number = 1),
            track(5, "NoYearA", album = "Aardvark", albumId = 5, year = 0, disc = 1, number = 1),
        )
        val sections = ArtistAlbumGrouping.sections(tracks)
        assertThat(sections.map { it.name }).containsExactly("Alpha", "Middle", "Zebra", "Aardvark", "Beta").inOrder()
        assertThat(sections.map { it.year }).containsExactly(1999, 1999, 2020, 0, 0).inOrder()
    }

    @Test
    fun ordersSongsByDiscThenTrackThenTitle() {
        val tracks = listOf(
            track(1, "Title B", album = "Live", albumId = 1, year = 2001, disc = 1, number = 2),
            track(2, "Title A", album = "Live", albumId = 1, year = 2001, disc = 2, number = 1),
            track(3, "Title C", album = "Live", albumId = 1, year = 2001, disc = 1, number = 1),
            track(4, "Alpha", album = "Live", albumId = 1, year = 2001, disc = 1, number = 2),
        )
        val songs = ArtistAlbumGrouping.sections(tracks).single().tracks
        assertThat(songs.map { it.id }).containsExactly(3L, 4L, 1L, 2L).inOrder()
    }

    @Test
    fun playbackOrderFollowsDisplayedAlbumAndTrackOrder() {
        val tracks = listOf(
            track(1, "Second", album = "Later", albumId = 2, year = 2010, disc = 1, number = 2),
            track(2, "First", album = "Later", albumId = 2, year = 2010, disc = 1, number = 1),
            track(3, "Only", album = "Early", albumId = 1, year = 2000, disc = 1, number = 1),
        )
        assertThat(ArtistAlbumGrouping.playbackOrder(tracks).map { it.id }).containsExactly(3L, 2L, 1L).inOrder()
    }

    private fun track(
        id: Long,
        title: String,
        album: String,
        albumId: Long,
        year: Int,
        disc: Int,
        number: Int,
    ) = Track(
        id = id,
        uri = "content://$id",
        path = "/sdcard/Music/$title.mp3",
        title = title,
        artist = "Ann",
        album = album,
        albumArtist = "Ann",
        genre = "Rock",
        durationMs = 120_000,
        trackNumber = number,
        discNumber = disc,
        year = year,
        dateAddedSec = id,
        sizeBytes = 1,
        mimeType = "audio/mpeg",
        folderPath = "/sdcard/Music",
        folderName = "Music",
        albumId = albumId,
        artistId = 1,
    )
}
