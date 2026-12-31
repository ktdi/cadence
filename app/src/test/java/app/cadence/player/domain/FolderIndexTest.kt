package app.cadence.player.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FolderIndexTest {
    @Test
    fun hidesTheBarWhenTheListIsTooShort() {
        assertThat(FolderIndex.shouldShow(List(14) { "Folder $it" })).isFalse()
        assertThat(FolderIndex.shouldShow(List(15) { "Folder $it" })).isTrue()
        assertThat(FolderIndex.shouldShow(listOf("Phone", "SD card"))).isFalse()
    }

    @Test
    fun mapsVolumeAndFolderNamesInDisplayOrder() {
        val labels = FolderIndex.labels(listOf("Phone", "SD card", "Music", "Podcasts"))
        assertThat(FolderIndex.indexForLetter(labels, 'P')).isEqualTo(0)
        assertThat(FolderIndex.indexForLetter(labels, 'S')).isEqualTo(1)
        assertThat(FolderIndex.indexForLetter(labels, 'M')).isEqualTo(2)
        assertThat(FolderIndex.indexForLetter(labels, 'A')).isEqualTo(0)
    }

    @Test
    fun treeModeIndexesFoldersThenSongsInTheShownOrder() {
        val labels = FolderIndex.labels(
            folderNames = listOf("Albums", "Live"),
            songTitles = listOf("Zebra", "Apple", "Moon"),
        )
        assertThat(labels).containsExactly("Albums", "Live", "Zebra", "Apple", "Moon").inOrder()
        assertThat(FolderIndex.indexForLetter(labels, 'A')).isEqualTo(0)
        assertThat(FolderIndex.indexForLetter(labels, 'Z')).isEqualTo(2)
        assertThat(FolderIndex.indexForLetter(labels, 'M')).isEqualTo(4)
        assertThat(FolderIndex.indexForLetter(labels, 'B')).isEqualTo(1)
    }

    @Test
    fun songJumpsFollowTrackOrderRatherThanResortingTitles() {
        val labels = FolderIndex.labels(
            folderNames = emptyList(),
            songTitles = listOf("Zebra", "Apple", "Moon"),
        )
        assertThat(FolderIndex.indexForLetter(labels, 'A')).isEqualTo(1)
        assertThat(FolderIndex.indexForLetter(labels, 'M')).isEqualTo(2)
        assertThat(FolderIndex.indexForLetter(labels, 'Z')).isEqualTo(0)
        assertThat(FolderIndex.indexForLetter(labels, '#')).isEqualTo(0)
        assertThat(ArtistIndex.jumpTargets(labels)['A']).isEqualTo(1)
    }
}
