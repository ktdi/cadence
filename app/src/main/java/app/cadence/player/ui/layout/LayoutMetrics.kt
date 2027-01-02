package app.cadence.player.ui.layout

/**
 * Width buckets for compact DAPs, mini phones, and standard handsets.
 *
 * Extra-compact covers ~3" panels around 280–320 dp wide. Compact covers
 * ~4" phones around 320–399 dp. Regular keeps 6"+ phones spacious.
 */
enum class WidthTier {
    EXTRA_COMPACT,
    COMPACT,
    REGULAR,
    EXPANDED,
}

/**
 * Height buckets so short 3–4" portrait panels can shrink chrome even when
 * width looks like a small phone.
 */
enum class HeightTier {
    EXTRA_SHORT,
    SHORT,
    REGULAR,
    TALL,
}

enum class DensityTier {
    EXTRA_COMPACT,
    COMPACT,
    REGULAR,
}

/**
 * Pure, JVM-testable layout numbers in dp. Compose screens convert these with `.dp`.
 */
data class CadenceLayoutMetrics(
    val widthDp: Float,
    val heightDp: Float,
    val widthTier: WidthTier,
    val heightTier: HeightTier,
    val density: DensityTier,
) {
    val isExtraCompact: Boolean get() = density == DensityTier.EXTRA_COMPACT
    val isCompact: Boolean get() = density != DensityTier.REGULAR
    val isLandscape: Boolean get() = widthDp > heightDp
    val useHorizontalNowPlaying: Boolean
        get() = heightTier == HeightTier.EXTRA_SHORT || (isLandscape && heightDp < 520f)

    val screenPadding: Float
        get() = when (density) {
            DensityTier.EXTRA_COMPACT -> 8f
            DensityTier.COMPACT -> 12f
            DensityTier.REGULAR -> 16f
        }

    val listHorizontalPadding: Float
        get() = when (density) {
            DensityTier.EXTRA_COMPACT -> 8f
            DensityTier.COMPACT -> 12f
            DensityTier.REGULAR -> 16f
        }

    val listVerticalPadding: Float
        get() = when (density) {
            DensityTier.EXTRA_COMPACT -> 4f
            DensityTier.COMPACT -> 6f
            DensityTier.REGULAR -> 8f
        }

    val trackArtSize: Float
        get() = when (density) {
            DensityTier.EXTRA_COMPACT -> 40f
            DensityTier.COMPACT -> 44f
            DensityTier.REGULAR -> 52f
        }

    val trackArtCorner: Float
        get() = if (isCompact) 8f else 12f

    val miniPlayerArt: Float
        get() = when (density) {
            DensityTier.EXTRA_COMPACT -> 36f
            DensityTier.COMPACT -> 40f
            DensityTier.REGULAR -> 48f
        }

    val miniPlayerPadding: Float
        get() = when (density) {
            DensityTier.EXTRA_COMPACT -> 6f
            DensityTier.COMPACT -> 8f
            DensityTier.REGULAR -> 10f
        }

    val miniPlayerButton: Float
        get() = if (isExtraCompact) 40f else 48f

    val miniPlayerHeight: Float
        get() = maxOf(miniPlayerArt, miniPlayerButton) + miniPlayerPadding * 2f + 2f

    val searchIconSize: Float
        get() = when (density) {
            DensityTier.EXTRA_COMPACT -> 44f
            DensityTier.COMPACT -> 44f
            DensityTier.REGULAR -> 48f
        }

    val miniPlayerBarHeight: Float
        get() = when (density) {
            DensityTier.EXTRA_COMPACT -> 52f
            DensityTier.COMPACT -> 54f
            DensityTier.REGULAR -> 56f
        }

    val miniPlayerGlyphSize: Float
        get() = if (isCompact) 24f else 26f

    val miniPlayerTransportSize: Float
        get() = 44f

    val miniPlayerBarArt: Float
        get() = miniPlayerBarHeight - 12f

    fun controlLineHeight(hasPlayer: Boolean, hasSearch: Boolean, searchExpanded: Boolean = false): Float {
        val player = if (hasPlayer) miniPlayerBarHeight else 0f
        val search = when {
            searchExpanded -> inListSearchHeight
            hasSearch -> searchIconSize
            else -> 0f
        }
        return maxOf(player, search)
    }

    val showMiniPlayerOpenLabel: Boolean get() = density == DensityTier.REGULAR

    val topBarHeight: Float
        get() = when (density) {
            DensityTier.EXTRA_COMPACT -> 48f
            DensityTier.COMPACT -> 52f
            DensityTier.REGULAR -> 64f
        }

    val tabEdgePadding: Float
        get() = when (density) {
            DensityTier.EXTRA_COMPACT -> 4f
            DensityTier.COMPACT -> 8f
            DensityTier.REGULAR -> 12f
        }

    val libraryTabRowHeight: Float
        get() = when (density) {
            DensityTier.EXTRA_COMPACT -> 34f
            DensityTier.COMPACT -> 38f
            DensityTier.REGULAR -> 42f
        }

    val inListSearchHeight: Float
        get() = when (density) {
            DensityTier.EXTRA_COMPACT -> 34f
            DensityTier.COMPACT -> 36f
            DensityTier.REGULAR -> 40f
        }

    val searchScopeWidth: Float
        get() = when (density) {
            DensityTier.EXTRA_COMPACT -> 76f
            DensityTier.COMPACT -> 84f
            DensityTier.REGULAR -> 96f
        }

    val navBarHeight: Float
        get() = when (density) {
            DensityTier.EXTRA_COMPACT -> 52f
            DensityTier.COMPACT -> 56f
            DensityTier.REGULAR -> 64f
        }

    val floatingNavButtonSize: Float
        get() = if (isCompact) 44f else 48f

    val floatingNavGlyphSize: Float
        get() = if (isCompact) 24f else 26f

    val floatingNavSpacing: Float
        get() = if (isCompact) 2f else 4f

    val floatingNavColumnHeight: Float
        get() = floatingNavButtonSize * 4f + floatingNavSpacing * 3f

    val floatingNavListClearance: Float
        get() = 16f

    fun bottomIconCapacity(availableWidthDp: Float): Int =
        (availableWidthDp / floatingNavButtonSize).toInt().coerceAtLeast(0)

    fun libraryTabsOnBottom(
        availableWidthDp: Float,
        tabCount: Int,
        dividerDp: Float = 8f,
        destinationCount: Int = 4,
    ): Int {
        val reserved = floatingNavButtonSize * destinationCount + dividerDp
        val remaining = (availableWidthDp - reserved).coerceAtLeast(0f)
        return minOf(tabCount, (remaining / floatingNavButtonSize).toInt().coerceAtLeast(0))
    }

    val navBarIconSize: Float
        get() = when (density) {
            DensityTier.EXTRA_COMPACT -> 20f
            DensityTier.COMPACT -> 22f
            DensityTier.REGULAR -> 22f
        }

    val navBarVerticalPadding: Float
        get() = when (density) {
            DensityTier.EXTRA_COMPACT -> 2f
            DensityTier.COMPACT -> 3f
            DensityTier.REGULAR -> 4f
        }

    val settingsTabRowMinHeight: Float
        get() = if (isExtraCompact) 44f else 48f

    val nowPlayingHorizontalPadding: Float
        get() = when (density) {
            DensityTier.EXTRA_COMPACT -> 10f
            DensityTier.COMPACT -> 14f
            DensityTier.REGULAR -> 20f
        }

    val nowPlayingVerticalPadding: Float
        get() = when (density) {
            DensityTier.EXTRA_COMPACT -> 4f
            DensityTier.COMPACT -> 8f
            DensityTier.REGULAR -> 12f
        }

    val nowPlayingArtMin: Float
        get() = when (density) {
            DensityTier.EXTRA_COMPACT -> 84f
            DensityTier.COMPACT -> 112f
            DensityTier.REGULAR -> 196f
        }

    val nowPlayingArtMax: Float
        get() = when {
            useHorizontalNowPlaying -> 168f
            density == DensityTier.EXTRA_COMPACT -> 164f
            density == DensityTier.COMPACT -> 216f
            else -> 300f
        }

    val nowPlayingArtCorner: Float
        get() = if (isCompact) 16f else 28f

    val playButtonSize: Float
        get() = when (density) {
            DensityTier.EXTRA_COMPACT -> 52f
            DensityTier.COMPACT -> 60f
            DensityTier.REGULAR -> 72f
        }

    val playIconSize: Float
        get() = if (isCompact) 28f else 36f

    val skipIconSize: Float
        get() = if (isCompact) 28f else 36f

    val transportSpacing: Float
        get() = if (isExtraCompact) 4f else if (isCompact) 8f else 12f

    val actionIconSize: Float
        get() = if (isExtraCompact) 40f else 48f

    val albumGridColumns: Int
        get() = when {
            widthDp >= 840f -> 4
            widthDp >= 600f -> 3
            else -> 2
        }

    val artistGridColumns: Int
        get() = albumGridColumns

    val lyricsActiveSp: Float
        get() = when (density) {
            DensityTier.EXTRA_COMPACT -> 18f
            DensityTier.COMPACT -> 20f
            DensityTier.REGULAR -> 22f
        }

    val lyricsInactiveSp: Float
        get() = when (density) {
            DensityTier.EXTRA_COMPACT -> 14f
            DensityTier.COMPACT -> 15f
            DensityTier.REGULAR -> 16f
        }

    val searchLabel: String
        get() = if (isCompact) "Search library" else "Search songs, albums, artists, folders, genres"

    val compactSelectionActions: Boolean get() = isCompact

    /**
     * Vertical space reserved for Now Playing chrome besides album art, in portrait.
     * Used to size artwork so transport, seek, and actions stay on screen.
     */
    fun nowPlayingReservedChromeDp(includeExpandedPanels: Boolean = false): Float {
        val header = topBarHeight
        val metadata = when (density) {
            DensityTier.EXTRA_COMPACT -> 52f
            DensityTier.COMPACT -> 60f
            DensityTier.REGULAR -> 76f
        }
        val seek = if (isCompact) 84f else 96f
        val transport = playButtonSize + 8f
        val actions = actionIconSize + 4f
        val abRepeat = if (isCompact) 36f else 44f
        val paddings = nowPlayingVerticalPadding * 2f + if (isCompact) 16f else 36f
        val extras = if (includeExpandedPanels) 120f else 0f
        return header + metadata + seek + transport + actions + abRepeat + paddings + extras
    }

    fun nowPlayingArtSizeDp(
        availableWidthDp: Float = widthDp,
        availableHeightDp: Float = heightDp,
    ): Float {
        val paddedWidth = (availableWidthDp - nowPlayingHorizontalPadding * 2f).coerceAtLeast(72f)
        if (useHorizontalNowPlaying) {
            val byHeight = (availableHeightDp - nowPlayingVerticalPadding * 2f - 8f).coerceAtLeast(72f)
            val byWidth = paddedWidth * 0.38f
            return minOf(nowPlayingArtMax, byHeight, byWidth, 168f).coerceAtLeast(72f)
        }
        val reserved = nowPlayingReservedChromeDp()
        val verticalBudget = (availableHeightDp - reserved).coerceAtLeast(nowPlayingArtMin)
        return minOf(paddedWidth, verticalBudget, nowPlayingArtMax).coerceAtLeast(
            minOf(nowPlayingArtMin, paddedWidth),
        )
    }

    fun nowPlayingPortraitFits(availableHeightDp: Float = heightDp): Boolean {
        if (useHorizontalNowPlaying) return true
        val art = nowPlayingArtSizeDp(availableHeightDp = availableHeightDp)
        return art + nowPlayingReservedChromeDp() <= availableHeightDp + 0.5f
    }
}

