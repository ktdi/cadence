package app.cadence.player.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AudiobookCatalogTest {
    @Test
    fun directSubfoldersBecomeBooksAndLooseFilesGroupByAlbumThenFile() {
        val tracks = listOf(
            track(1, "/sd/Books/Dune", "Dune", "Chapter 1", disc = 1, number = 1, file = "01.mp3"),
            track(2, "/sd/Books/Dune/Disc 2", "Dune", "Chapter 2", disc = 2, number = 1, file = "02.mp3"),
            track(3, "/sd/Books", "Loose Tales", "Part A", file = "a.mp3"),
            track(4, "/sd/Books", "Loose Tales", "Part B", file = "b.mp3"),
            track(5, "/sd/Books", "", "Solo", file = "solo.mp3"),
            track(6, "/sd/Music", "Song", "Song", file = "song.mp3"),
        )
        val books = AudiobookCatalog.books(tracks, setOf("/sd/Books"))
        assertThat(books.map { it.title }).containsExactly("Dune", "Loose Tales", "Solo").inOrder()
        assertThat(books.first { it.title == "Dune" }.chapters.map { it.id }).containsExactly(1L, 2L).inOrder()
        assertThat(books.first { it.title == "Loose Tales" }.chapterCount).isEqualTo(2)
        assertThat(books.first { it.title == "Solo" }.chapterCount).isEqualTo(1)
    }

    @Test
    fun chaptersSortByDiscTrackThenNaturalFilename() {
        val tracks = listOf(
            track(1, "/books/One", "One", "Ten", disc = 1, number = 0, file = "ch10.mp3"),
            track(2, "/books/One", "One", "Two", disc = 1, number = 0, file = "ch2.mp3"),
            track(3, "/books/One", "One", "Disc two", disc = 2, number = 1, file = "d2.mp3"),
        )
        val sorted = AudiobookCatalog.sortChapters(tracks)
        assertThat(sorted.map { it.id }).containsExactly(2L, 1L, 3L).inOrder()
    }

    @Test
    fun resumeUsesSavedChapterAndPosition() {
        val chapters = listOf(
            track(1, "/books/One", "One", "A", number = 1, file = "1.mp3", duration = 60_000),
            track(2, "/books/One", "One", "B", number = 2, file = "2.mp3", duration = 60_000),
        )
        val progress = AudiobookProgress("folder:/books/One", trackId = 2, positionMs = 15_000)
        assertThat(AudiobookCatalog.resume(chapters, progress)).isEqualTo(1 to 15_000L)
        val book = Audiobook("folder:/books/One", "One", "Author", chapters)
        assertThat(AudiobookCatalog.remainingMs(book, progress)).isEqualTo(45_000L)
        assertThat(AudiobookCatalog.remainingLabel(7_800_000L)).isEqualTo("2h 10m left")
        assertThat(AudiobookCatalog.resume(chapters, null)).isEqualTo(0 to 0L)
    }

    @Test
    fun choosingAFolderIncludesEveryNestedSubfolder() {
        val tracks = listOf(
            track(1, "/sd/Books/Series/Dune", "Dune", "Chapter", file = "1.mp3"),
            track(2, "/sd/Books/Other", "Other", "Chapter", file = "2.mp3"),
            track(3, "/sd/Music", "Song", "Song", file = "song.mp3"),
        )
        val chosen = setOf("/sd/Books")
        assertThat(AudiobookCatalog.isAudiobookTrack(tracks[0], chosen)).isTrue()
        assertThat(AudiobookCatalog.isAudiobookTrack(tracks[1], chosen)).isTrue()
        assertThat(AudiobookCatalog.isAudiobookTrack(tracks[2], chosen)).isFalse()
        val books = AudiobookCatalog.books(tracks, chosen)
        assertThat(books.map { it.title }).containsExactly("Other", "Series").inOrder()
        assertThat(books.first { it.title == "Series" }.chapters.map { it.id }).containsExactly(1L)
    }

    @Test
    fun individuallyAddedFilesBecomeSingleChapterBooksAndCanBeHidden() {
        val single = track(9, "/music", "Song", "Spoken chapter", file = "talk.mp3")
        val other = track(2, "/music", "Song", "Song", file = "song.mp3")
        val files = setOf(AudiobookCatalog.fileKey(single))
        val books = AudiobookCatalog.books(listOf(single, other), emptySet(), files)
        assertThat(books).hasSize(1)
        assertThat(books.single().title).isEqualTo("Spoken chapter")
        assertThat(books.single().author).isEqualTo("Author")
        assertThat(books.single().chapters.map { it.id }).containsExactly(9L)
        val progress = AudiobookProgress(books.single().id, trackId = 9, positionMs = 4_000)
        assertThat(AudiobookCatalog.resume(books.single().chapters, progress)).isEqualTo(0 to 4_000L)
        assertThat(AudiobookCatalog.musicTracks(listOf(single, other), emptySet(), hide = true, files = files).map { it.id })
            .containsExactly(2L)
        val inside = track(3, "/books/One", "One", "Chapter", file = "1.mp3")
        assertThat(AudiobookCatalog.books(listOf(inside), setOf("/books"), setOf(AudiobookCatalog.fileKey(inside))).map { it.id })
            .doesNotContain("file:${AudiobookCatalog.fileKey(inside)}")
    }

    @Test
    fun hiddenAudiobooksLeaveTheMusicLibraryButStayInFolders() {
        val tracks = listOf(
            track(1, "/books/One", "One", "A", file = "1.mp3"),
            track(2, "/music", "Song", "Song", file = "song.mp3"),
        )
        val music = AudiobookCatalog.musicTracks(tracks, setOf("/books"), hide = true)
        assertThat(music.map { it.id }).containsExactly(2L)
        assertThat(AudiobookCatalog.musicTracks(tracks, setOf("/books"), hide = false)).hasSize(2)
        assertThat(AudiobookCatalog.isAudiobookTrack(tracks[0], setOf("/books"))).isTrue()
    }

    private fun track(
        id: Long,
        folder: String,
        album: String,
        title: String,
        disc: Int = 1,
        number: Int = 0,
        file: String,
        duration: Long = 30_000,
    ) = Track(
        id = id,
        uri = "content://$id",
        path = "$folder/$file",
        title = title,
        artist = "Author",
        album = album,
        albumArtist = "Author",
        genre = "",
        durationMs = duration,
        trackNumber = number,
        discNumber = disc,
        year = 0,
        dateAddedSec = 0,
        sizeBytes = 1,
        mimeType = "audio/mpeg",
        folderPath = folder,
        folderName = folder.substringAfterLast('/'),
        albumId = 1,
        artistId = 1,
    )
}
