package app.cadence.player.data.media

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import app.cadence.player.domain.LibraryFilters
import app.cadence.player.domain.LibraryOrganizer
import app.cadence.player.domain.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class MediaStoreScanner(private val context: Context) {
    suspend fun scan(filters: LibraryFilters): List<Track> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<Track>()
        val collection = if (Build.VERSION.SDK_INT >= 29) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.ARTIST_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.COMPOSER,
        )
        if (Build.VERSION.SDK_INT >= 30) {
            projection += MediaStore.Audio.Media.ALBUM_ARTIST
            projection += MediaStore.Audio.Media.GENRE
            projection += MediaStore.Audio.Media.DISC_NUMBER
            projection += MediaStore.Audio.Media.RELATIVE_PATH
            projection += MediaStore.Audio.Media.BITRATE
        }
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        context.contentResolver.query(
            collection,
            projection.toTypedArray(),
            selection,
            null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC",
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val artistIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val yearCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
            val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val composerCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.COMPOSER)
            val albumArtistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ARTIST)
            val genreCol = cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
            val discCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISC_NUMBER)
            val relativeCol = cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            val bitrateCol = cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val path = cursor.getString(dataCol).orEmpty()
                val relative = if (relativeCol >= 0) cursor.getString(relativeCol).orEmpty() else ""
                val folderPath = when {
                    path.isNotBlank() -> File(path).parent.orEmpty()
                    relative.isNotBlank() -> relative.trimEnd('/')
                    else -> ""
                }
                val folderName = folderPath.substringAfterLast('/').ifBlank { folderPath }
                val rawTrack = cursor.getInt(trackCol)
                val trackNumber = if (rawTrack >= 1000) rawTrack % 1000 else rawTrack
                val discNumber = when {
                    discCol >= 0 -> cursor.getString(discCol)?.substringBefore('/')?.toIntOrNull() ?: 1
                    rawTrack >= 1000 -> rawTrack / 1000
                    else -> 1
                }
                val uri = ContentUris.withAppendedId(collection, id).toString()
                tracks += Track(
                    id = id,
                    uri = uri,
                    path = path,
                    title = cursor.getString(titleCol).orUnknown("Unknown title"),
                    artist = cursor.getString(artistCol).orUnknown("Unknown artist"),
                    album = cursor.getString(albumCol).orUnknown("Unknown album"),
                    albumArtist = if (albumArtistCol >= 0) cursor.getString(albumArtistCol).orEmpty() else "",
                    genre = if (genreCol >= 0) cursor.getString(genreCol).orEmpty() else "",
                    durationMs = cursor.getLong(durationCol),
                    trackNumber = trackNumber,
                    discNumber = discNumber,
                    year = cursor.getInt(yearCol),
                    dateAddedSec = cursor.getLong(addedCol),
                    sizeBytes = cursor.getLong(sizeCol),
                    mimeType = cursor.getString(mimeCol).orEmpty(),
                    folderPath = folderPath,
                    folderName = folderName.ifBlank { "Music" },
                    albumId = cursor.getLong(albumIdCol),
                    artistId = cursor.getLong(artistIdCol),
                    composer = cursor.getString(composerCol).orEmpty(),
                    bitrate = if (bitrateCol >= 0) cursor.getInt(bitrateCol) else 0,
                )
                // DISPLAY_NAME is queried so scoped paths still have a filename if DATA is empty.
                cursor.getString(nameCol)
            }
        }
        LibraryOrganizer.applyFilters(tracks, filters)
    }

    fun albumArtUri(albumId: Long): Uri =
        ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId)

    private fun String?.orUnknown(fallback: String): String {
        val value = this?.trim().orEmpty()
        return if (value.isEmpty() || value == "<unknown>") fallback else value
    }
}
