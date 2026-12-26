package app.cadence.player.ui.layout

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

val LocalCadenceLayout = staticCompositionLocalOf {
    CadenceLayout.metrics(widthDp = 411f, heightDp = 891f)
}

@Composable
fun ProvideCadenceLayout(content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val metrics = CadenceLayout.metrics(maxWidth.value, maxHeight.value)
        CompositionLocalProvider(LocalCadenceLayout provides metrics, content = content)
    }
}
