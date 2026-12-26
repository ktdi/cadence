package app.cadence.player.data.lyrics

import android.content.Context
import android.net.Uri
import app.cadence.player.data.db.CadenceDatabase
import app.cadence.player.data.db.LyricsOffsetEntity
import app.cadence.player.data.tags.TagEditor
import app.cadence.player.domain.LrcDocument
import app.cadence.player.domain.LrcParser
import app.cadence.player.domain.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class LyricsRepository(
    private val context: Context,
    private val db: CadenceDatabase,
    private val tagEditor: TagEditor,
) {
    suspend fun load(track: Track): LrcDocument = withContext(Dispatchers.IO) {
        val sidecar = readSidecar(track)
        val embedded = if (sidecar.isNullOrBlank()) tagEditor.readEmbeddedLyrics(track) else null
        val raw = sidecar ?: embedded.orEmpty()
        val parsed = LrcParser.parse(raw)
        val storedOffset = db.lyricsOffsetDao().get(track.id)?.offsetMs ?: 0L
        parsed.copy(offsetMs = parsed.offsetMs + storedOffset)
    }

    suspend fun saveOffset(trackId: Long, offsetMs: Long) {
        db.lyricsOffsetDao().upsert(LyricsOffsetEntity(trackId, offsetMs))
    }

    suspend fun saveSidecar(track: Track, content: String): Boolean = withContext(Dispatchers.IO) {
        val file = sidecarFile(track) ?: return@withContext false
        return@withContext try {
            file.writeText(content)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun readSidecar(track: Track): String? {
        val file = sidecarFile(track) ?: return null
        return if (file.exists() && file.canRead()) file.readText() else null
    }

    private fun sidecarFile(track: Track): File? {
        if (track.path.isBlank()) return null
        val audio = File(track.path)
        val base = audio.nameWithoutExtension
        val dir = audio.parentFile ?: return null
        val candidates = listOf(
            File(dir, "$base.lrc"),
            File(dir, "$base.LRC"),
            File(dir, "${track.title}.lrc"),
        )
        return candidates.firstOrNull { it.exists() } ?: File(dir, "$base.lrc")
    }

    fun readUriText(uri: Uri): String? =
        runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
}
