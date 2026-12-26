package app.cadence.player.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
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
) {
    AlbumArt(
        albumId = track?.albumId ?: 0L,
        trackUri = track?.uri,
        contentDescription = track?.album,
        modifier = modifier,
        corner = corner,
        onColors = onColors,
        reloadKey = track?.id,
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
) {
    val context = LocalContext.current
    var bitmap by remember(reloadKey, albumId, trackUri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(reloadKey, albumId, trackUri) {
        val loaded = withContext(Dispatchers.IO) { loadArt(context, albumId, trackUri) }
        bitmap = loaded
        if (loaded != null && onColors != null) {
            val colors = withContext(Dispatchers.Default) { paletteColors(loaded) }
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
                Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

private fun paletteColors(bitmap: Bitmap): ArtColors {
    val palette = Palette.from(bitmap).generate()
    return ArtColors(
        dominant = androidx.compose.ui.graphics.Color(palette.getDominantColor(0xFF1B1424.toInt())),
        vibrant = androidx.compose.ui.graphics.Color(palette.getVibrantColor(0xFFE8B86D.toInt())),
        muted = androidx.compose.ui.graphics.Color(palette.getMutedColor(0xFF2A2430.toInt())),
    )
}

private fun loadArt(context: android.content.Context, albumId: Long, trackUri: String?): Bitmap? {
    if (albumId > 0L) {
        val albumUri = Uri.parse("content://media/external/audio/albumart/$albumId")
        runCatching {
            context.contentResolver.openInputStream(albumUri)?.use { decodeSampled(it.readBytes()) }
        }.getOrNull()?.let { return it }
    }
    if (trackUri.isNullOrBlank()) return null
    return runCatching {
        val retriever = android.media.MediaMetadataRetriever()
        retriever.setDataSource(context, Uri.parse(trackUri))
        val bytes = retriever.embeddedPicture
        retriever.release()
        bytes?.let { decodeSampled(it) }
    }.getOrNull()
}

private fun decodeSampled(bytes: ByteArray, maxSize: Int = 512): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxSize)
    }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
}

private fun sampleSize(width: Int, height: Int, maxSize: Int): Int {
    var sample = 1
    var w = width
    var h = height
    while (w / 2 >= maxSize && h / 2 >= maxSize) {
        w /= 2
        h /= 2
        sample *= 2
    }
    return sample.coerceAtLeast(1)
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val total = ms / 1000
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val seconds = total % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%d:%02d".format(minutes, seconds)
}
