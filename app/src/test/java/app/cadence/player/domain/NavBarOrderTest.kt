package app.cadence.player.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class NavBarOrderTest {
    @Test
    fun missingStoredOrderMigratesTabsThenDestinations() {
        val migrated = NavBarOrder.fromStored(null, LibraryTabLayout(), DestinationOrder())
        assertThat(migrated.order.first()).isEqualTo(NavBarOrder.tabId(LibraryTab.SONGS))
        assertThat(migrated.order).contains(NavBarOrder.destId(Destination.LIBRARY))
        assertThat(migrated.order.indexOf(NavBarOrder.tabId(LibraryTab.PLAYLISTS)))
            .isLessThan(migrated.order.indexOf(NavBarOrder.destId(Destination.LIBRARY)))
    }

    @Test
    fun visibleOrderCanMixTabsAndDestinationsAndKeepsHiddenSlots() {
        val tabs = LibraryTabLayout().setVisible(LibraryTab.FOLDERS, false)
        val destinations = DestinationOrder().setVisible(Destination.SEARCH, false)
        val base = NavBarOrder.migrated(tabs, destinations)
        val visible = base.visible(tabs, destinations).toMutableList()
        val library = NavBarOrder.destId(Destination.LIBRARY)
        visible.remove(library)
        visible.add(0, library)
        val moved = base.reorderVisible(visible, tabs, destinations)
        assertThat(moved.visible(tabs, destinations).first()).isEqualTo(library)
        assertThat(moved.order).contains(NavBarOrder.tabId(LibraryTab.FOLDERS))
        assertThat(moved.visible(tabs, destinations)).doesNotContain(NavBarOrder.tabId(LibraryTab.FOLDERS))
        assertThat(moved.visible(tabs, destinations)).doesNotContain(NavBarOrder.destId(Destination.SEARCH))
    }

    @Test
    fun storedRoundTripDropsUnknownIdsAndRestoresMissingOnes() {
        val stored = NavBarOrder.fromStored(
            "dest:SETTINGS,tab:NOPE,tab:SONGS",
            LibraryTabLayout(),
            DestinationOrder(),
        )
        assertThat(stored.order.first()).isEqualTo(NavBarOrder.destId(Destination.SETTINGS))
        assertThat(stored.order).contains(NavBarOrder.tabId(LibraryTab.FOLDERS))
        assertThat(stored.order).doesNotContain("tab:NOPE")
        val encoded = NavBarOrderCodec.encode(stored)
        assertThat(NavBarOrder.fromStored(encoded, LibraryTabLayout(), DestinationOrder())).isEqualTo(stored)
    }

    @Test
    fun destinationOnlyReorderLeavesLibraryTabSlotsInPlace() {
        val base = NavBarOrder.migrated(LibraryTabLayout(), DestinationOrder())
        val destinations = base.visible(LibraryTabLayout(), DestinationOrder()).filter { it.startsWith(NavBarOrder.DEST_PREFIX) }
        val moved = destinations.toMutableList().also {
            val first = it.removeAt(0)
            it.add(first)
        }
        val next = base.reorderShown(moved, moved.toSet(), LibraryTabLayout(), DestinationOrder())
        assertThat(next.order.filter { it.startsWith(NavBarOrder.TAB_PREFIX) })
            .isEqualTo(base.order.filter { it.startsWith(NavBarOrder.TAB_PREFIX) })
        assertThat(next.visible(LibraryTabLayout(), DestinationOrder()).filter { it.startsWith(NavBarOrder.DEST_PREFIX) })
            .isEqualTo(moved)
    }
}
