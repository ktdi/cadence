package app.cadence.player.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SmartPlaylistEngineTest {
    private val tracks = listOf(
        track(1, "One", added = 10),
        track(2, "Two", added = 30),
        track(3, "Three", added = 20),
        track(4, "Four", added = 40),
    )
    private val stats = mapOf(
        1L to PlayStats(1, playCount = 5, lastPlayedAt = 100),
        2L to PlayStats(2, playCount = 1, lastPlayedAt = 400),
        3L to PlayStats(3, playCount = 9, lastPlayedAt = 200),
    )

    @Test
    fun favoritesKeepsLibraryOrder() {
        val result = SmartPlaylistEngine.favorites(tracks, setOf(2L, 4L))
        assertThat(result.map { it.id }).containsExactly(2L, 4L).inOrder()
    }

    @Test
    fun recentlyAddedSortsByDate() {
        val result = SmartPlaylistEngine.recentlyAdded(tracks)
        assertThat(result.map { it.id }).containsExactly(4L, 2L, 3L, 1L).inOrder()
    }

    @Test
    fun mostPlayedAndRecentlyPlayedAndNeverPlayed() {
        assertThat(SmartPlaylistEngine.mostPlayed(tracks, stats).map { it.id })
            .containsExactly(3L, 1L, 2L).inOrder()
        assertThat(SmartPlaylistEngine.recentlyPlayed(tracks, stats).map { it.id })
            .containsExactly(2L, 3L, 1L).inOrder()
        assertThat(SmartPlaylistEngine.neverPlayed(tracks, stats).map { it.id })
            .containsExactly(4L)
    }

    @Test
    fun resolveDispatchesKinds() {
        val fav = SmartPlaylistEngine.resolve(SmartPlaylistKind.FAVORITES, tracks, setOf(1L), stats)
        assertThat(fav.map { it.id }).containsExactly(1L)
    }

    private fun track(id: Long, title: String, added: Long) = Track(
        id = id,
        uri = "content://$id",
        path = "/m/$id.mp3",
        title = title,
        artist = "A",
        album = "B",
        albumArtist = "A",
        genre = "G",
        durationMs = 60_000,
        trackNumber = id.toInt(),
        discNumber = 1,
        year = 2020,
        dateAddedSec = added,
        sizeBytes = 1,
        mimeType = "audio/mpeg",
        folderPath = "/m",
        folderName = "m",
        albumId = 1,
        artistId = 1,
    )
}
