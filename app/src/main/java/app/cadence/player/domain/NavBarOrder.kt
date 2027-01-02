package app.cadence.player.domain

/**
 * Combined bottom-row order for library tabs and destination icons.
 * Hidden items stay in [order] but are omitted from [visible].
 */
data class NavBarOrder(
    val order: List<String> = emptyList(),
) {
    fun normalized(tabs: LibraryTabLayout, destinations: DestinationOrder): NavBarOrder {
        val known = buildList {
            tabs.normalized().order.forEach { add(tabId(it)) }
            destinations.normalized().order.forEach { add(destId(it)) }
        }
        val seen = LinkedHashSet<String>()
        order.forEach { if (it in known) seen.add(it) }
        known.forEach { seen.add(it) }
        return NavBarOrder(seen.toList())
    }

    fun visible(tabs: LibraryTabLayout, destinations: DestinationOrder): List<String> {
        val layout = normalized(tabs, destinations)
        val hiddenTabs = tabs.normalized().hidden
        val hiddenDest = destinations.normalized().hidden
        return layout.order.filter { id ->
            when {
                id.startsWith(TAB_PREFIX) -> LibraryTab.fromName(id.removePrefix(TAB_PREFIX))?.let { it !in hiddenTabs } == true
                id.startsWith(DEST_PREFIX) -> Destination.fromName(id.removePrefix(DEST_PREFIX))
                    ?.takeIf { it != Destination.SEARCH && it != Destination.LIBRARY }
                    ?.let { it !in hiddenDest } == true
                else -> false
            }
        }
    }

    fun reorderVisible(visibleOrder: List<String>, tabs: LibraryTabLayout, destinations: DestinationOrder): NavBarOrder =
        reorderShown(visibleOrder, visible(tabs, destinations).toSet(), tabs, destinations)

    fun reorderShown(
        shownOrder: List<String>,
        shown: Set<String>,
        tabs: LibraryTabLayout,
        destinations: DestinationOrder,
    ): NavBarOrder {
        val layout = normalized(tabs, destinations)
        if (shownOrder.size != shown.size || shownOrder.toSet() != shown) return layout
        if (shown.any { it !in layout.order }) return layout
        val nextShown = shownOrder.iterator()
        val next = layout.order.map { id -> if (id in shown) nextShown.next() else id }
        return NavBarOrder(next).normalized(tabs, destinations)
    }

    companion object {
        const val TAB_PREFIX = "tab:"
        const val DEST_PREFIX = "dest:"

        fun tabId(tab: LibraryTab) = TAB_PREFIX + tab.name
        fun destId(destination: Destination) = DEST_PREFIX + destination.name

        val DEFAULT_ORDER: List<String> = listOf(
            tabId(LibraryTab.FOLDERS),
            tabId(LibraryTab.ARTISTS),
            destId(Destination.SETTINGS),
            tabId(LibraryTab.SONGS),
            tabId(LibraryTab.ALBUMS),
            tabId(LibraryTab.ALBUM_ARTISTS),
            tabId(LibraryTab.GENRES),
            tabId(LibraryTab.PLAYLISTS),
            tabId(LibraryTab.AUDIOBOOKS),
            destId(Destination.QUEUES),
        )

        fun migrated(tabs: LibraryTabLayout, destinations: DestinationOrder): NavBarOrder {
            val order = if (tabs.normalized() == LibraryTabLayout() && destinations.normalized() == DestinationOrder()) {
                DEFAULT_ORDER
            } else {
                tabs.normalized().order.map { tabId(it) } + destinations.normalized().order.map { destId(it) }
            }
            return NavBarOrder(order).normalized(tabs, destinations)
        }

        fun fromStored(raw: String?, tabs: LibraryTabLayout, destinations: DestinationOrder): NavBarOrder {
            if (raw.isNullOrBlank()) return migrated(tabs, destinations)
            return NavBarOrder(raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }).normalized(tabs, destinations)
        }
    }
}

object NavBarOrderCodec {
    fun encode(order: NavBarOrder): String = order.order.joinToString(",")
}
