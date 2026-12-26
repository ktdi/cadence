package app.cadence.player.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class M3uCodecTest {
    @Test
    fun parsesExtendedM3uAndRelativePaths() {
        val content = """
            #EXTM3U
            #EXTINF:123,Artist - Song One
            tracks/one.mp3
            #EXTINF:90,Song Two
            /music/two.flac
        """.trimIndent()

        val entries = M3uCodec.parse(content, playlistDir = "/playlists")
        assertThat(entries).hasSize(2)
        assertThat(entries[0].title).isEqualTo("Artist - Song One")
        assertThat(entries[0].durationSec).isEqualTo(123)
        assertThat(entries[0].path).isEqualTo("/playlists/tracks/one.mp3")
        assertThat(entries[1].path).isEqualTo("/music/two.flac")
    }

    @Test
    fun exportWritesExtInfAndPaths() {
        val tracks = listOf(sampleTrack(1, "/music/a.mp3", "Alpha", "Ann", 61_000))
        val exported = M3uCodec.export(tracks)
        assertThat(exported).contains("#EXTM3U")
        assertThat(exported).contains("#EXTINF:61,Ann - Alpha")
        assertThat(exported).contains("/music/a.mp3")
    }

    @Test
    fun matchesLibraryByPathThenFilename() {
        val library = listOf(
            sampleTrack(1, "/music/a.mp3", "Alpha", "Ann", 1000),
            sampleTrack(2, "/sdcard/b.flac", "Beta", "Bob", 1000),
        )
        val entries = listOf(
            M3uEntry("/music/a.mp3"),
            M3uEntry("/other/b.flac", title = "Beta"),
        )
        val matched = M3uCodec.matchTracks(entries, library)
        assertThat(matched.map { it.id }).containsExactly(1L, 2L).inOrder()
    }

    private fun sampleTrack(id: Long, path: String, title: String, artist: String, duration: Long) = Track(
        id = id,
        uri = "content://media/$id",
        path = path,
        title = title,
        artist = artist,
        album = "Album",
        albumArtist = artist,
        genre = "Pop",
        durationMs = duration,
        trackNumber = 1,
        discNumber = 1,
        year = 2020,
        dateAddedSec = 1,
        sizeBytes = 10,
        mimeType = "audio/mpeg",
        folderPath = path.substringBeforeLast('/'),
        folderName = "music",
        albumId = 1,
        artistId = 1,
    )
}
