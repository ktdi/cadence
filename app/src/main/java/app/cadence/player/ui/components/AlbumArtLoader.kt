package app.cadence.player.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.palette.graphics.Palette
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Bounded album-art cache with thumbnail downsampling. Cadence stays offline, so
 * this replaces a network image stack such as Coil while providing the same
 * memory/disk limits, RGB_565 thumbnails, and slot-sized decoding.
 */
object AlbumArtLoader {
    private const val MEMORY_KB = 8 * 1024
    private const val DISK_BYTES = 24L * 1024L * 1024L
    private const val PALETTE_SIZE = 64

    @Volatile
    private var appContext: Context? = null
    private val memory = object : LruCache<String, Bitmap>(MEMORY_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }
    private val paletteCache = ConcurrentHashMap<String, ArtColors>()
    private val missing = ConcurrentHashMap.newKeySet<String>()

    fun init(context: Context) {
        appContext = context.applicationContext
        diskDir().mkdirs()
    }

    fun load(albumId: Long, trackUri: String?, sizePx: Int, thumbnail: Boolean): Bitmap? {
        val context = appContext ?: return null
        val target = sizePx.coerceIn(32, 1024)
        val key = cacheKey(albumId, trackUri, target, thumbnail)
        memory.get(key)?.let { return it }
        if (key in missing) return null
        readDisk(key)?.let { bitmap ->
            memory.put(key, bitmap)
            return bitmap
        }
        val decoded = decodeArt(context, albumId, trackUri, target, thumbnail)
        if (decoded == null) {
            missing += key
            return null
        }
        memory.put(key, decoded)
        writeDisk(key, decoded)
        return decoded
    }

    fun colorsFor(albumId: Long, trackUri: String?, source: Bitmap): ArtColors {
        val key = "palette:${cacheKey(albumId, trackUri, PALETTE_SIZE, thumbnail = true)}"
        paletteCache[key]?.let { return it }
        val sampled = if (source.width > PALETTE_SIZE || source.height > PALETTE_SIZE) {
            Bitmap.createScaledBitmap(source, PALETTE_SIZE, PALETTE_SIZE, true)
        } else {
            source
        }
        val palette = Palette.from(sampled)
            .maximumColorCount(12)
            .resizeBitmapArea(PALETTE_SIZE * PALETTE_SIZE)
            .generate()
        val colors = ArtColors(
            dominant = androidx.compose.ui.graphics.Color(palette.getDominantColor(0xFF1B1424.toInt())),
            vibrant = androidx.compose.ui.graphics.Color(palette.getVibrantColor(0xFFE8B86D.toInt())),
            muted = androidx.compose.ui.graphics.Color(palette.getMutedColor(0xFF2A2430.toInt())),
        )
        paletteCache[key] = colors
        if (sampled !== source) sampled.recycle()
        return colors
    }

    fun invalidate() {
        memory.evictAll()
        paletteCache.clear()
        missing.clear()
        diskDir().listFiles()?.forEach { it.delete() }
    }

    private fun decodeArt(
        context: Context,
        albumId: Long,
        trackUri: String?,
        sizePx: Int,
        thumbnail: Boolean,
    ): Bitmap? {
        if (albumId > 0L) {
            val albumUri = Uri.parse("content://media/external/audio/albumart/$albumId")
            decodeUri(context, albumUri, sizePx, thumbnail)?.let { return it }
        }
        if (trackUri.isNullOrBlank()) return null
        return runCatching {
            val retriever = android.media.MediaMetadataRetriever()
            retriever.setDataSource(context, Uri.parse(trackUri))
            val bytes = retriever.embeddedPicture
            retriever.release()
            bytes?.let { decodeSampled(it, sizePx, thumbnail) }
        }.getOrNull()
    }

    private fun decodeUri(context: Context, uri: Uri, sizePx: Int, thumbnail: Boolean): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, sizePx)
            inPreferredConfig = if (thumbnail) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
        }
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        }.getOrNull()
    }

    private fun decodeSampled(bytes: ByteArray, maxSize: Int, thumbnail: Boolean): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxSize)
            inPreferredConfig = if (thumbnail) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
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

    private fun cacheKey(albumId: Long, trackUri: String?, sizePx: Int, thumbnail: Boolean): String {
        val id = if (albumId > 0L) "a$albumId" else "t${trackUri.orEmpty().hashCode()}"
        return "$id-$sizePx-${if (thumbnail) "t" else "f"}"
    }

    private fun diskDir(): File {
        val context = appContext ?: return File("/data/local/tmp/cadence-art")
        return File(context.cacheDir, "albumart")
    }

    private fun readDisk(key: String): Bitmap? {
        val file = File(diskDir(), "$key.jpg")
        if (!file.exists()) return null
        return BitmapFactory.decodeFile(file.absolutePath)
    }

    private fun writeDisk(key: String, bitmap: Bitmap) {
        val dir = diskDir()
        dir.mkdirs()
        trimDisk(dir)
        val file = File(dir, "$key.webp")
        runCatching {
            file.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
        }
    }

    private fun trimDisk(dir: File) {
        val files = dir.listFiles()?.sortedBy { it.lastModified() } ?: return
        var total = files.sumOf { it.length() }
        for (file in files) {
            if (total <= DISK_BYTES) break
            total -= file.length()
            file.delete()
        }
    }
}
