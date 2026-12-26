package app.cadence.player.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LibraryScanDiffTest {
    @Test
    fun detectsAddedChangedRemovedAndUnchangedRows() {
        val cached = listOf(
            TrackFingerprint(1, dateModifiedSec = 10, sizeBytes = 100),
            TrackFingerprint(2, dateModifiedSec = 20, sizeBytes = 200),
            TrackFingerprint(3, dateModifiedSec = 30, sizeBytes = 300),
        )
        val live = listOf(
            TrackFingerprint(2, dateModifiedSec = 20, sizeBytes = 200),
            TrackFingerprint(3, dateModifiedSec = 31, sizeBytes = 300),
            TrackFingerprint(4, dateModifiedSec = 40, sizeBytes = 400),
        )

        val diff = LibraryScanDiff.diff(cached, live)

        assertThat(diff.unchanged).containsExactly(2L)
        assertThat(diff.changed).containsExactly(3L)
        assertThat(diff.added).containsExactly(4L)
        assertThat(diff.removed).containsExactly(1L)
        assertThat(diff.dirtyIds).containsExactly(3L, 4L)
        assertThat(diff.hasChanges).isTrue()
    }

    @Test
    fun identicalFingerprintsSkipRewrite() {
        val rows = listOf(
            TrackFingerprint(8, dateModifiedSec = 5, sizeBytes = 50),
            TrackFingerprint(9, dateModifiedSec = 6, sizeBytes = 60),
        )
        val diff = LibraryScanDiff.diff(rows, rows)
        assertThat(diff.hasChanges).isFalse()
        assertThat(diff.unchanged).containsExactly(8L, 9L)
        assertThat(diff.dirtyIds).isEmpty()
    }

    @Test
    fun sizeChangeMarksTrackDirtyEvenWhenTimestampMatches() {
        val diff = LibraryScanDiff.diff(
            cached = listOf(TrackFingerprint(1, 10, 100)),
            live = listOf(TrackFingerprint(1, 10, 140)),
        )
        assertThat(diff.changed).containsExactly(1L)
        assertThat(diff.hasChanges).isTrue()
    }
}
