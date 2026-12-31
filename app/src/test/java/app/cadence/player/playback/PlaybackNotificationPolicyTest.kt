package app.cadence.player.playback

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PlaybackNotificationPolicyTest {
    @Test
    fun compactViewKeepsPreviousPlayAndNext() {
        assertThat(PlaybackNotificationPolicy.COMPACT_ACTIONS)
            .containsExactly("previous", "play_pause", "next")
            .inOrder()
    }

    @Test
    fun truncatesLongTitleAndArtistForSmallNotifications() {
        val title = PlaybackNotificationPolicy.title("A very long song title that would overflow a compact notification")
        val artist = PlaybackNotificationPolicy.artist("An extremely long artist name that should be shortened")
        assertThat(title.length).isAtMost(PlaybackNotificationPolicy.TITLE_MAX_CHARS)
        assertThat(artist.length).isAtMost(PlaybackNotificationPolicy.ARTIST_MAX_CHARS)
        assertThat(title).endsWith("…")
        assertThat(artist).endsWith("…")
        assertThat(PlaybackNotificationPolicy.title("  ")).isEqualTo("Cadence")
        assertThat(PlaybackNotificationPolicy.artist(null)).isEqualTo("Unknown artist")
    }

    @Test
    fun capsNotificationArtworkAtACompactSize() {
        assertThat(PlaybackNotificationPolicy.artworkSizePx(1024)).isEqualTo(256)
        assertThat(PlaybackNotificationPolicy.artworkSizePx(32)).isEqualTo(96)
        assertThat(PlaybackNotificationPolicy.ARTWORK_PX).isEqualTo(256)
    }
}
