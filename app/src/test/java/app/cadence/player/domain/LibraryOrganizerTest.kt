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
    fun absoluteFolderPathsStayAlignedWithTheTree() {
        val absolute = listOf(
            track(1, "Alpha", "Ann", "First", "Rock", "/storage/emulated/0/Music/Ann", duration = 120_000, albumId = 1),
            track(2, "Beta", "Ann", "First", "Rock", "/storage/emulated/0/Music/Ann", duration = 40_000, albumId = 1),
            track(3, "Gamma", "Bob", "Second", "Jazz", "/storage/ABCD-1234/Music/Bob/Live", duration = 180_000, albumId = 2),
        )
        val folders = LibraryOrganizer.folders(absolute)
        assertThat(folders.map { it.path }).containsExactly(
            "/storage/emulated/0/Music/Ann",
            "/storage/ABCD-1234/Music/Bob/Live",
        )
        assertThat(folders.map { it.trackCount }).containsExactly(2, 1)

        val tree = LibraryOrganizer.folderTree(absolute)
        assertThat(tree.children.map { it.path }).containsExactly(
            "/storage/emulated/0",
            "/storage/ABCD-1234",
        )
        assertThat(tree.children.map { it.name }).containsExactly("0", "ABCD-1234")
        val phone = find(tree, "/storage/emulated/0")
        val sdCardRoot = find(tree, "/storage/ABCD-1234")
        assertThat(phone?.children?.map { it.name }).containsExactly("Music")
        assertThat(sdCardRoot?.children?.map { it.name }).containsExactly("Music")
        val internal = find(tree, "/storage/emulated/0/Music/Ann")
        val sdCard = find(tree, "/storage/ABCD-1234/Music/Bob/Live")
        assertThat(internal?.trackCount).isEqualTo(2)
        assertThat(sdCard?.trackCount).isEqualTo(1)
        assertThat(tree.trackCount).isEqualTo(3)
        assertThat(find(tree, "/storage")).isNull()
        assertThat(find(tree, "/storage/emulated")).isNull()
    }

    private fun find(node: FolderNode, path: String): FolderNode? {
        if (node.path == path) return node
        node.children.forEach { child ->
            find(child, path)?.let { return it }
        }
        return null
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
