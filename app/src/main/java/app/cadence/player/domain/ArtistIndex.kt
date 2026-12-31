package app.cadence.player.domain

/**
 * A-Z section index for library lists.
 * Letters follow the names in the order they are shown, so a leading "The "
 * is kept and a track-ordered song list still jumps to the first visible match.
 */
object ArtistIndex {
    const val MIN_ITEMS_FOR_BAR = 15
    val LETTERS: List<Char> = ('A'..'Z') + '#'

    fun shouldShowBar(itemCount: Int, minimum: Int = MIN_ITEMS_FOR_BAR): Boolean =
        itemCount >= minimum

    fun sectionLetter(name: String): Char {
        val first = name.trim().firstOrNull()?.uppercaseChar() ?: return '#'
        return if (first in 'A'..'Z') first else '#'
    }

    fun firstIndexByLetter(names: List<String>): Map<Char, Int> {
        val first = LinkedHashMap<Char, Int>()
        names.forEachIndexed { index, name ->
            first.putIfAbsent(sectionLetter(name), index)
        }
        return first
    }

    fun indexForLetter(names: List<String>, letter: Char): Int? {
        if (names.isEmpty()) return null
        names.forEachIndexed { index, name ->
            if (sectionLetter(name) == letter) return index
        }
        val requestedRank = sectionRank(letter)
        names.forEachIndexed { index, name ->
            if (sectionRank(sectionLetter(name)) > requestedRank) return index
        }
        return names.lastIndex
    }

    fun jumpTargets(names: List<String>): Map<Char, Int> {
        if (names.isEmpty()) return emptyMap()
        return LETTERS.associateWith { letter -> indexForLetter(names, letter)!! }
    }

    fun gridRowForItem(itemIndex: Int, columns: Int): Int {
        val safeColumns = columns.coerceAtLeast(1)
        return itemIndex.coerceAtLeast(0) / safeColumns
    }

    fun gridScrollItemIndex(itemIndex: Int, @Suppress("UNUSED_PARAMETER") columns: Int): Int {
        // LazyVerticalGrid.scrollToItem uses the item index, not the row index.
        return itemIndex.coerceAtLeast(0)
    }

    private fun sectionRank(letter: Char): Int = when (letter) {
        '#' -> 0
        in 'A'..'Z' -> letter - 'A' + 1
        else -> 0
    }

    fun hasArtists(names: List<String>, letter: Char): Boolean =
        firstIndexByLetter(names).containsKey(letter)

    fun displayedLetters(availableHeightDp: Float, minLetterHeightDp: Float = 12f): List<Char?> {
        if (availableHeightDp <= 0f) return LETTERS.map { it }
        val needed = LETTERS.size * minLetterHeightDp
        if (availableHeightDp >= needed) return LETTERS.map { it }
        val condensed = ArrayList<Char?>()
        LETTERS.forEachIndexed { index, letter ->
            if (index % 2 == 0) condensed += letter else condensed += null
        }
        return condensed
    }

    fun letterAtOffset(displayed: List<Char?>, offsetFraction: Float): Char {
        if (displayed.isEmpty()) return '#'
        val clamped = offsetFraction.coerceIn(0f, 0.999f)
        val rawIndex = (clamped * displayed.size).toInt().coerceIn(0, displayed.lastIndex)
        displayed[rawIndex]?.let { return it }
        for (i in rawIndex until displayed.size) {
            displayed[i]?.let { return it }
        }
        for (i in rawIndex downTo 0) {
            displayed[i]?.let { return it }
        }
        return '#'
    }
}
