package app.cadence.player.data.media

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import app.cadence.player.domain.FolderPaths
import app.cadence.player.domain.Track
import app.cadence.player.domain.TrackFingerprint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MediaStoreScanner(private val context: Context) {
    suspend fun scanFingerprints(): List<TrackFingerprint> = withContext(Dispatchers.IO) {
        val fingerprints = ArrayList<TrackFingerprint>()
        val collection = audioCollection()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.SIZE,
        )
        context.contentResolver.query(
            collection,
            projection,
            "${MediaStore.Audio.Media.IS_MUSIC} != 0",
            null,
            null,
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val modifiedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            while (cursor.moveToNext()) {
                fingerprints += TrackFingerprint(
                    id = cursor.getLong(idCol),
                    dateModifiedSec = cursor.getLong(modifiedCol),
                    sizeBytes = cursor.getLong(sizeCol),
                )
            }
        }
        fingerprints
    }

    suspend fun scanAll(): List<Track> = withContext(Dispatchers.IO) {
        queryTracks(selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0", args = null)
    }

    suspend fun scanIds(ids: Collection<Long>): List<Track> = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext emptyList()
        val tracks = ArrayList<Track>(ids.size)
        ids.chunked(400).forEach { chunk ->
            val placeholders = chunk.joinToString(",") { "?" }
            tracks += queryTracks(
                selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media._ID} IN ($placeholders)",
                args = chunk.map { it.toString() }.toTypedArray(),
            )
        }
        tracks
    }

    fun albumArtUri(albumId: Long): Uri =
        ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId)

    private fun queryTracks(selection: String, args: Array<String>?): List<Track> {
        val tracks = ArrayList<Track>()
        val collection = audioCollection()
        context.contentResolver.query(
            collection,
            fullProjection(),
            selection,
            args,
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
            val modifiedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            val composerCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.COMPOSER)
            val displayNameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
            val albumArtistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ARTIST)
            val genreCol = cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
            val discCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISC_NUMBER)
            val relativeCol = cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            val volumeCol = cursor.getColumnIndex(MediaStore.Audio.Media.VOLUME_NAME)
            val bitrateCol = cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
            val volumeRoots = volumeRoots()

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val dataPath = cursor.getString(dataCol).orEmpty()
                val relative = if (relativeCol >= 0) cursor.getString(relativeCol).orEmpty() else ""
                val volumeName = if (volumeCol >= 0) cursor.getString(volumeCol).orEmpty() else ""
                val displayName = if (displayNameCol >= 0) cursor.getString(displayNameCol).orEmpty() else ""
                val volumeRoot = volumeRoots[volumeName] ?: volumeRoots[MediaStore.VOLUME_EXTERNAL_PRIMARY].orEmpty()
                val path = FolderPaths.filePath(dataPath, relative, displayName, volumeRoot)
                val folderPath = FolderPaths.fromMediaStore(dataPath.ifBlank { path }, relative, volumeRoot)
                val folderName = FolderPaths.name(folderPath).ifBlank { "Music" }
                val rawTrack = cursor.getInt(trackCol)
                val trackNumber = if (rawTrack >= 1000) rawTrack % 1000 else rawTrack
                val discNumber = when {
                    discCol >= 0 -> cursor.getString(discCol)?.substringBefore('/')?.toIntOrNull() ?: 1
                    rawTrack >= 1000 -> rawTrack / 1000
                    else -> 1
                }
                tracks += Track(
                    id = id,
                    uri = ContentUris.withAppendedId(collection, id).toString(),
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
                    dateModifiedSec = cursor.getLong(modifiedCol),
                    sizeBytes = cursor.getLong(sizeCol),
                    mimeType = cursor.getString(mimeCol).orEmpty(),
                    folderPath = folderPath,
                    folderName = folderName.ifBlank { "Music" },
                    albumId = cursor.getLong(albumIdCol),
                    artistId = cursor.getLong(artistIdCol),
                    composer = cursor.getString(composerCol).orEmpty(),
                    bitrate = if (bitrateCol >= 0) cursor.getInt(bitrateCol) else 0,
                )
            }
        }
        return tracks
    }

    private fun fullProjection(): Array<String> {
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
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.COMPOSER,
            MediaStore.Audio.Media.DISPLAY_NAME,
        )
        if (Build.VERSION.SDK_INT >= 29) {
            projection += MediaStore.Audio.Media.RELATIVE_PATH
            projection += MediaStore.Audio.Media.VOLUME_NAME
        }
        if (Build.VERSION.SDK_INT >= 30) {
            projection += MediaStore.Audio.Media.ALBUM_ARTIST
            projection += MediaStore.Audio.Media.GENRE
            projection += MediaStore.Audio.Media.DISC_NUMBER
            projection += MediaStore.Audio.Media.BITRATE
        }
        return projection.toTypedArray()
    }

    private fun volumeRoots(): Map<String, String> {
        val roots = linkedMapOf<String, String>()
        val primary = Environment.getExternalStorageDirectory()?.absolutePath.orEmpty()
        if (primary.isNotBlank()) {
            roots[MediaStore.VOLUME_EXTERNAL] = primary
            roots[MediaStore.VOLUME_EXTERNAL_PRIMARY] = primary
        }
        val storageRoots = context.getExternalFilesDirs(null).orEmpty().mapNotNull { dir ->
            val path = dir?.absolutePath ?: return@mapNotNull null
            val marker = "/Android/"
            if (marker in path) path.substringBefore(marker) else null
        }
        if (Build.VERSION.SDK_INT >= 29) {
            MediaStore.getExternalVolumeNames(context).forEach { volume ->
                if (volume.equals(MediaStore.VOLUME_EXTERNAL_PRIMARY, ignoreCase = true)) {
                    if (primary.isNotBlank()) roots[volume] = primary
                } else {
                    val match = storageRoots.firstOrNull { root ->
                        root.contains(volume, ignoreCase = true)
                    }
                    if (match != null) roots[volume] = match
                }
            }
        } else {
            storageRoots.forEachIndexed { index, root ->
                if (index == 0 && primary.isNotBlank()) {
                    roots.putIfAbsent(MediaStore.VOLUME_EXTERNAL, primary)
                } else {
                    roots.putIfAbsent(root.substringAfterLast('/'), root)
                }
            }
        }
        storageRoots.forEach { root ->
            roots.putIfAbsent(root.substringAfterLast('/').lowercase(), root)
        }
        return roots
    }

    private fun audioCollection(): Uri =
        if (Build.VERSION.SDK_INT >= 29) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

    private fun String?.orUnknown(fallback: String): String {
        val value = this?.trim().orEmpty()
        return if (value.isEmpty() || value == "<unknown>") fallback else value
    }
}
