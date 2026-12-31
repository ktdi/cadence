package app.cadence.player.ui.layout

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Height of the overlaid player/search line and bottom icon row, including the bottom inset. */
val LocalBottomChrome = compositionLocalOf { 0.dp }

fun listBottomClearance(chrome: Dp, extra: Dp = 0.dp): Dp = chrome + extra + 8.dp
