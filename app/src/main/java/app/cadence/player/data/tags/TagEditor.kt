package app.cadence.player.data.tags

import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import app.cadence.player.domain.ReplayGainInfo
import app.cadence.player.domain.ReplayGainParser
import app.cadence.player.domain.TagFields
import app.cadence.player.domain.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import org.jaudiotagger.tag.TagOptionSingleton
import org.jaudiotagger.tag.images.ArtworkFactory
import java.io.File

sealed class TagWriteResult {
    data object Success : TagWriteResult()
    data class NeedsPermission(val intentSender: IntentSender, val retry: suspend () -> TagWriteResult) : TagWriteResult()
    data class Failed(val message: String) : TagWriteResult()
}

class TagEditor(private val context: Context) {
    init {
        TagOptionSingleton.getInstance().isAndroid = true
    }

    suspend fun read(track: Track): TagFields = withContext(Dispatchers.IO) {
        val temp = copyToCache(track) ?: return@withContext TagFields(
            title = track.title,
            artist = track.artist,
            album = track.album,
            albumArtist = track.albumArtist,
            genre = track.genre,
            year = track.year.takeIf { it > 0 }?.toString().orEmpty(),
            trackNumber = track.trackNumber.takeIf { it > 0 }?.toString().orEmpty(),
            discNumber = track.discNumber.takeIf { it > 0 }?.toString().orEmpty(),
            composer = track.composer,
        )
        try {
            val audio = AudioFileIO.read(temp)
            val tag = audio.tag
            TagFields(
                title = tag?.getFirst(FieldKey.TITLE).orEmpty().ifBlank { track.title },
                artist = tag?.getFirst(FieldKey.ARTIST).orEmpty().ifBlank { track.artist },
                album = tag?.getFirst(FieldKey.ALBUM).orEmpty().ifBlank { track.album },
                albumArtist = tag?.getFirst(FieldKey.ALBUM_ARTIST).orEmpty().ifBlank { track.albumArtist },
                genre = tag?.getFirst(FieldKey.GENRE).orEmpty().ifBlank { track.genre },
                year = tag?.getFirst(FieldKey.YEAR).orEmpty(),
                trackNumber = tag?.getFirst(FieldKey.TRACK).orEmpty(),
                discNumber = tag?.getFirst(FieldKey.DISC_NO).orEmpty(),
                composer = tag?.getFirst(FieldKey.COMPOSER).orEmpty(),
                comment = tag?.getFirst(FieldKey.COMMENT).orEmpty(),
                lyrics = tag?.getFirst(FieldKey.LYRICS).orEmpty(),
            )
        } catch (_: Exception) {
            TagFields(title = track.title, artist = track.artist, album = track.album)
        } finally {
            temp.delete()
        }
    }

    suspend fun readReplayGain(track: Track): ReplayGainInfo = withContext(Dispatchers.IO) {
        val temp = copyToCache(track) ?: return@withContext ReplayGainInfo()
        try {
            val audio = AudioFileIO.read(temp)
            val tag = audio.tag ?: return@withContext ReplayGainInfo()
            val map = mutableMapOf<String, String>()
            listOf(
                "REPLAYGAIN_TRACK_GAIN",
                "REPLAYGAIN_ALBUM_GAIN",
                "REPLAYGAIN_TRACK_PEAK",
                "REPLAYGAIN_ALBUM_PEAK",
            ).forEach { key ->
                val value = runCatching { tag.getFirst(key) }.getOrNull()
                if (!value.isNullOrBlank()) map[key] = value
            }
            ReplayGainParser.parse(map)
        } catch (_: Exception) {
            ReplayGainInfo()
        } finally {
            temp.delete()
        }
    }

    suspend fun readEmbeddedLyrics(track: Track): String? = withContext(Dispatchers.IO) {
        val temp = copyToCache(track) ?: return@withContext null
        try {
            AudioFileIO.read(temp).tag?.getFirst(FieldKey.LYRICS)?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        } finally {
            temp.delete()
        }
    }

    suspend fun write(
        track: Track,
        fields: TagFields,
        artworkBytes: ByteArray? = null,
        artworkMime: String = "image/jpeg",
    ): TagWriteResult = withContext(Dispatchers.IO) {
        val temp = copyToCache(track) ?: return@withContext TagWriteResult.Failed("Unable to read audio file")
        try {
            val audio = AudioFileIO.read(temp)
            val tag = audio.tagOrCreateAndSetDefault
            fun set(key: FieldKey, value: String) {
                if (value.isBlank()) runCatching { tag.deleteField(key) } else tag.setField(key, value)
            }
            set(FieldKey.TITLE, fields.title)
            set(FieldKey.ARTIST, fields.artist)
            set(FieldKey.ALBUM, fields.album)
            set(FieldKey.ALBUM_ARTIST, fields.albumArtist)
            set(FieldKey.GENRE, fields.genre)
            set(FieldKey.YEAR, fields.year)
            set(FieldKey.TRACK, fields.trackNumber)
            set(FieldKey.DISC_NO, fields.discNumber)
            set(FieldKey.COMPOSER, fields.composer)
            set(FieldKey.COMMENT, fields.comment)
            if (fields.lyrics.isNotBlank()) tag.setField(FieldKey.LYRICS, fields.lyrics)
            if (artworkBytes != null) {
                val artFile = File(context.cacheDir, "art-${track.id}.img")
                artFile.writeBytes(artworkBytes)
                val artwork = ArtworkFactory.createArtworkFromFile(artFile)
                artwork.mimeType = artworkMime
                tag.deleteArtworkField()
                tag.setField(artwork)
                artFile.delete()
            }
            audio.commit()
            val result = writeBack(track, temp)
            if (result is TagWriteResult.NeedsPermission) {
                TagWriteResult.NeedsPermission(result.intentSender) {
                    withContext(Dispatchers.IO) {
                        try {
                            result.retry()
                        } finally {
                            temp.delete()
                        }
                    }
                }
            } else {
                temp.delete()
                result
            }
        } catch (e: Exception) {
            temp.delete()
            TagWriteResult.Failed(e.message ?: "Tag write failed")
        }
    }

