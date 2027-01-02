package app.cadence.player.data.mp3

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import app.cadence.player.domain.Track
import app.cadence.player.domain.mp3.Mp3ByteSource
import app.cadence.player.domain.mp3.Mp3IndexCodec
import app.cadence.player.domain.mp3.Mp3IndexScanner
import app.cadence.player.domain.mp3.Mp3SeekIndex
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class Mp3IndexStore(
    context: Context,
    @Suppress("UNUSED_PARAMETER") parentScope: CoroutineScope,
) {
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> },
    )
    private val appContext = context.applicationContext
    private val dir = File(appContext.filesDir, "mp3-seek-index").apply { mkdirs() }
    private val memory = ConcurrentHashMap<String, Mp3SeekIndex>()
    private val listeners = ConcurrentHashMap.newKeySet<(String) -> Unit>()
    private val mutex = Mutex()
    private val scanMutex = Mutex()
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
            try {
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
                mutex.withLock {
                    if (memory.containsKey(track.uri)) return@withLock
                    loadCached(track)?.let {
                        memory[track.uri] = it
                        notifyReady(track.uri)
                        return@withLock
                    }
                    _indexing.value = _indexing.value + track.uri
                }
                scanMutex.withLock {
                    if (memory.containsKey(track.uri)) return@withLock
                    val built = openSource(track)?.useSource { source ->
                        Mp3IndexScanner.scan(source)?.sanitized(source.size)
                    }
                    if (built != null) {
                        memory[track.uri] = built
                        save(track, built)
                        evictIfNeeded()
                        notifyReady(track.uri)
                    }
                }
            } catch (_: Throwable) {
                // A bad file, missing permission, or corrupt cache must not stop playback.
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
        if (!file.isFile || file.length() < Mp3IndexCodec.HEADER_BYTES || file.length() > 8L * 1024L * 1024L) return null
        val decoded = runCatching {
            file.setLastModified(System.currentTimeMillis())
            Mp3IndexCodec.decode(file.readBytes(), track.sizeBytes.takeIf { it > 0L } ?: Long.MAX_VALUE)
        }.getOrNull()
        if (decoded == null) runCatching { file.delete() }
        return decoded
    }

    private fun save(track: Track, index: Mp3SeekIndex) {
        if (index.points.isEmpty() || index.points.size > Mp3IndexScanner.MAX_POINTS) return
        val target = cacheFile(track)
        val temp = File(dir, target.name + ".tmp")
        try {
            temp.writeBytes(Mp3IndexCodec.encode(index))
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        } catch (_: Throwable) {
            runCatching { temp.delete() }
        }
    }

    private fun notifyReady(uri: String) {
        listeners.forEach { listener ->
            runCatching { listener(uri) }
        }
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
            return runCatching { FileSource(RandomAccessFile(file, "r")) }.getOrNull()
        }
        val pfd = runCatching {
            appContext.contentResolver.openFileDescriptor(Uri.parse(track.uri), "r")
        }.getOrNull() ?: return null
        return runCatching { DescriptorSource(pfd) }.getOrElse {
            runCatching { pfd.close() }
            null
        }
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
        override val size: Long = channel.size().takeIf { it > 0L } ?: 0L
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
