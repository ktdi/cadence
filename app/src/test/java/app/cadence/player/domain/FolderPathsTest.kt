package app.cadence.player.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FolderPathsTest {
    @Test
    fun normalizeKeepsAbsolutePathsAndDropsTrailingSlashes() {
        assertThat(FolderPaths.normalize("/storage/emulated/0/Music/")).isEqualTo("/storage/emulated/0/Music")
        assertThat(FolderPaths.normalize("Music\\Album")).isEqualTo("Music/Album")
        assertThat(FolderPaths.normalize("///")).isEqualTo("/")
        assertThat(FolderPaths.parent("/storage/emulated/0/Music/song.mp3")).isEqualTo("/storage/emulated/0/Music")
        assertThat(FolderPaths.name("/storage/emulated/0/Music")).isEqualTo("Music")
    }

    @Test
    fun mediaStoreFallsBackToRelativePathAndVolumeRoot() {
        assertThat(
            FolderPaths.fromMediaStore(
                dataPath = "/storage/emulated/0/Music/Ann/a.mp3",
                relativePath = "Music/Ann/",
                volumeRoot = "/storage/emulated/0",
            ),
        ).isEqualTo("/storage/emulated/0/Music/Ann")

        assertThat(
            FolderPaths.fromMediaStore(
                dataPath = "",
                relativePath = "Music/Ann/",
                volumeRoot = "/storage/emulated/0",
            ),
        ).isEqualTo("/storage/emulated/0/Music/Ann")

        assertThat(
            FolderPaths.fromMediaStore(
                dataPath = null,
                relativePath = "Music/Live/",
                volumeRoot = "/storage/ABCD-1234",
            ),
        ).isEqualTo("/storage/ABCD-1234/Music/Live")
    }

    @Test
    fun reconstructsFilePathWhenDataColumnIsMissing() {
        assertThat(
            FolderPaths.filePath(
                dataPath = "",
                relativePath = "Music/Ann/",
                displayName = "a.mp3",
                volumeRoot = "/storage/emulated/0",
            ),
        ).isEqualTo("/storage/emulated/0/Music/Ann/a.mp3")
    }

    @Test
    fun treePathsKeepLeadingSlashSoTheyMatchTrackFolders() {
        val built = FolderPaths.treePath(
            FolderPaths.treePath("", "storage", absolute = true),
            "emulated",
            absolute = true,
        )
        assertThat(built).isEqualTo("/storage/emulated")
        assertThat(FolderPaths.breadcrumbPaths("/storage/emulated/0/Music"))
            .containsExactly("/storage", "/storage/emulated", "/storage/emulated/0", "/storage/emulated/0/Music")
            .inOrder()
        assertThat(FolderPaths.isSameOrDescendant("/storage/emulated/0/Music", "/storage/emulated/0/Music/Ann")).isTrue()
        assertThat(FolderPaths.isSameOrDescendant("Music", "/storage/emulated/0/Music")).isFalse()
    }

    @Test
    fun canonicalizeRepairsCachedTracksFromFilePath() {
        val track = Track(
            id = 1,
            uri = "content://1",
            path = "/storage/emulated/0/Music/Ann/a.mp3",
            title = "A",
            artist = "Ann",
            album = "First",
            albumArtist = "Ann",
            genre = "Rock",
            durationMs = 120_000,
            trackNumber = 1,
            discNumber = 1,
            year = 2021,
            dateAddedSec = 1,
            sizeBytes = 1,
            mimeType = "audio/mpeg",
            folderPath = "Music/Ann",
            folderName = "Ann",
            albumId = 1,
            artistId = 1,
        )
        val canonical = FolderPaths.canonicalize(track)
        assertThat(canonical.folderPath).isEqualTo("/storage/emulated/0/Music/Ann")
        assertThat(canonical.folderName).isEqualTo("Ann")
    }
}
