package app.cadence.player.ui.layout

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LayoutMetricsTest {
    @Test
    fun classifiesThreeInchDapAsExtraCompact() {
        val metrics = CadenceLayout.metrics(280f, 480f)
        assertThat(metrics.widthTier).isEqualTo(WidthTier.EXTRA_COMPACT)
        assertThat(metrics.heightTier).isEqualTo(HeightTier.EXTRA_SHORT)
        assertThat(metrics.density).isEqualTo(DensityTier.EXTRA_COMPACT)
        assertThat(metrics.albumGridColumns).isEqualTo(2)
    }

    @Test
    fun classifiesFourInchPhoneAsCompact() {
        val metrics = CadenceLayout.metrics(360f, 640f)
        assertThat(metrics.widthTier).isEqualTo(WidthTier.COMPACT)
        assertThat(metrics.heightTier).isEqualTo(HeightTier.REGULAR)
        assertThat(metrics.density).isEqualTo(DensityTier.COMPACT)
        assertThat(metrics.albumGridColumns).isEqualTo(2)
    }

    @Test
    fun keepsTallSixInchPhoneRegular() {
        val metrics = CadenceLayout.metrics(411f, 891f)
        assertThat(metrics.widthTier).isEqualTo(WidthTier.REGULAR)
        assertThat(metrics.heightTier).isEqualTo(HeightTier.TALL)
        assertThat(metrics.density).isEqualTo(DensityTier.REGULAR)
        assertThat(metrics.nowPlayingArtMax).isGreaterThan(300f)
        assertThat(metrics.showMiniPlayerOpenLabel).isTrue()
    }

    @Test
    fun shortFourInchPanelUsesCompactDensity() {
        val metrics = CadenceLayout.metrics(320f, 534f)
        assertThat(metrics.widthTier).isEqualTo(WidthTier.COMPACT)
        assertThat(metrics.heightTier).isEqualTo(HeightTier.SHORT)
        assertThat(metrics.density).isEqualTo(DensityTier.COMPACT)
    }

    @Test
    fun landscapeCompactViewportUsesHorizontalNowPlaying() {
        val metrics = CadenceLayout.metrics(640f, 360f)
        assertThat(metrics.useHorizontalNowPlaying).isTrue()
        assertThat(metrics.nowPlayingArtSizeDp()).isAtMost(168f)
        assertThat(metrics.nowPlayingArtSizeDp()).isAtMost(metrics.heightDp)
    }

    @Test
    fun nowPlayingArtShrinksOnShortScreensAndFitsChrome() {
        val threeInch = CadenceLayout.metrics(280f, 480f)
        val fourInch = CadenceLayout.metrics(360f, 640f)
        val sixInch = CadenceLayout.metrics(411f, 891f)

        val threeArt = threeInch.nowPlayingArtSizeDp()
        val fourArt = fourInch.nowPlayingArtSizeDp()
        val sixArt = sixInch.nowPlayingArtSizeDp()

        assertThat(threeArt).isLessThan(fourArt)
        assertThat(fourArt).isLessThan(sixArt)
        assertThat(threeArt).isAtMost(threeInch.widthDp - threeInch.nowPlayingHorizontalPadding * 2f)
        assertThat(fourArt).isAtMost(fourInch.widthDp - fourInch.nowPlayingHorizontalPadding * 2f)
        assertThat(threeInch.nowPlayingPortraitFits()).isTrue()
        assertThat(fourInch.nowPlayingPortraitFits()).isTrue()
        assertThat(sixInch.nowPlayingPortraitFits()).isTrue()
        assertThat(threeArt + threeInch.nowPlayingReservedChromeDp()).isAtMost(480.5f)
        assertThat(fourArt + fourInch.nowPlayingReservedChromeDp()).isAtMost(640.5f)
    }

    @Test
    fun extraCompactThreeInchStillFitsVeryShortPortrait() {
        val metrics = CadenceLayout.metrics(280f, 456f)
        assertThat(metrics.density).isEqualTo(DensityTier.EXTRA_COMPACT)
        assertThat(metrics.nowPlayingPortraitFits()).isTrue()
        assertThat(metrics.nowPlayingArtSizeDp()).isAtLeast(96f)
    }

    @Test
    fun compactDimensAreTighterThanRegular() {
        val compact = CadenceLayout.metrics(320f, 568f)
        val regular = CadenceLayout.metrics(411f, 891f)
        assertThat(compact.screenPadding).isLessThan(regular.screenPadding)
        assertThat(compact.trackArtSize).isLessThan(regular.trackArtSize)
        assertThat(compact.miniPlayerArt).isLessThan(regular.miniPlayerArt)
        assertThat(compact.topBarHeight).isLessThan(regular.topBarHeight)
        assertThat(compact.playButtonSize).isLessThan(regular.playButtonSize)
        assertThat(compact.listVerticalPadding).isLessThan(regular.listVerticalPadding)
        assertThat(compact.showMiniPlayerOpenLabel).isFalse()
        assertThat(regular.showMiniPlayerOpenLabel).isTrue()
        assertThat(compact.navBarHeight).isLessThan(regular.navBarHeight)
        assertThat(regular.navBarHeight).isLessThan(80f)
        assertThat(compact.libraryTabRowHeight).isLessThan(regular.libraryTabRowHeight)
        assertThat(regular.libraryTabRowHeight).isLessThan(48f)
        assertThat(compact.floatingNavButtonSize).isAtLeast(40f)
        assertThat(regular.floatingNavButtonSize).isAtMost(48f)
        assertThat(compact.searchIconSize).isAtLeast(40f)
        assertThat(regular.searchIconSize).isAtMost(44f)
        assertThat(compact.controlLineHeight(hasPlayer = true, hasSearch = true))
            .isEqualTo(compact.miniPlayerBarHeight)
        assertThat(compact.controlLineHeight(hasPlayer = false, hasSearch = true))
            .isEqualTo(compact.searchIconSize)
        assertThat(compact.controlLineHeight(hasPlayer = true, hasSearch = true, searchExpanded = true))
            .isEqualTo(maxOf(compact.miniPlayerBarHeight, compact.inListSearchHeight))
    }

    @Test
    fun floatingNavButtonsKeepTouchTargetsAndClearTheIndexBar() {
        val threeInch = CadenceLayout.metrics(280f, 480f)
        val fourInch = CadenceLayout.metrics(360f, 640f)
        val landscape = CadenceLayout.metrics(640f, 360f)
        listOf(threeInch, fourInch, landscape).forEach { metrics ->
            assertThat(metrics.floatingNavButtonSize).isAtLeast(40f)
            assertThat(metrics.floatingNavButtonSize).isAtMost(48f)
            assertThat(metrics.floatingNavGlyphSize).isAtLeast(20f)
            assertThat(metrics.floatingNavGlyphSize).isAtMost(22f)
            assertThat(metrics.floatingNavColumnHeight).isEqualTo(
                metrics.floatingNavButtonSize * 4f + metrics.floatingNavSpacing * 3f,
            )
            assertThat(metrics.floatingNavListClearance).isGreaterThan(0f)
        }
        assertThat(landscape.floatingNavColumnHeight).isLessThan(landscape.heightDp)
        assertThat(threeInch.libraryTabsOnBottom(280f, tabCount = 7)).isLessThan(7)
        assertThat(landscape.libraryTabsOnBottom(640f, tabCount = 7)).isEqualTo(7)
        assertThat(threeInch.libraryTabsOnBottom(280f, tabCount = 7) + 5)
            .isAtMost(threeInch.bottomIconCapacity(280f) + 1)
    }

    @Test
    fun compactBottomChromeStaysShortOnThreeAndFourInchScreens() {
        val threeInch = CadenceLayout.metrics(280f, 480f)
        val fourInch = CadenceLayout.metrics(360f, 640f)
        assertThat(threeInch.navBarHeight).isAtMost(52f)
        assertThat(fourInch.navBarHeight).isAtMost(56f)
        assertThat(threeInch.libraryTabRowHeight).isAtMost(34f)
        assertThat(fourInch.libraryTabRowHeight).isAtMost(38f)
        assertThat(threeInch.settingsTabRowMinHeight).isAtLeast(44f)
    }

    @Test
    fun tabletWidthUsesMoreGridColumns() {
        assertThat(CadenceLayout.metrics(840f, 1280f).albumGridColumns).isEqualTo(4)
        assertThat(CadenceLayout.metrics(720f, 1280f).albumGridColumns).isEqualTo(3)
        assertThat(CadenceLayout.metrics(600f, 960f).albumGridColumns).isEqualTo(3)
        assertThat(CadenceLayout.metrics(280f, 480f).albumGridColumns).isEqualTo(2)
    }

    @Test
    fun clampsNonPositiveWindowSizes() {
        val metrics = CadenceLayout.metrics(0f, -10f)
        assertThat(metrics.widthDp).isEqualTo(1f)
        assertThat(metrics.heightDp).isEqualTo(1f)
        assertThat(metrics.nowPlayingArtSizeDp()).isGreaterThan(0f)
    }
}
