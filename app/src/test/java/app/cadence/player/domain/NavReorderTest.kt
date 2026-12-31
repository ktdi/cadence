package app.cadence.player.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class NavReorderTest {
    @Test
    fun visibleReorderMovesOnlyVisibleTabsAndKeepsHiddenSlots() {
        val layout = LibraryTabLayout()
            .setVisible(LibraryTab.FOLDERS, false)
            .reorderVisible(from = 2, to = 0)
        assertThat(layout.visibleTabs()).containsExactly(
            LibraryTab.ARTISTS,
            LibraryTab.SONGS,
            LibraryTab.ALBUMS,
            LibraryTab.ALBUM_ARTISTS,
            LibraryTab.GENRES,
            LibraryTab.PLAYLISTS,
        ).inOrder()
        assertThat(layout.order[1]).isEqualTo(LibraryTab.FOLDERS)
        assertThat(layout.hidden).containsExactly(LibraryTab.FOLDERS)
    }

    @Test
    fun visibleReorderIgnoresOutOfRangeMoves() {
        val layout = LibraryTabLayout()
        assertThat(layout.reorderVisible(0, 0)).isEqualTo(layout)
        assertThat(layout.reorderVisible(-1, 2)).isEqualTo(layout)
        assertThat(layout.reorderVisible(1, 99)).isEqualTo(layout)
    }

    @Test
    fun destinationOrderDefaultsAndMigratesMissingOrPartialValues() {
        assertThat(DestinationOrder.fromStored(null).order).isEqualTo(Destination.DEFAULT_ORDER)
        assertThat(DestinationOrder.fromStored("").order).isEqualTo(Destination.DEFAULT_ORDER)
        assertThat(DestinationOrder.fromStored("SETTINGS,NOPE,LIBRARY").order).containsExactly(
            Destination.SETTINGS,
            Destination.LIBRARY,
            Destination.SEARCH,
            Destination.QUEUES,
        ).inOrder()
        assertThat(DestinationOrder.fromBackup(null).order).isEqualTo(Destination.DEFAULT_ORDER)
    }

    @Test
    fun destinationReorderPersistsThroughTheCodec() {
        val moved = DestinationOrder().reorder(from = 3, to = 0)
        assertThat(moved.order.first()).isEqualTo(Destination.SETTINGS)
        val restored = DestinationOrder.fromStored(DestinationOrderCodec.encode(moved))
        assertThat(restored).isEqualTo(moved)
        assertThat(moved.reorder(0, 0)).isEqualTo(moved)
    }
}