    suspend fun writeBatch(tracks: List<Track>, fields: TagFields): TagWriteResult {
        tracks.forEach { track ->
            val existing = read(track)
            val merged = existing.copy(
                title = fields.title.ifBlank { existing.title },
                artist = fields.artist.ifBlank { existing.artist },
                album = fields.album.ifBlank { existing.album },
                albumArtist = fields.albumArtist.ifBlank { existing.albumArtist },
                genre = fields.genre.ifBlank { existing.genre },
                year = fields.year.ifBlank { existing.year },
                trackNumber = fields.trackNumber.ifBlank { existing.trackNumber },
                discNumber = fields.discNumber.ifBlank { existing.discNumber },
                composer = fields.composer.ifBlank { existing.composer },
                comment = fields.comment.ifBlank { existing.comment },
            )
            when (val result = write(track, merged)) {
                is TagWriteResult.Success -> Unit
                else -> return result
            }
        }
        return TagWriteResult.Success
    }

    private fun copyToCache(track: Track): File? {
        return try {
            val ext = track.path.substringAfterLast('.', "mp3")
            val temp = File(context.cacheDir, "tag-${track.id}.$ext")
            context.contentResolver.openInputStream(Uri.parse(track.uri))?.use { input ->
                temp.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            temp
        } catch (_: Exception) {
            if (track.path.isNotBlank()) {
                val file = File(track.path)
                if (file.canRead()) file.copyTo(File(context.cacheDir, "tag-${track.id}.${file.extension}"), overwrite = true)
                else null
            } else null
        }
    }

    private suspend fun writeBack(track: Track, edited: File): TagWriteResult {
        val uri = Uri.parse(track.uri)
        return try {
            if (Build.VERSION.SDK_INT >= 30) {
                try {
                    openAndWrite(uri, edited)
                    refreshMediaStore(track)
                    TagWriteResult.Success
                } catch (security: SecurityException) {
                    val sender = MediaStore.createWriteRequest(context.contentResolver, listOf(uri)).intentSender
                    TagWriteResult.NeedsPermission(sender) {
                        try {
                            openAndWrite(uri, edited)
                            refreshMediaStore(track)
                            TagWriteResult.Success
                        } catch (e: Exception) {
                            TagWriteResult.Failed(e.message ?: "Write failed after permission")
                        }
                    }
                }
            } else {
                try {
                    openAndWrite(uri, edited)
                    refreshMediaStore(track)
                    TagWriteResult.Success
                } catch (recoverable: SecurityException) {
                    // RecoverableSecurityException only exists on API 29+.
                    if (Build.VERSION.SDK_INT < 29 || recoverable !is RecoverableSecurityException) throw recoverable
                    TagWriteResult.NeedsPermission(recoverable.userAction.actionIntent.intentSender) {
                        try {
                            openAndWrite(uri, edited)
                            refreshMediaStore(track)
                            TagWriteResult.Success
                        } catch (e: Exception) {
                            TagWriteResult.Failed(e.message ?: "Write failed after permission")
                        }
                    }
                }
            }
        } catch (e: Exception) {
            // Direct file write on Android 9 when MediaStore write is blocked.
            if (Build.VERSION.SDK_INT <= 28 && track.path.isNotBlank()) {
                return try {
                    edited.copyTo(File(track.path), overwrite = true)
                    refreshMediaStore(track)
                    TagWriteResult.Success
                } catch (inner: Exception) {
                    TagWriteResult.Failed(inner.message ?: e.message ?: "Write failed")
                }
            }
            TagWriteResult.Failed(e.message ?: "Write failed")
        }
    }

    private fun openAndWrite(uri: Uri, edited: File) {
        context.contentResolver.openOutputStream(uri, "wt")?.use { output ->
            edited.inputStream().use { input -> input.copyTo(output) }
        } ?: error("Unable to open output stream")
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DATE_MODIFIED, System.currentTimeMillis() / 1000)
        }
        runCatching { context.contentResolver.update(uri, values, null, null) }
    }

    private fun refreshMediaStore(track: Track) {
        if (track.path.isNotBlank()) {
            MediaScannerConnection.scanFile(context, arrayOf(track.path), arrayOf(track.mimeType), null)
        } else {
            runCatching {
                context.contentResolver.notifyChange(Uri.parse(track.uri), null)
                context.contentResolver.notifyChange(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, null)
            }
        }
    }

    fun mediaUri(trackId: Long): Uri =
        ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, trackId)
}
