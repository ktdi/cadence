package app.cadence.player.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LrcParserTest {
    @Test
    fun parsesStandardTimestampsAndMetadata() {
        val lrc = """
            [ti:Example]
            [ar:Artist]
            [al:Album]
            [offset:120]
            [00:01.00]First line
            [00:04.50]Second line
            [00:08.125]Third line
        """.trimIndent()

        val doc = LrcParser.parse(lrc)
        assertThat(doc.synced).isTrue()
        assertThat(doc.title).isEqualTo("Example")
        assertThat(doc.artist).isEqualTo("Artist")
        assertThat(doc.album).isEqualTo("Album")
        assertThat(doc.offsetMs).isEqualTo(120L)
        assertThat(doc.lines).hasSize(3)
        assertThat(doc.lines[0].timeMs).isEqualTo(1000L)
        assertThat(doc.lines[1].timeMs).isEqualTo(4500L)
        assertThat(doc.lines[2].timeMs).isEqualTo(8125L)
        assertThat(doc.lines[1].text).isEqualTo("Second line")
    }

    @Test
    fun expandsMultipleTimestampsOnOneLine() {
        val doc = LrcParser.parse("[00:01.00][00:10.00]Chorus")
        assertThat(doc.lines.map { it.timeMs }).containsExactly(1000L, 10_000L).inOrder()
        assertThat(doc.lines.map { it.text }.toSet()).containsExactly("Chorus")
    }

    @Test
    fun unsyncedLyricsBecomePlainLines() {
        val doc = LrcParser.parse("Hello\nWorld")
        assertThat(doc.synced).isFalse()
        assertThat(doc.lines.map { it.text }).containsExactly("Hello", "World").inOrder()
    }

    @Test
    fun synchronizerHighlightsActiveLineAndAppliesOffset() {
        val doc = LrcParser.parse(
            """
            [00:00.00]A
            [00:05.00]B
            [00:10.00]C
            """.trimIndent(),
        )
        assertThat(LrcSynchronizer.activeIndex(doc, 0)).isEqualTo(0)
        assertThat(LrcSynchronizer.activeIndex(doc, 4999)).isEqualTo(0)
        assertThat(LrcSynchronizer.activeIndex(doc, 5000)).isEqualTo(1)
        assertThat(LrcSynchronizer.activeIndex(doc, 4000, userOffsetMs = 1000)).isEqualTo(1)
        assertThat(LrcSynchronizer.seekPositionForLine(doc, 2)).isEqualTo(10_000L)
    }

    @Test
    fun serializeRoundTripKeepsLines() {
        val original = LrcParser.parse("[00:01.20]Hello\n[00:02.00]World")
        val again = LrcParser.parse(LrcParser.serialize(original))
        assertThat(again.lines.map { it.text }).containsExactly("Hello", "World").inOrder()
        assertThat(again.lines[0].timeMs).isEqualTo(1200L)
    }
}
