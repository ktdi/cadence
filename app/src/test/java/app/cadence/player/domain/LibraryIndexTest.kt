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

    @Test
    fun skeletonLeavesSecondaryTabsUnindexedUntilRequested() {
        val skeleton = LibraryIndex.skeleton(tracks)
        assertThat(skeleton.track(2)?.title).isEqualTo("Beta")
        assertThat(skeleton.albums).isEmpty()
        assertThat(skeleton.artists).isEmpty()
        assertThat(skeleton.folders).isEmpty()
        assertThat(skeleton.isIndexed(LibraryTab.SONGS)).isTrue()
        assertThat(skeleton.isIndexed(LibraryTab.ALBUMS)).isFalse()

        val albumsOnly = skeleton.withTab(LibraryTab.ALBUMS)
        assertThat(albumsOnly.albums.map { it.name }).containsExactly("First", "Second")
        assertThat(albumsOnly.artists).isEmpty()
        assertThat(albumsOnly.isIndexed(LibraryTab.ALBUMS)).isTrue()

        val folders = albumsOnly.withTab(LibraryTab.FOLDERS)
        assertThat(folders.folderTree.trackCount).isEqualTo(3)
        assertThat(folders.folders.map { it.path }).containsExactly("Music/Ann", "Music/Bob/Live")
        assertThat(folders.withAllTabs().genres.map { it.name }).containsExactly("Jazz", "Rock")
    }

    @Test
    fun tracksInFolderMatchAbsolutePathsUsedByTheTree() {
        val absolute = listOf(
            track(1, "Alpha", "Ann", "First", "Rock", "/storage/emulated/0/Music/Ann", albumId = 1),
            track(2, "Beta", "Ann", "First", "Rock", "/storage/emulated/0/Music/Ann", albumId = 1),
            track(3, "Gamma", "Bob", "Second", "Jazz", "/storage/emulated/0/Music/Bob/Live", albumId = 2),
        )
        val index = LibraryIndex.from(absolute)
        val folder = "/storage/emulated/0/Music/Ann"
        assertThat(index.tracksDirectlyInFolder(folder).map { it.id }).containsExactly(1L, 2L)
        assertThat(index.tracksInFolder("/storage/emulated/0/Music").map { it.id }).containsExactly(1L, 2L, 3L)
        assertThat(index.tracksInFolder("storage/emulated/0/Music/Ann")).isEmpty()
        assertThat(index.folderTree.children.single().path).isEqualTo("/storage/emulated/0")
        assertThat(index.tracksDirectlyInFolder("/storage/emulated/0/Music/Bob/Live").map { it.id }).containsExactly(3L)
    }

    @Test
    fun folderPlayUsesDirectTracksInFlatModeAndNestedTracksInTreeMode() {
        val index = LibraryIndex.from(tracks)
        assertThat(index.tracksForFolderPlayback("Music/Bob", includeSubfolders = false)).isEmpty()
        assertThat(index.tracksForFolderPlayback("Music/Bob", includeSubfolders = true).map { it.id }).containsExactly(3L)
        assertThat(index.tracksForFolderPlayback("Music/Ann", includeSubfolders = false).map { it.id }).containsExactly(1L, 2L)
        assertThat(index.tracksForFolderPlayback("Music/Ann", includeSubfolders = true).map { it.id }).containsExactly(1L, 2L)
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
