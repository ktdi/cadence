package app.cadence.player.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import app.cadence.player.domain.Track
import app.cadence.player.domain.TrackFingerprint

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: Long,
    val uri: String,
    val path: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumArtist: String,
    val genre: String,
    val durationMs: Long,
    val trackNumber: Int,
    val discNumber: Int,
    val year: Int,
    val dateAddedSec: Long,
    val dateModifiedSec: Long,
    val sizeBytes: Long,
    val mimeType: String,
    val folderPath: String,
    val folderName: String,
    val albumId: Long,
    val artistId: Long,
    val composer: String,
    val bitrate: Int,
) {
    fun toTrack(): Track = Track(
        id = id,
        uri = uri,
        path = path,
        title = title,
        artist = artist,
        album = album,
        albumArtist = albumArtist,
        genre = genre,
        durationMs = durationMs,
        trackNumber = trackNumber,
        discNumber = discNumber,
        year = year,
        dateAddedSec = dateAddedSec,
        dateModifiedSec = dateModifiedSec,
        sizeBytes = sizeBytes,
        mimeType = mimeType,
        folderPath = folderPath,
        folderName = folderName,
        albumId = albumId,
        artistId = artistId,
        composer = composer,
        bitrate = bitrate,
    )

    fun fingerprint(): TrackFingerprint = TrackFingerprint(id, dateModifiedSec, sizeBytes)

    companion object {
        fun from(track: Track): TrackEntity = TrackEntity(
            id = track.id,
            uri = track.uri,
            path = track.path,
            title = track.title,
            artist = track.artist,
            album = track.album,
            albumArtist = track.albumArtist,
            genre = track.genre,
            durationMs = track.durationMs,
            trackNumber = track.trackNumber,
            discNumber = track.discNumber,
            year = track.year,
            dateAddedSec = track.dateAddedSec,
            dateModifiedSec = track.dateModifiedSec,
            sizeBytes = track.sizeBytes,
            mimeType = track.mimeType,
            folderPath = track.folderPath,
            folderName = track.folderName,
            albumId = track.albumId,
            artistId = track.artistId,
            composer = track.composer,
            bitrate = track.bitrate,
        )
    }
}

data class TrackFingerprintRow(
    val id: Long,
    val dateModifiedSec: Long,
    val sizeBytes: Long,
) {
    fun toFingerprint(): TrackFingerprint = TrackFingerprint(id, dateModifiedSec, sizeBytes)
}

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks ORDER BY title COLLATE NOCASE ASC")
    suspend fun getAll(): List<TrackEntity>

    @Query("SELECT id, dateModifiedSec, sizeBytes FROM tracks")
    suspend fun getFingerprints(): List<TrackFingerprintRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<TrackEntity>)

    @Query("DELETE FROM tracks WHERE id IN (:ids)")
    suspend fun deleteIds(ids: List<Long>)

    @Query("DELETE FROM tracks")
    suspend fun clear()

    @Transaction
    suspend fun applyDiff(upserts: List<TrackEntity>, removedIds: List<Long>) {
        removedIds.chunked(400).forEach { chunk ->
            if (chunk.isNotEmpty()) deleteIds(chunk)
        }
        upserts.chunked(400).forEach { chunk ->
            if (chunk.isNotEmpty()) upsertAll(chunk)
        }
    }
}
