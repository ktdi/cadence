package app.cadence.player.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class NavReorderTest {
    @Test
    fun visibleReorderMovesOnlyVisibleTabsAndKeepsHiddenSlots() {
        val layout = LibraryTabLayout(hidden = emptySet())
            .setVisible(LibraryTab.FOLDERS, false)
            .reorderVisible(from = 2, to = 0)
        assertThat(layout.visibleTabs()).containsExactly(
            LibraryTab.ALBUMS,
            LibraryTab.ARTISTS,
            LibraryTab.SONGS,
            LibraryTab.ALBUM_ARTISTS,
            LibraryTab.GENRES,
            LibraryTab.PLAYLISTS,
            LibraryTab.AUDIOBOOKS,
        ).inOrder()
        assertThat(layout.order.first()).isEqualTo(LibraryTab.FOLDERS)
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
            Destination.SEARCH,
            Destination.QUEUES,
        ).inOrder()
        assertThat(DestinationOrder.fromStored("SETTINGS,NOPE,LIBRARY").order).doesNotContain(Destination.LIBRARY)
        assertThat(DestinationOrder.fromBackup(null).order).isEqualTo(Destination.DEFAULT_ORDER)
    }

    @Test
    fun destinationReorderPersistsThroughTheCodec() {
        val moved = DestinationOrder().reorder(from = 1, to = 0)
        assertThat(moved.order.first()).isEqualTo(Destination.SETTINGS)
        val restored = DestinationOrder.fromStored(DestinationOrderCodec.encode(moved))
        assertThat(restored).isEqualTo(moved)
        assertThat(moved.reorder(0, 0)).isEqualTo(moved)
    }

    @Test
    fun searchAndQueuesCanHideButSettingsStaysVisible() {
        val hidden = DestinationOrder()
            .setVisible(Destination.SEARCH, false)
            .setVisible(Destination.QUEUES, false)
            .setVisible(Destination.LIBRARY, false)
            .setVisible(Destination.SETTINGS, false)
        assertThat(hidden.visible()).containsExactly(Destination.SETTINGS)
        assertThat(hidden.order).doesNotContain(Destination.LIBRARY)
        assertThat(DestinationOrder.fromStored(null, null).visible()).containsExactly(
            Destination.SEARCH,
            Destination.SETTINGS,
        ).inOrder()
        assertThat(DestinationOrder().visible()).containsExactly(Destination.SEARCH, Destination.SETTINGS).inOrder()
        val restored = DestinationOrder.fromStored(
            DestinationOrderCodec.encode(hidden),
            DestinationOrderCodec.encodeHidden(hidden.hidden),
        )
        assertThat(restored.hidden).containsExactly(Destination.SEARCH, Destination.QUEUES)
    }
}