object CadenceLayout {
    fun widthTier(widthDp: Float): WidthTier = when {
        widthDp < 320f -> WidthTier.EXTRA_COMPACT
        widthDp < 400f -> WidthTier.COMPACT
        widthDp < 840f -> WidthTier.REGULAR
        else -> WidthTier.EXPANDED
    }

    fun heightTier(heightDp: Float): HeightTier = when {
        heightDp < 520f -> HeightTier.EXTRA_SHORT
        heightDp < 640f -> HeightTier.SHORT
        heightDp < 800f -> HeightTier.REGULAR
        else -> HeightTier.TALL
    }

    fun density(widthDp: Float, heightDp: Float): DensityTier {
        val width = widthTier(widthDp)
        val height = heightTier(heightDp)
        return when {
            width == WidthTier.EXTRA_COMPACT || height == HeightTier.EXTRA_SHORT -> DensityTier.EXTRA_COMPACT
            height == HeightTier.SHORT || (width == WidthTier.COMPACT && height != HeightTier.TALL) -> DensityTier.COMPACT
            else -> DensityTier.REGULAR
        }
    }

    fun metrics(widthDp: Float, heightDp: Float): CadenceLayoutMetrics {
        val safeWidth = widthDp.coerceAtLeast(1f)
        val safeHeight = heightDp.coerceAtLeast(1f)
        return CadenceLayoutMetrics(
            widthDp = safeWidth,
            heightDp = safeHeight,
            widthTier = widthTier(safeWidth),
            heightTier = heightTier(safeHeight),
            density = density(safeWidth, safeHeight),
        )
    }
}
