package app.cadence.player.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ArtistIndexTest {
    private val names = listOf(
        "2Pac",
        "ABBA",
        "Adele",
        "Queen",
        "Radiohead",
        "The Beatles",
    )

    @Test
    fun usesTheListsActualSortLetterWithoutStrippingThe() {
        assertThat(ArtistIndex.sectionLetter("The Beatles")).isEqualTo('T')
        assertThat(ArtistIndex.sectionLetter("abba")).isEqualTo('A')
        assertThat(ArtistIndex.sectionLetter("2Pac")).isEqualTo('#')
        assertThat(ArtistIndex.sectionLetter("!!!")).isEqualTo('#')
        assertThat(ArtistIndex.sectionLetter("")).isEqualTo('#')
    }

    @Test
    fun mapsLettersToTheFirstMatchingArtist() {
        assertThat(ArtistIndex.indexForLetter(names, '#')).isEqualTo(0)
        assertThat(ArtistIndex.indexForLetter(names, 'A')).isEqualTo(1)
        assertThat(ArtistIndex.indexForLetter(names, 'T')).isEqualTo(5)
        assertThat(ArtistIndex.indexForLetter(names, 'Q')).isEqualTo(3)
        assertThat(ArtistIndex.hasArtists(names, 'B')).isFalse()
    }

    @Test
    fun missingLettersSkipToTheNearestFollowingLetter() {
        assertThat(ArtistIndex.indexForLetter(names, 'B')).isEqualTo(3)
        assertThat(ArtistIndex.indexForLetter(names, 'S')).isEqualTo(5)
        assertThat(ArtistIndex.indexForLetter(names, 'Z')).isEqualTo(names.lastIndex)
        assertThat(ArtistIndex.indexForLetter(listOf("ABBA", "Queen"), '#')).isEqualTo(0)
        assertThat(ArtistIndex.indexForLetter(emptyList(), 'A')).isNull()
    }

    @Test
    fun showsTheBarOnlyWhenTheListIsLongEnough() {
        assertThat(ArtistIndex.shouldShowBar(14)).isFalse()
        assertThat(ArtistIndex.shouldShowBar(15)).isTrue()
    }

    @Test
    fun precomputesJumpTargetsForEveryLetter() {
        val targets = ArtistIndex.jumpTargets(names)
        assertThat(targets['A']).isEqualTo(1)
        assertThat(targets['B']).isEqualTo(3)
        assertThat(targets['T']).isEqualTo(5)
        assertThat(targets['#']).isEqualTo(0)
        assertThat(ArtistIndex.jumpTargets(emptyList())).isEmpty()
    }

    @Test
    fun gridJumpsUseTheItemIndexAndReportTheMatchingRow() {
        val itemIndex = ArtistIndex.indexForLetter(names, 'Q')!!
        assertThat(itemIndex).isEqualTo(3)
        assertThat(ArtistIndex.gridScrollItemIndex(itemIndex, columns = 2)).isEqualTo(3)
        assertThat(ArtistIndex.gridRowForItem(itemIndex, columns = 2)).isEqualTo(1)
        assertThat(ArtistIndex.gridRowForItem(0, columns = 2)).isEqualTo(0)
        assertThat(ArtistIndex.gridScrollItemIndex(itemIndex, columns = 2))
            .isNotEqualTo(ArtistIndex.gridRowForItem(itemIndex, columns = 2))
    }

    @Test
    fun condensesLettersWhenTheBarIsTooShort() {
        val full = ArtistIndex.displayedLetters(400f)
        assertThat(full.filterNotNull()).containsExactlyElementsIn(ArtistIndex.LETTERS).inOrder()
        val condensed = ArtistIndex.displayedLetters(180f)
        assertThat(condensed).contains('A')
        assertThat(condensed).contains(null)
        assertThat(ArtistIndex.letterAtOffset(condensed, 0f)).isEqualTo('A')
        assertThat(ArtistIndex.letterAtOffset(full, 0.99f)).isEqualTo('#')
    }
}
