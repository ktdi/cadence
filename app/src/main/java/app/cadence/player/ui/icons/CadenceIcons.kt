package app.cadence.player.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Local Material icon paths for glyphs that are not in material-icons-core.
 * Shipping these paths avoids the 15–25 MB material-icons-extended DEX.
 */
object CadenceIcons {
    val LibraryMusic: ImageVector by lazy {
        materialIcon(
            "LibraryMusic",
            "M20,2L8,2c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2L22,4c0,-1.1 -0.9,-2 -2,-2zM18,7h-3v5.5c0,1.38 -1.12,2.5 -2.5,2.5S10,13.88 10,12.5s1.12,-2.5 2.5,-2.5c0.57,0 1.08,0.19 1.5,0.51L14,5h4v2zM4,6L2,6v14c0,1.1 0.9,2 2,2h14v-2L4,20L4,6z",
        )
    }
    val QueueMusic: ImageVector by lazy {
        materialIcon(
            "QueueMusic",
            "M15,6L3,6v2h12L15,6zM15,10L3,10v2h12v-2zM3,16h8v-2L3,14v2zM17,6v8.18c-0.31,-0.11 -0.65,-0.18 -1,-0.18 -1.66,0 -3,1.34 -3,3s1.34,3 3,3 3,-1.34 3,-3L19,8h3L22,6h-5z",
        )
    }
    val Lyrics: ImageVector by lazy {
        materialIcon(
            "Lyrics",
            "M14,9c0,-1.66 -1.34,-3 -3,-3S8,7.34 8,9s1.34,3 3,3 3,-1.34 3,-3zM6,13.5C6,14.33 6.67,15 7.5,15h9c0.83,0 1.5,-0.67 1.5,-1.5S17.33,12 16.5,12h-9C6.67,12 6,12.67 6,13.5zM20,2L4,2c-1.1,0 -2,0.9 -2,2v18l4,-4h14c1.1,0 2,-0.9 2,-2L22,4c0,-1.1 -0.9,-2 -2,-2z",
        )
    }
    val Equalizer: ImageVector by lazy {
        materialIcon(
            "Equalizer",
            "M10,20h4L14,4h-4v16zM4,20h4v-8L4,12v8zM16,9v11h4L20,9h-4z",
        )
    }
    val Bedtime: ImageVector by lazy {
        materialIcon(
            "Bedtime",
            "M12.34,2.02C6.59,1.82 2,6.42 2,12c0,5.52 4.48,10 10,10 3.71,0 6.93,-2.02 8.66,-5.02 -7.51,-0.25 -12.09,-8.43 -8.32,-14.96z",
        )
    }
    val Speed: ImageVector by lazy {
        materialIcon(
            "Speed",
            "M20.38,8.57l-1.23,1.85c0.16,0.94 0.16,1.94 -0.01,2.9 -0.17,0.96 -0.52,1.86 -1.02,2.66L5.07,15.98C4.5,15.18 4.15,14.28 3.98,13.32 3.81,12.36 3.81,11.36 3.97,10.42L2.74,8.57C1.62,10.15 1,12.02 1,14c0,1.1 0.9,2 2,2h18c1.1,0 2,-0.9 2,-2 0,-1.98 -0.62,-3.85 -1.62,-5.43zM10.59,15.41c0.78,0.78 2.05,0.78 2.83,0l5.66,-8.49 -8.49,5.66c-0.78,0.78 -0.78,2.05 0,2.83z",
        )
    }
    val Pause: ImageVector by lazy {
        materialIcon("Pause", "M6,19h4L10,5L6,5v14zM14,5v14h4L18,5h-4z")
    }
    val SkipNext: ImageVector by lazy {
        materialIcon("SkipNext", "M6,18l8.5,-6L6,6v12zM16,6v12h2V6h-2z")
    }
    val SkipPrevious: ImageVector by lazy {
        materialIcon("SkipPrevious", "M6,6h2v12L6,18zM9.5,12l8.5,6L18,6z")
    }
    val MusicNote: ImageVector by lazy {
        materialIcon(
            "MusicNote",
            "M12,3v10.55c-0.59,-0.34 -1.27,-0.55 -2,-0.55 -2.21,0 -4,1.79 -4,4s1.79,4 4,4 4,-1.79 4,-4V7h4V3h-6z",
        )
    }
    val Shuffle: ImageVector by lazy {
        materialIcon(
            "Shuffle",
            "M10.59,9.17L5.41,4 4,5.41l5.17,5.17 1.42,-1.41zM14.5,4l2.04,2.04L4,18.59 5.41,20 17.96,7.46 20,9.5V4h-5.5zM14.83,13.41l-1.41,1.41 3.13,3.13L14.5,20H20v-5.5l-2.04,2.04 -3.13,-3.13z",
        )
    }
    val Repeat: ImageVector by lazy {
        materialIcon(
            "Repeat",
            "M7,7h10v3l4,-4 -4,-4v3L5,5v6h2L7,7zM17,17L7,17v-3l-4,4 4,4v-3h12v-6h-2v4z",
        )
    }
    val RepeatOne: ImageVector by lazy {
        materialIcon(
            "RepeatOne",
            "M7,7h10v3l4,-4 -4,-4v3L5,5v6h2L7,7zM17,17L7,17v-3l-4,4 4,4v-3h12v-6h-2v4zM13,15L13,9h-1l-2,1v1h1.5v4L13,15z",
        )
    }
    val Close: ImageVector by lazy {
        materialIcon(
            "Close",
            "M19,6.41L17.59,5 12,10.59 6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 12,13.41 17.59,19 19,17.59 13.41,12z",
        )
    }
    val Filter: ImageVector by lazy {
        materialIcon(
            "Filter",
            "M10,18h4v-2h-4v2zM3,6v2h18V6H3zm3,7h12v-2H6v2z",
        )
    }
    val Folder: ImageVector by lazy {
        materialIcon(
            "Folder",
            "M10,4H4c-1.1,0-1.99.9-1.99,2L2,18c0,1.1.9,2,2,2h16c1.1,0,2-.9,2-2V8c0-1.1-.9-2-2-2h-8l-2-2z",
        )
    }
    val Album: ImageVector by lazy {
        materialIcon(
            "Album",
            "M12,2C6.48,2,2,6.48,2,12s4.48,10,10,10,10-4.48,10-10S17.52,2,12,2zm0,14.5c-2.49,0-4.5-2.01-4.5-4.5S9.51,7.5,12,7.5s4.5,2.01,4.5,4.5-2.01,4.5-4.5,4.5zm0-5.5c-.55,0-1,.45-1,1s.45,1,1,1,1-.45,1-1-.45-1-1-1z",
        )
    }
    val Person: ImageVector by lazy {
        materialIcon(
            "Person",
            "M12,12c2.21,0,4-1.79,4-4s-1.79-4-4-4-4,1.79-4,4,1.79,4,4,4zm0,2c-2.67,0-8,1.34-8,4v2h16v-2c0-2.66-5.33-4-8-4z",
        )
    }
    val Label: ImageVector by lazy {
        materialIcon(
            "Label",
            "M17.63,5.84C17.27,5.33,16.67,5,16,5L5,5.01C3.9,5.01,3,5.9,3,7v10c0,1.1.9,1.99,2,1.99L16,19c.67,0,1.27-.33,1.63-.84L22,12l-4.37-6.16z",
        )
    }
    val Book: ImageVector by lazy {
        materialIcon(
            "Book",
            "M18,2H6c-1.1,0 -2,0.9 -2,2v16c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V4c0,-1.1 -0.9,-2 -2,-2zM6,4h5v8l-2.5,-1.5L6,12V4z",
        )
    }
    val Tune: ImageVector by lazy {
        materialIcon(
            "Tune",
            "M3,17v2h6v-2L3,17zM3,5v2h10L13,5L3,5zM13,21v-2h8v-2h-8v-2h-2v6h2zM7,9v2L3,11v2h4v2h2L9,9L7,9zM21,13v-2L11,11v2h10zM15,9h2L17,7h4L21,5h-4L17,3h-2v6z",
        )
    }

    private fun materialIcon(name: String, pathData: String): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).addPath(
            pathData = PathParser().parsePathString(pathData).toNodes(),
            fill = SolidColor(Color.Black),
        ).build()
}
