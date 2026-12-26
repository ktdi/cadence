package app.cadence.player.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import app.cadence.player.domain.ThemeMode

private val Gold = Color(0xFFE8B86D)
private val Ink = Color(0xFF1B1424)
private val Cream = Color(0xFFF6F1EA)
private val Violet = Color(0xFF7C5CFF)

private val LightColors = lightColorScheme(
    primary = Color(0xFF8A5A12),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE2B0),
    secondary = Violet,
    background = Cream,
    surface = Color(0xFFFFFBF6),
    surfaceVariant = Color(0xFFEDE4D8),
    onBackground = Ink,
    onSurface = Ink,
)

private val DarkColors = darkColorScheme(
    primary = Gold,
    onPrimary = Ink,
    primaryContainer = Color(0xFF3A2A16),
    secondary = Color(0xFFB9A6FF),
    background = Color(0xFF121014),
    surface = Color(0xFF1A171D),
    surfaceVariant = Color(0xFF2A2430),
    onBackground = Cream,
    onSurface = Cream,
)

private val AmoledColors = DarkColors.copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceVariant = Color(0xFF141414),
)

@Composable
fun CadenceTheme(
    themeMode: ThemeMode,
    dynamicColor: Boolean,
    accent: Color,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val context = LocalContext.current
    val scheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= 31 && themeMode != ThemeMode.AMOLED -> {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        themeMode == ThemeMode.AMOLED -> AmoledColors.copy(primary = accent)
        dark -> DarkColors.copy(primary = accent)
        else -> LightColors.copy(primary = accent)
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

val AccentChoices = listOf(
    Color(0xFFE8B86D),
    Color(0xFF7C5CFF),
    Color(0xFF2BB673),
    Color(0xFFE85D4C),
    Color(0xFF3D8BFF),
    Color(0xFFFF6FAE),
)
