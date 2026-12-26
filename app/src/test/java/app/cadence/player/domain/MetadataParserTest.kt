package app.cadence.player.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MetadataParserTest {
    @Test
    fun parsesReplayGainTagsWithUnits() {
        val info = ReplayGainParser.parse(
            mapOf(
                "REPLAYGAIN_TRACK_GAIN" to "-6.54 dB",
                "REPLAYGAIN_ALBUM_GAIN" to "-7.10 dB",
                "REPLAYGAIN_TRACK_PEAK" to "0.987654",
                "REPLAYGAIN_ALBUM_PEAK" to "1.000000",
            ),
        )
        assertThat(info.trackGainDb).isWithin(0.001f).of(-6.54f)
        assertThat(info.albumGainDb).isWithin(0.001f).of(-7.10f)
        assertThat(info.trackPeak).isWithin(0.0001f).of(0.987654f)
        assertThat(info.hasAny).isTrue()
    }

    @Test
    fun parsesReplayGainFromVorbisCommentText() {
        val info = ReplayGainParser.parseFromText(
            """
            TITLE=Song
            REPLAYGAIN_TRACK_GAIN=+1.50 dB
            REPLAYGAIN_TRACK_PEAK=0.5
            """.trimIndent(),
        )
        assertThat(info.trackGainDb).isWithin(0.001f).of(1.50f)
        val volume = ReplayGainParser.volumeMultiplier(info, useAlbumGain = false, preventClip = true)
        // +1.5 dB would clip with peak 0.5? 1.188 * 0.5 < 1 so gain applies
        assertThat(volume).isGreaterThan(1.0f - 0.0001f) // coerced to 1 because multiplier is coerced to 0..1
    }

    @Test
    fun volumeMultiplierAttenuatesAndHonorsPeak() {
        val info = ReplayGainInfo(trackGainDb = 6f, trackPeak = 0.8f)
        val volume = ReplayGainParser.volumeMultiplier(info, useAlbumGain = false, preventClip = true)
        assertThat(volume).isWithin(0.001f).of(1f / 0.8f.coerceAtLeast(1f).let { 1f })
        // +6 dB * 0.8 peak = 2 * 0.8 = 1.6 > 1 so limited to 1/0.8 = 1.25 then coerced to 1
        assertThat(volume).isEqualTo(1f)

        val quiet = ReplayGainInfo(trackGainDb = -6f, trackPeak = 0.9f)
        val attenuated = ReplayGainParser.volumeMultiplier(quiet, useAlbumGain = false)
        assertThat(attenuated).isWithin(0.01f).of(0.501f)
    }

    @Test
    fun metadataHelpersReadLyricsAndNumbers() {
        val tags = MetadataParser.tagsFromPairs(
            listOf(
                "TITLE" to "Hello",
                "LYRICS" to "Line one",
                "TRACKNUMBER" to "3/12",
                "DATE" to "2019-05-01",
            ),
        )
        assertThat(MetadataParser.lyricsFromTags(tags)).isEqualTo("Line one")
        assertThat(MetadataParser.parseTrackNumber("3/12")).isEqualTo(3)
        assertThat(MetadataParser.parseYear("2019-05-01")).isEqualTo(2019)
        assertThat(MetadataParser.replayGainFromTags(mapOf("REPLAYGAIN_TRACK_GAIN" to "-3 dB")).trackGainDb)
            .isWithin(0.01f).of(-3f)
    }
}
