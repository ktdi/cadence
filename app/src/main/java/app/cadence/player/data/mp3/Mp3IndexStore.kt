package app.cadence.player.data.mp3

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import app.cadence.player.domain.Track
import app.cadence.player.domain.mp3.Mp3ByteSource
import app.cadence.player.domain.mp3.Mp3IndexScanner
import app.cadence.player.domain.mp3.Mp3SeekIndex
import app.cadence.player.domain.mp3.Mp3SeekPoint
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class Mp3IndexStore(
    context: Context,
    private val scope: CoroutineScope,
) {
    private val appContext = context.applicationContext
    private val dir = File(appContext.filesDir, "mp3-seek-index").apply { mkdirs() }
    private val memory = ConcurrentHashMap<String, Mp3SeekIndex>()
    private val listeners = ConcurrentHashMap.newKeySet<(String) -> Unit>()
    private val mutex = Mutex()
    private val _indexing = MutableStateFlow<Set<String>>(emptySet())
    val indexing: StateFlow<Set<String>> = _indexing.asStateFlow()

    fun addListener(listener: (String) -> Unit) {
        listeners.add(listener)
    }

    fun indexFor(uri: String): Mp3SeekIndex? = memory[uri]

    fun isMp3(track: Track): Boolean {
        val mime = track.mimeType.lowercase()
        val path = track.path.lowercase()
        return mime.contains("mpeg") || mime.contains("mp3") || path.endsWith(".mp3")
    }

    fun request(track: Track) {
        if (!isMp3(track)) return
        if (memory.containsKey(track.uri)) return
        scope.launch(Dispatchers.IO) {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
            mutex.withLock {
                if (memory.containsKey(track.uri)) return@withLock
                loadCached(track)?.let {
                    memory[track.uri] = it
                    listeners.forEach { listener -> listener(track.uri) }
                    return@withLock
                }
                _indexing.value = _indexing.value + track.uri
            }
            try {
                val built = openSource(track)?.useSource { Mp3IndexScanner.scan(it) }
                if (built != null) {
                    memory[track.uri] = built
                    save(track, built)
                    evictIfNeeded()
                    listeners.forEach { listener -> listener(track.uri) }
                }
            } finally {
                _indexing.value = _indexing.value - track.uri
            }
        }
    }

    fun requestAll(tracks: List<Track>) {
        tracks.forEach(::request)
    }

    private fun cacheFile(track: Track): File {
        val key = "${track.uri}|${track.path}|${track.sizeBytes}|${track.dateModifiedSec}"
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
        val name = digest.joinToString("") { "%02x".format(it) }
        return File(dir, "$name.idx")
    }

    private fun loadCached(track: Track): Mp3SeekIndex? {
        val file = cacheFile(track)
        if (!file.isFile) return null
        return runCatching {
            file.setLastModified(System.currentTimeMillis())
            val bytes = file.readBytes()
            val buffer = ByteBuffer.wrap(bytes)
            if (buffer.int != MAGIC || buffer.int != VERSION) return null
            val durationUs = buffer.long
            val count = buffer.int
            if (count <= 0 || count > 2_000_000) return null
            val points = ArrayList<Mp3SeekPoint>(count)
            repeat(count) { points.add(Mp3SeekPoint(buffer.long, buffer.long)) }
            Mp3SeekIndex(durationUs, points)
        }.getOrNull()
    }

    private fun save(track: Track, index: Mp3SeekIndex) {
        val buffer = ByteBuffer.allocate(16 + index.points.size * 16)
        buffer.putInt(MAGIC)
        buffer.putInt(VERSION)
        buffer.putLong(index.durationUs)
        buffer.putInt(index.points.size)
        index.points.forEach {
            buffer.putLong(it.timeUs)
            buffer.putLong(it.offset)
        }
        cacheFile(track).writeBytes(buffer.array())
    }

    private fun evictIfNeeded() {
        val files = dir.listFiles()?.sortedBy { it.lastModified() }.orEmpty()
        var total = files.sumOf { it.length() }
        for (file in files) {
            if (total <= MAX_BYTES) break
            total -= file.length()
            file.delete()
        }
    }

    private fun openSource(track: Track): CloseableSource? {
        val file = track.path.takeIf { it.isNotBlank() }?.let(::File)
        if (file != null && file.isFile && file.canRead()) {
            return FileSource(RandomAccessFile(file, "r"))
        }
        val pfd = runCatching {
            appContext.contentResolver.openFileDescriptor(Uri.parse(track.uri), "r")
        }.getOrNull() ?: return null
        return DescriptorSource(pfd)
    }

    private interface CloseableSource : Mp3ByteSource {
        fun close()
    }

    private inline fun <T> CloseableSource.useSource(block: (Mp3ByteSource) -> T): T {
        try {
            return block(this)
        } finally {
            close()
        }
    }

    private class FileSource(private val file: RandomAccessFile) : CloseableSource {
        override val size: Long = file.length()
        override fun read(offset: Long, dest: ByteArray, length: Int): Int {
            file.seek(offset)
            return file.read(dest, 0, length)
        }
        override fun close() = file.close()
    }

    private class DescriptorSource(private val pfd: ParcelFileDescriptor) : CloseableSource {
        private val input = FileInputStream(pfd.fileDescriptor)
        private val channel = input.channel
        override val size: Long = channel.size()
        override fun read(offset: Long, dest: ByteArray, length: Int): Int {
            channel.position(offset)
            val buffer = ByteBuffer.wrap(dest, 0, length)
            var total = 0
            while (buffer.hasRemaining()) {
                val read = channel.read(buffer)
                if (read < 0) break
                total += read
            }
            return total
        }
        override fun close() {
            input.close()
            pfd.close()
        }
    }

    companion object {
        private const val MAGIC = 0x4D503349
        private const val VERSION = 1
        private const val MAX_BYTES = 50L * 1024L * 1024L
    }
}
