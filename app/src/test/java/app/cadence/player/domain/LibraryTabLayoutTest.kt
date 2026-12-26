package app.cadence.player.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LibraryTabLayoutTest {
    @Test
    fun defaultLayoutShowsEveryTabInOriginalOrder() {
        val layout = LibraryTabLayout()
        assertThat(layout.visibleTabs()).containsExactly(
            LibraryTab.SONGS,
            LibraryTab.FOLDERS,
            LibraryTab.ALBUMS,
            LibraryTab.ARTISTS,
            LibraryTab.ALBUM_ARTISTS,
            LibraryTab.GENRES,
            LibraryTab.PLAYLISTS,
        ).inOrder()
        assertThat(layout.hidden).isEmpty()
    }

    @Test
    fun normalizeDropsUnknownsDuplicatesAndRestoresMissingTabs() {
        val layout = LibraryTabLayout(
            order = listOf(LibraryTab.PLAYLISTS, LibraryTab.SONGS, LibraryTab.PLAYLISTS, LibraryTab.GENRES),
            hidden = setOf(LibraryTab.GENRES),
        ).normalized()

        assertThat(layout.order).containsExactly(
            LibraryTab.PLAYLISTS,
            LibraryTab.SONGS,
            LibraryTab.GENRES,
            LibraryTab.FOLDERS,
            LibraryTab.ALBUMS,
            LibraryTab.ARTISTS,
            LibraryTab.ALBUM_ARTISTS,
        ).inOrder()
        assertThat(layout.hidden).containsExactly(LibraryTab.GENRES)
        assertThat(layout.visibleTabs()).doesNotContain(LibraryTab.GENRES)
    }

    @Test
    fun hidingOneOrManyTabsKeepsTheRestVisible() {
        val hiddenOne = LibraryTabLayout().setVisible(LibraryTab.GENRES, false)
        assertThat(hiddenOne.visibleTabs()).doesNotContain(LibraryTab.GENRES)
        assertThat(hiddenOne.visibleTabs()).hasSize(6)

        val hiddenMany = hiddenOne
            .setVisible(LibraryTab.FOLDERS, false)
            .setVisible(LibraryTab.ALBUM_ARTISTS, false)
            .setVisible(LibraryTab.PLAYLISTS, false)
        assertThat(hiddenMany.visibleTabs()).containsExactly(
            LibraryTab.SONGS,
            LibraryTab.ALBUMS,
            LibraryTab.ARTISTS,
        ).inOrder()
    }

    @Test
    fun cannotHideTheLastRemainingVisibleTab() {
        var layout = LibraryTabLayout()
        LibraryTab.entries.filter { it != LibraryTab.ALBUMS }.forEach { tab ->
            layout = layout.setVisible(tab, false)
        }
        assertThat(layout.visibleTabs()).containsExactly(LibraryTab.ALBUMS)
        assertThat(layout.canHide(LibraryTab.ALBUMS)).isFalse()

        val unchanged = layout.setVisible(LibraryTab.ALBUMS, false)
        assertThat(unchanged.visibleTabs()).containsExactly(LibraryTab.ALBUMS)
        assertThat(unchanged.hidden).doesNotContain(LibraryTab.ALBUMS)
    }

    @Test
    fun hidingEveryTabDuringNormalizeLeavesTheFirstOrderedTabVisible() {
        val layout = LibraryTabLayout(
            order = listOf(LibraryTab.GENRES, LibraryTab.SONGS),
            hidden = LibraryTab.entries.toSet(),
        ).normalized()
        assertThat(layout.visibleTabs()).containsExactly(LibraryTab.GENRES)
        assertThat(layout.hidden).doesNotContain(LibraryTab.GENRES)
    }

    @Test
    fun activeTabFallsBackToFirstVisibleWhenCurrentTabIsHidden() {
        val layout = LibraryTabLayout()
            .move(LibraryTab.PLAYLISTS, -6)
            .setVisible(LibraryTab.SONGS, false)
            .setVisible(LibraryTab.PLAYLISTS, false)

        assertThat(layout.resolveActive(LibraryTab.SONGS)).isEqualTo(LibraryTab.FOLDERS)
        assertThat(layout.resolveActive(LibraryTab.PLAYLISTS)).isEqualTo(LibraryTab.FOLDERS)
        assertThat(layout.resolveActive(LibraryTab.ALBUMS)).isEqualTo(LibraryTab.ALBUMS)
        assertThat(layout.resolveActive(null)).isEqualTo(LibraryTab.FOLDERS)
    }

    @Test
    fun moveUpAndDownReordersTabsAndStopsAtTheEnds() {
        val moved = LibraryTabLayout()
            .moveDown(LibraryTab.SONGS)
            .moveUp(LibraryTab.PLAYLISTS)
        assertThat(moved.order.take(2)).containsExactly(LibraryTab.FOLDERS, LibraryTab.SONGS).inOrder()
        assertThat(moved.order.takeLast(2)).containsExactly(LibraryTab.PLAYLISTS, LibraryTab.GENRES).inOrder()

        val atStart = moved.moveUp(LibraryTab.FOLDERS)
        assertThat(atStart.order.first()).isEqualTo(LibraryTab.FOLDERS)
        val atEnd = moved.moveDown(LibraryTab.GENRES)
        assertThat(atEnd.order.last()).isEqualTo(LibraryTab.GENRES)
    }

    @Test
    fun resetRestoresDefaultOrderAndVisibility() {
        val custom = LibraryTabLayout()
            .setVisible(LibraryTab.FOLDERS, false)
            .moveDown(LibraryTab.SONGS)
        assertThat(custom.reset()).isEqualTo(LibraryTabLayout())
    }

    @Test
    fun storedPreferencesRoundTripAndIgnoreBlankValues() {
        val custom = LibraryTabLayout()
            .move(LibraryTab.PLAYLISTS, -3)
            .setVisible(LibraryTab.GENRES, false)
            .setVisible(LibraryTab.FOLDERS, false)
        val restored = LibraryTabLayout.fromStored(
            LibraryTabCodec.encodeOrder(custom.order),
            LibraryTabCodec.encodeHidden(custom.hidden),
        )
        assertThat(restored).isEqualTo(custom.normalized())
        assertThat(LibraryTabLayout.fromStored(null, null)).isEqualTo(LibraryTabLayout())
        assertThat(LibraryTabLayout.fromStored("", "")).isEqualTo(LibraryTabLayout())
    }

    @Test
    fun backupRestoreKeepsCustomTabsAndAcceptsOlderBackupsWithoutThoseFields() {
        val custom = LibraryTabLayout()
            .moveUp(LibraryTab.GENRES)
            .setVisible(LibraryTab.ARTISTS, false)
        val restored = LibraryTabLayout.fromBackup(
            orderNames = custom.order.map { it.name },
            hiddenNames = custom.hidden.map { it.name },
        )
        assertThat(restored).isEqualTo(custom.normalized())

        val olderBackup = LibraryTabLayout.fromBackup(orderNames = null, hiddenNames = null)
        assertThat(olderBackup).isEqualTo(LibraryTabLayout())

        val unknownAndPartial = LibraryTabLayout.fromBackup(
            orderNames = listOf("PLAYLISTS", "NOT_A_TAB", "songs"),
            hiddenNames = listOf("folders", "missing"),
        )
        assertThat(unknownAndPartial.order.first()).isEqualTo(LibraryTab.PLAYLISTS)
        assertThat(unknownAndPartial.order[1]).isEqualTo(LibraryTab.SONGS)
        assertThat(unknownAndPartial.hidden).containsExactly(LibraryTab.FOLDERS)
        assertThat(unknownAndPartial.visibleTabs()).hasSize(6)
    }

    @Test
    fun backupThatHidesEveryTabStillLeavesOneVisible() {
        val restored = LibraryTabLayout.fromBackup(
            orderNames = LibraryTab.DEFAULT_ORDER.map { it.name },
            hiddenNames = LibraryTab.DEFAULT_ORDER.map { it.name },
        )
        assertThat(restored.visibleTabs()).containsExactly(LibraryTab.SONGS)
    }
}
