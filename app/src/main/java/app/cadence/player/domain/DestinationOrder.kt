package app.cadence.player.domain

enum class Destination(val label: String) {
    LIBRARY("Library"),
    SEARCH("Search"),
    QUEUES("Queues"),
    SETTINGS("Settings"),
    ;

    companion object {
        val DEFAULT_ORDER: List<Destination> = entries.toList()

        fun fromName(raw: String?): Destination? {
            if (raw.isNullOrBlank()) return null
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
        }
    }
}

data class DestinationOrder(
    val order: List<Destination> = Destination.DEFAULT_ORDER,
) {
    fun normalized(): DestinationOrder {
        val seen = LinkedHashSet<Destination>()
        order.forEach { seen.add(it) }
        Destination.DEFAULT_ORDER.forEach { seen.add(it) }
        return DestinationOrder(seen.toList())
    }

    fun reorder(from: Int, to: Int): DestinationOrder {
        val layout = normalized()
        if (from !in layout.order.indices || to !in layout.order.indices || from == to) return layout
        val next = layout.order.toMutableList()
        val item = next.removeAt(from)
        next.add(to, item)
        return DestinationOrder(next).normalized()
    }

    companion object {
        fun fromStored(raw: String?): DestinationOrder {
            if (raw.isNullOrBlank()) return DestinationOrder()
            return DestinationOrder(raw.split(',').mapNotNull { Destination.fromName(it) }).normalized()
        }

        fun fromBackup(names: List<String>?): DestinationOrder {
            if (names == null) return DestinationOrder()
            return DestinationOrder(names.mapNotNull { Destination.fromName(it) }).normalized()
        }
    }
}

object DestinationOrderCodec {
    fun encode(order: DestinationOrder): String =
        order.normalized().order.joinToString(",") { it.name }
}
