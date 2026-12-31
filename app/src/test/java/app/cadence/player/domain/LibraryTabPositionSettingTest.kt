package app.cadence.player.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LibraryTabPositionSettingTest {
    @Test
    fun defaultsToTopAndParsesBottom() {
        assertThat(LibraryTabPositionSetting.parse(null)).isEqualTo(LibraryTabPosition.TOP)
        assertThat(LibraryTabPositionSetting.parse("")).isEqualTo(LibraryTabPosition.TOP)
        assertThat(LibraryTabPositionSetting.parse("bottom")).isEqualTo(LibraryTabPosition.BOTTOM)
        assertThat(LibraryTabPositionSetting.parse("TOP")).isEqualTo(LibraryTabPosition.TOP)
        assertThat(LibraryTabPositionSetting.parse("side")).isEqualTo(LibraryTabPosition.TOP)
    }

    @Test
    fun restoreKeepsCurrentPositionWhenBackupOmitsTheField() {
        assertThat(
            LibraryTabPositionSetting.restore(
                current = LibraryTabPosition.BOTTOM,
                raw = null,
                present = false,
            ),
        ).isEqualTo(LibraryTabPosition.BOTTOM)
    }

    @Test
    fun restoreAppliesBackupValueWhenPresent() {
        assertThat(
            LibraryTabPositionSetting.restore(
                current = LibraryTabPosition.TOP,
                raw = "BOTTOM",
                present = true,
            ),
        ).isEqualTo(LibraryTabPosition.BOTTOM)
    }
}
