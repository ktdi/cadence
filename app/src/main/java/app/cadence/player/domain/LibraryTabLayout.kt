package app.cadence.player.domain

enum class LibraryTab(val label: String) {
    SONGS("Songs"),
    FOLDERS("Folders"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    ALBUM_ARTISTS("Album artists"),
    GENRES("Genres"),
    PLAYLISTS("Playlists"),
    AUDIOBOOKS("Audiobooks"),
    ;

    companion object {
        val DEFAULT_ORDER: List<LibraryTab> = listOf(
            FOLDERS,
            ARTISTS,
            SONGS,
            ALBUMS,
            ALBUM_ARTISTS,
            GENRES,
            PLAYLISTS,
            AUDIOBOOKS,
        )
        val DEFAULT_HIDDEN: Set<LibraryTab> = setOf(SONGS, ALBUMS, ALBUM_ARTISTS, GENRES, PLAYLISTS, AUDIOBOOKS)

        fun fromName(raw: String?): LibraryTab? {
            if (raw.isNullOrBlank()) return null
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
        }
    }
}

/**
 * User-customizable library tab order and visibility.
 *
 * Normalization always keeps every known tab exactly once in [order], drops unknown
 * hidden names, and guarantees at least one visible tab.
 */
data class LibraryTabLayout(
    val order: List<LibraryTab> = LibraryTab.DEFAULT_ORDER,
    val hidden: Set<LibraryTab> = LibraryTab.DEFAULT_HIDDEN,
) {
    fun normalized(): LibraryTabLayout {
        val seen = LinkedHashSet<LibraryTab>()
        order.forEach { seen.add(it) }
        LibraryTab.DEFAULT_ORDER.forEach { seen.add(it) }
        val nextOrder = seen.toList()
        val nextHidden = hidden.filter { it in seen }.toMutableSet()
        if (nextOrder.none { it !in nextHidden }) {
            nextHidden.remove(nextOrder.first())
        }
        return LibraryTabLayout(order = nextOrder, hidden = nextHidden)
    }

    fun visibleTabs(): List<LibraryTab> = normalized().let { layout ->
        layout.order.filter { it !in layout.hidden }
    }

    fun isVisible(tab: LibraryTab): Boolean = tab !in normalized().hidden

    fun canHide(tab: LibraryTab): Boolean {
        val layout = normalized()
        if (tab in layout.hidden) return false
        return layout.visibleTabs().size > 1
    }

    fun setVisible(tab: LibraryTab, visible: Boolean): LibraryTabLayout {
        val layout = normalized()
        return if (visible) {
            layout.copy(hidden = layout.hidden - tab).normalized()
        } else if (!layout.canHide(tab)) {
            layout
        } else {
            layout.copy(hidden = layout.hidden + tab).normalized()
        }
    }

    fun withVisibleOrder(visibleOrder: List<LibraryTab>): LibraryTabLayout {
        val layout = normalized()
        val visible = layout.visibleTabs()
        if (visibleOrder.size != visible.size || visibleOrder.toSet() != visible.toSet()) return layout
        val nextVisible = visibleOrder.iterator()
        val nextOrder = layout.order.map { tab ->
            if (tab in layout.hidden) tab else nextVisible.next()
        }
        return layout.copy(order = nextOrder).normalized()
    }

    fun reorderVisible(from: Int, to: Int): LibraryTabLayout {
        val visible = visibleTabs().toMutableList()
        if (from !in visible.indices || to !in visible.indices || from == to) return normalized()
        val item = visible.removeAt(from)
        visible.add(to, item)
        return withVisibleOrder(visible)
    }

    fun move(tab: LibraryTab, delta: Int): LibraryTabLayout {
        val layout = normalized()
        val from = layout.order.indexOf(tab)
        if (from < 0 || delta == 0) return layout
        val to = (from + delta).coerceIn(0, layout.order.lastIndex)
        if (from == to) return layout
        val next = layout.order.toMutableList()
        next.removeAt(from)
        next.add(to, tab)
        return layout.copy(order = next).normalized()
    }

    fun moveUp(tab: LibraryTab): LibraryTabLayout = move(tab, -1)

    fun moveDown(tab: LibraryTab): LibraryTabLayout = move(tab, 1)

    fun reset(): LibraryTabLayout = LibraryTabLayout()

    fun resolveActive(current: LibraryTab?): LibraryTab {
        val visible = visibleTabs()
        if (current != null && current in visible) return current
        return visible.first()
    }

    companion object {
        fun fromStored(orderRaw: String?, hiddenRaw: String?, blankHiddenUsesDefault: Boolean = true): LibraryTabLayout {
            val hidden = if (hiddenRaw.isNullOrBlank() && blankHiddenUsesDefault) {
                LibraryTab.DEFAULT_HIDDEN
            } else {
                LibraryTabCodec.decodeHidden(hiddenRaw)
            }
            val order = LibraryTabCodec.decodeOrder(orderRaw)
            val storedNames = orderRaw.orEmpty().split(',').map { it.trim().uppercase() }
            val migratedHidden = if (orderRaw.isNullOrBlank() || "AUDIOBOOKS" in storedNames) {
                hidden
            } else {
                hidden + LibraryTab.AUDIOBOOKS
            }
            return LibraryTabLayout(
                order = order,
                hidden = migratedHidden,
            ).normalized()
        }

        fun fromBackup(orderNames: List<String>?, hiddenNames: List<String>?): LibraryTabLayout {
            if (orderNames == null && hiddenNames == null) return LibraryTabLayout()
            return LibraryTabLayout(
                order = LibraryTabCodec.orderFromNames(orderNames),
                hidden = if (hiddenNames == null) LibraryTab.DEFAULT_HIDDEN else LibraryTabCodec.hiddenFromNames(hiddenNames),
            ).normalized()
        }
    }
}

object LibraryTabCodec {
    fun encodeOrder(order: List<LibraryTab>): String =
        LibraryTabLayout(order = order).normalized().order.joinToString(",") { it.name }

    fun encodeHidden(hidden: Set<LibraryTab>): String =
        hidden.map { it.name }.sorted().joinToString(",")

    fun decodeOrder(raw: String?): List<LibraryTab> {
        if (raw.isNullOrBlank()) return LibraryTab.DEFAULT_ORDER
        return orderFromNames(raw.split(','))
    }

    fun decodeHidden(raw: String?): Set<LibraryTab> {
        if (raw.isNullOrBlank()) return emptySet()
        return hiddenFromNames(raw.split(','))
    }

    fun orderFromNames(names: List<String>?): List<LibraryTab> {
        if (names == null) return LibraryTab.DEFAULT_ORDER
        val parsed = names.mapNotNull { LibraryTab.fromName(it) }
        return LibraryTabLayout(order = parsed).normalized().order
    }

    fun hiddenFromNames(names: List<String>?): Set<LibraryTab> {
        if (names == null) return emptySet()
        return names.mapNotNull { LibraryTab.fromName(it) }.toSet()
    }
}
