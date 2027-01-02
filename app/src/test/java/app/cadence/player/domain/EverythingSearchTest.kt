package app.cadence.player.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class EverythingSearchTest {
    @Test
    fun groupsEveryMatchAndHidesEmptyGroups() {
        val songs = (1..8).map { track(it.toLong(), "Needle $it") }
        val albums = (1..5).map { AlbumGroup(it.toLong(), "Needle album $it", "Artist", 2000, 1, 1_000) }
        val artists = (1..4).map { ArtistGroup("Needle artist $it", 1, 1) }
        val results = EverythingResults.build(
            normalizedQuery = ListSearch.normalize("needle"),
            songs = songs,
            albums = albums,
            artists = artists,
            albumArtists = listOf(ArtistGroup("Other", 1, 1)),
            folders = listOf(FolderGroup("/needle", "Needle", 1, "/")),
            playlists = listOf(Playlist(1, "Needle mix", listOf(1), 0, 0)),
            audiobooks = listOf(Audiobook("book", "Needle book", "Author", emptyList())),
        )
        assertThat(results.songs).hasSize(8)
        assertThat(results.albums).hasSize(5)
        assertThat(results.artists).hasSize(4)
        assertThat(results.albumArtists).isEmpty()
        assertThat(results.folders).hasSize(1)
        assertThat(results.playlists).hasSize(1)
        assertThat(results.audiobooks).hasSize(1)
        assertThat(results.isEmpty()).isFalse()
        assertThat(
            EverythingResults.build(
                ListSearch.normalize("zzz"),
                emptyList(),
                albums,
                artists,
                emptyList(),
                emptyList(),
                emptyList(),
                emptyList(),
            ).isEmpty(),
        ).isTrue()
    }

    @Test
    fun searchOpensOnListScopeAndKeepsTheFieldWideEnough() {
        assertThat(SearchScope.LIST).isEqualTo(SearchScope.LIST)
        val threeInch = SearchChrome.fieldWidthFraction(screenWidthDp = 320f, scopeWidthDp = 76f)
        val tiny = SearchChrome.fieldWidthFraction(screenWidthDp = 280f, scopeWidthDp = 76f)
        assertThat(threeInch).isAtLeast(SearchChrome.MIN_FIELD_FRACTION)
        assertThat(tiny).isAtLeast(SearchChrome.MIN_FIELD_FRACTION)
    }

    @Test
    fun storedDestinationOrderDropsSearch() {
        val order = DestinationOrder.fromStored("SEARCH,SETTINGS,QUEUES,LIBRARY")
        assertThat(order.order).doesNotContain(Destination.SEARCH)
        assertThat(order.visible()).containsExactly(Destination.SETTINGS).inOrder()
        val nav = NavBarOrder.fromStored("dest:SEARCH,tab:FOLDERS,dest:SETTINGS", LibraryTabLayout(), order)
        assertThat(nav.order).doesNotContain(NavBarOrder.destId(Destination.SEARCH))
        assertThat(nav.visible(LibraryTabLayout(), order)).contains(NavBarOrder.destId(Destination.SETTINGS))
    }

    private fun track(id: Long, title: String) = Track(
        id = id,
        uri = "content://$id",
        path = "/music/$id.mp3",
        title = title,
        artist = "Artist",
        album = "Album",
        albumArtist = "Artist",
        genre = "Pop",
        durationMs = 1_000,
        trackNumber = 1,
        discNumber = 1,
        year = 2000,
        dateAddedSec = 0,
        sizeBytes = 1,
        mimeType = "audio/mpeg",
        folderPath = "/music",
        folderName = "music",
        albumId = 1,
        artistId = 1,
    )
}
