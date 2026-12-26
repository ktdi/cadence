package app.cadence.player.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import app.cadence.player.ui.icons.CadenceIcons
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.cadence.player.domain.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ArtColors(
    val dominant: androidx.compose.ui.graphics.Color,
    val vibrant: androidx.compose.ui.graphics.Color,
    val muted: androidx.compose.ui.graphics.Color,
)

@Composable
fun AlbumArt(
    track: Track?,
    modifier: Modifier = Modifier,
    corner: Dp = 16.dp,
    onColors: ((ArtColors) -> Unit)? = null,
    sizeHint: Dp = 48.dp,
) {
    AlbumArt(
        albumId = track?.albumId ?: 0L,
        trackUri = track?.uri,
        contentDescription = track?.album,
        modifier = modifier,
        corner = corner,
        onColors = onColors,
        reloadKey = track?.id,
        sizeHint = sizeHint,
    )
}

@Composable
fun AlbumArt(
    albumId: Long,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    corner: Dp = 16.dp,
    trackUri: String? = null,
    onColors: ((ArtColors) -> Unit)? = null,
    reloadKey: Any? = albumId,
    sizeHint: Dp = 128.dp,
) {
    val density = LocalDensity.current
    val sizePx = with(density) { sizeHint.roundToPx() }.coerceAtLeast(32)
    val thumbnail = onColors == null && sizePx <= 256
    var bitmap by remember(reloadKey, albumId, trackUri, sizePx) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(reloadKey, albumId, trackUri, sizePx) {
        val loaded = withContext(Dispatchers.IO) {
            AlbumArtLoader.load(albumId, trackUri, sizePx, thumbnail)
        }
        bitmap = loaded
        if (loaded != null && onColors != null) {
            val colors = withContext(Dispatchers.Default) {
                AlbumArtLoader.colorsFor(albumId, trackUri, loaded)
            }
            onColors(colors)
        }
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(
                CadenceIcons.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val total = ms / 1000
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val seconds = total % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%d:%02d".format(minutes, seconds)
}
