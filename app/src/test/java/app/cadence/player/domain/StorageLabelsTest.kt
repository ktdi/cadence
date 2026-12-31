package app.cadence.player.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class StorageLabelsTest {
    @Test
    fun detectsPhoneAndSdCardVolumeRoots() {
        assertThat(StorageLabels.volumeRoot("/storage/emulated/0/Music/Album"))
            .isEqualTo("/storage/emulated/0")
        assertThat(StorageLabels.volumeRoot("/storage/896D-10E6/Music"))
            .isEqualTo("/storage/896D-10E6")
        assertThat(StorageLabels.volumeRoot("/sdcard/Music")).isEqualTo("/sdcard")
        assertThat(StorageLabels.volumeRoot("/mnt/media_rw/896D-10E6/Podcasts"))
            .isEqualTo("/mnt/media_rw/896D-10E6")
        assertThat(StorageLabels.volumeRoot("Music/Album")).isNull()
        assertThat(StorageLabels.isPrimaryRoot("/storage/emulated/0")).isTrue()
        assertThat(StorageLabels.isRemovableRoot("/storage/896D-10E6")).isTrue()
    }

    @Test
    fun mapsInternalStorageToPhoneAndRemovableVolumesToSdCard() {
        val volumes = StorageLabels.inferFromPaths(
            listOf(
                "/storage/emulated/0/Music",
                "/storage/896D-10E6/Music",
            ),
        )
        assertThat(StorageLabels.displayName("/storage/emulated/0", "0", volumes)).isEqualTo("Phone")
        assertThat(StorageLabels.displayName("/storage/896D-10E6", "896D-10E6", volumes)).isEqualTo("SD card")
        assertThat(StorageLabels.displayPath("/storage/emulated/0/Music/Album", volumes))
            .isEqualTo("Phone/Music/Album")
        assertThat(StorageLabels.displayPath("/storage/896D-10E6/Music", volumes))
            .isEqualTo("SD card/Music")
    }

    @Test
    fun keepsMultipleRemovableVolumesDistinguishable() {
        val inferred = StorageLabels.inferFromPaths(
            listOf("/storage/1111-AAAA/Music", "/storage/2222-BBBB/Music"),
        )
        assertThat(inferred.map { it.label }).containsExactly("SD card", "SD card 2")

        val described = StorageLabels.disambiguate(
            listOf(
                StorageVolumeLabel("/storage/emulated/0", "Phone"),
                StorageVolumeLabel("/storage/1111-AAAA", "SD card", removable = true),
                StorageVolumeLabel("/storage/2222-BBBB", "USB storage", removable = true),
            ),
        )
        assertThat(described.map { it.label }).containsExactly("Phone", "SD card", "USB storage")
    }

    @Test
    fun prefersProvidedSystemDescriptionsAndFallsBackWhenMissing() {
        val volumes = StorageLabels.merge(
            known = listOf(
                StorageVolumeLabel("/storage/emulated/0", "Phone"),
                StorageVolumeLabel("/storage/896D-10E6", "SanDisk", removable = true),
            ),
            discoveredPaths = listOf("/storage/ABCD-1234/Music"),
        )
        assertThat(StorageLabels.displayName("/storage/896D-10E6", "896D-10E6", volumes)).isEqualTo("SanDisk")
        assertThat(StorageLabels.displayName("/storage/ABCD-1234", "ABCD-1234", volumes)).isEqualTo("SD card")
    }

    @Test
    fun breadcrumbsStartAtTheVolumeNameAndSkipStoragePrefixes() {
        val volumes = StorageLabels.inferFromPaths(listOf("/storage/emulated/0/Music/Album"))
        assertThat(StorageLabels.breadcrumbs("/storage/emulated/0/Music/Album", volumes).map { it.label })
            .containsExactly("Phone", "Music", "Album")
            .inOrder()
        assertThat(StorageLabels.breadcrumbs("/storage/emulated/0", volumes).map { it.label })
            .containsExactly("Phone")
        assertThat(StorageLabels.browseParent("/storage/emulated/0")).isEmpty()
        assertThat(StorageLabels.browseParent("/storage/emulated/0/Music")).isEqualTo("/storage/emulated/0")
        assertThat(StorageLabels.treeSegments("/storage/emulated/0/Music/Album").map { it.first })
            .containsExactly(
                "/storage/emulated/0",
                "/storage/emulated/0/Music",
                "/storage/emulated/0/Music/Album",
            )
            .inOrder()
    }

    @Test
    fun treeRootShowsEachVolumeEvenWhenOnlyOneHasMusic() {
        val tracks = listOf(
            track(1, "/storage/emulated/0/Music/Ann"),
        )
        val tree = LibraryOrganizer.folderTree(tracks)
        assertThat(tree.children).hasSize(1)
        assertThat(tree.children.single().path).isEqualTo("/storage/emulated/0")
        assertThat(tree.children.single().children.single().name).isEqualTo("Music")
    }

    private fun track(id: Long, folder: String) = Track(
        id = id,
        uri = "content://$id",
        path = "$folder/song.mp3",
        title = "Song",
        artist = "Ann",
        album = "First",
        albumArtist = "Ann",
        genre = "Rock",
        durationMs = 120_000,
        trackNumber = 1,
        discNumber = 1,
        year = 2021,
        dateAddedSec = id,
        sizeBytes = 1,
        mimeType = "audio/mpeg",
        folderPath = folder,
        folderName = folder.substringAfterLast('/'),
        albumId = 1,
        artistId = 1,
    )
}
