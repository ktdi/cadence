package app.cadence.player.domain

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SearchIndexTest {
    @Test
    fun filtersTenThousandPrecomputedSongsUnderBudget() {
        val tracks = (0 until 10_000).map { index ->
            track(index.toLong(), "Song $index", if (index % 17 == 0) "Needle Artist" else "Artist $index")
        }
        val index = SearchIndex.songs(tracks)
        val started = System.nanoTime()
        val hits = index.filterSongs(ListSearch.normalize("needle"))
        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        assertThat(hits).hasSize(10_000 / 17 + 1)
        assertThat(elapsedMs).isLessThan(250)
    }

    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    @Test
    fun debounceKeepsOnlyTheLatestQueryAndCancelsStaleWork() = runTest {
        val queries = MutableStateFlow("")
        val published = mutableListOf<String>()
        val job = launch {
            queries
                .debounce(QueryDebounce.DELAY_MS)
                .distinctUntilChanged()
                .mapLatest { query ->
                    delay(30)
                    query
                }
                .collect { published += it }
        }
        queries.value = "a"
        advanceTimeBy(40)
        queries.value = "ab"
        advanceTimeBy(40)
        queries.value = "abc"
        advanceTimeBy(QueryDebounce.DELAY_MS + 40)
        runCurrent()
        assertThat(published).containsExactly("abc")
        job.cancel()
    }

    private fun track(id: Long, title: String, artist: String) = Track(
        id = id,
        uri = "content://track/$id",
        path = "/music/$id.mp3",
        title = title,
        artist = artist,
        album = "Album",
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
