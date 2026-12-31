package app.cadence.player.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ListSearchTest {
    @Test
    fun normalizesCaseAndAccents() {
        assertThat(ListSearch.normalize("  Beyoncé ")).isEqualTo("beyonce")
        assertThat(ListSearch.normalize("MÖTLEY")).isEqualTo("motley")
        assertThat(ListSearch.normalize("Álbum")).isEqualTo("album")
        assertThat(ListSearch.normalize("")).isEmpty()
    }

    @Test
    fun matchesSongsByTitleArtistOrAlbum() {
        val track = track(title = "Halo", artist = "Beyoncé", album = "I Am... Sasha Fierce")
        val query = ListSearch.normalize("beyonce")
        assertThat(ListSearch.matchesSong(query, track)).isTrue()
        assertThat(ListSearch.matchesSong(ListSearch.normalize("HALO"), track)).isTrue()
        assertThat(ListSearch.matchesSong(ListSearch.normalize("sasha"), track)).isTrue()
        assertThat(ListSearch.matchesSong(ListSearch.normalize("radiohead"), track)).isFalse()
    }

    @Test
    fun matchesNamesWithoutRequiringExactCase() {
        assertThat(ListSearch.matchesName(ListSearch.normalize("the b"), "The Beatles")).isTrue()
        assertThat(ListSearch.matchesName(ListSearch.normalize("queen"), "ABBA")).isFalse()
        assertThat(ListSearch.matchesName("", "Anything")).isTrue()
    }

    @Test
    fun filtersUsingPrecomputedKeys() {
        val names = listOf("Phone", "SD card", "Music", "Podcasts")
        val keys = names.associateWith(ListSearch::nameKey)
        val filtered = ListSearch.filterByKey(names, ListSearch.normalize("sd"), keys::getValue)
        assertThat(filtered).containsExactly("SD card")
    }

    private fun track(title: String, artist: String, album: String) = Track(
        id = 1L,
        uri = "content://track/1",
        path = "/music/a.mp3",
        title = title,
        artist = artist,
        album = album,
        albumArtist = artist,
        genre = "Pop",
        durationMs = 1_000L,
        trackNumber = 1,
        discNumber = 1,
        year = 2008,
        dateAddedSec = 0L,
        sizeBytes = 1L,
        mimeType = "audio/mpeg",
        folderPath = "/music",
        folderName = "music",
        albumId = 1L,
        artistId = 1L,
    )
}
