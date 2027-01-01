package app.cadence.player.domain

enum class Destination(val label: String) {
    LIBRARY("Library"),
    SEARCH("Search"),
    QUEUES("Queues"),
    SETTINGS("Settings"),
    ;

    companion object {
        val DEFAULT_ORDER: List<Destination> = listOf(SEARCH, SETTINGS, QUEUES)
        val DEFAULT_HIDDEN: Set<Destination> = setOf(QUEUES)

        fun fromName(raw: String?): Destination? {
            if (raw.isNullOrBlank()) return null
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
        }
    }
}

data class DestinationOrder(
    val order: List<Destination> = Destination.DEFAULT_ORDER,
    val hidden: Set<Destination> = Destination.DEFAULT_HIDDEN,
) {
    fun normalized(): DestinationOrder {
        val seen = LinkedHashSet<Destination>()
        order.forEach { if (it != Destination.LIBRARY) seen.add(it) }
        Destination.DEFAULT_ORDER.forEach { seen.add(it) }
        val nextHidden = hidden.filter { it == Destination.SEARCH || it == Destination.QUEUES }.toSet()
        return DestinationOrder(seen.toList(), nextHidden)
    }

    fun visible(): List<Destination> = normalized().let { layout ->
        layout.order.filter { it !in layout.hidden }
    }

    fun isVisible(destination: Destination): Boolean = destination !in normalized().hidden

    fun setVisible(destination: Destination, visible: Boolean): DestinationOrder {
        val layout = normalized()
        if (destination != Destination.SEARCH && destination != Destination.QUEUES) return layout
        val nextHidden = if (visible) layout.hidden - destination else layout.hidden + destination
        return layout.copy(hidden = nextHidden).normalized()
    }

    fun reorder(from: Int, to: Int): DestinationOrder {
        val layout = normalized()
        if (from !in layout.order.indices || to !in layout.order.indices || from == to) return layout
        val next = layout.order.toMutableList()
        val item = next.removeAt(from)
        next.add(to, item)
        return layout.copy(order = next).normalized()
    }

    fun reorderVisible(visibleOrder: List<Destination>): DestinationOrder {
        val layout = normalized()
        val visible = layout.visible()
        if (visibleOrder.size != visible.size || visibleOrder.toSet() != visible.toSet()) return layout
        val nextVisible = visibleOrder.iterator()
        val nextOrder = layout.order.map { destination ->
            if (destination in layout.hidden) destination else nextVisible.next()
        }
        return layout.copy(order = nextOrder).normalized()
    }

    companion object {
        fun fromStored(raw: String?, hiddenRaw: String? = null): DestinationOrder {
            val order = if (raw.isNullOrBlank()) {
                Destination.DEFAULT_ORDER
            } else {
                raw.split(',').mapNotNull { Destination.fromName(it) }
            }
            val hidden = if (hiddenRaw.isNullOrBlank()) {
                Destination.DEFAULT_HIDDEN
            } else {
                hiddenRaw.split(',').mapNotNull { Destination.fromName(it) }.toSet()
            }
            return DestinationOrder(order, hidden).normalized()
        }

        fun fromBackup(names: List<String>?, hiddenNames: List<String>? = null): DestinationOrder {
            if (names == null && hiddenNames == null) return DestinationOrder()
            return DestinationOrder(
                order = names?.mapNotNull { Destination.fromName(it) } ?: Destination.DEFAULT_ORDER,
                hidden = hiddenNames?.mapNotNull { Destination.fromName(it) }?.toSet() ?: Destination.DEFAULT_HIDDEN,
            ).normalized()
        }
    }
}

object DestinationOrderCodec {
    fun encode(order: DestinationOrder): String =
        order.normalized().order.joinToString(",") { it.name }

    fun encodeHidden(hidden: Set<Destination>): String =
        hidden.filter { it == Destination.SEARCH || it == Destination.QUEUES }
            .map { it.name }
            .sorted()
            .joinToString(",")
}
