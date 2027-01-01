package app.cadence.player.domain

enum class SearchScope {
    LIST,
    ALL,
}

object SearchChrome {
    const val MIN_FIELD_FRACTION = 0.55f

    fun fieldWidthDp(
        screenWidthDp: Float,
        scopeWidthDp: Float,
        horizontalPaddingDp: Float = 16f,
        gapDp: Float = 4f,
    ): Float = (screenWidthDp - horizontalPaddingDp - gapDp - scopeWidthDp).coerceAtLeast(0f)

    fun fieldWidthFraction(
        screenWidthDp: Float,
        scopeWidthDp: Float,
        horizontalPaddingDp: Float = 16f,
        gapDp: Float = 4f,
    ): Float {
        if (screenWidthDp <= 0f) return 0f
        return fieldWidthDp(screenWidthDp, scopeWidthDp, horizontalPaddingDp, gapDp) / screenWidthDp
    }
}
