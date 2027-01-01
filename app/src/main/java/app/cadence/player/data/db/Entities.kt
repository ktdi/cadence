package app.cadence.player.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "audiobook_progress")
data class AudiobookProgressEntity(
    @PrimaryKey val bookId: String,
    val trackId: Long,
    val positionMs: Long,
    val updatedAt: Long,
)

@Entity(tableName = "queues")
data class QueueEntity(
    @PrimaryKey val id: Long,
    val name: String,
    val currentIndex: Int,
    val positionMs: Long,
    val shuffleEnabled: Boolean,
    val repeatMode: String,
    val shuffleOrder: String,
    val sortOrder: Int,
)

@Entity(
    tableName = "queue_items",
    primaryKeys = ["queueId", "position"],
    indices = [Index("queueId")],
)
data class QueueItemEntity(
    val queueId: Long,
    val position: Int,
    val trackId: Long,
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "playlist_items",
    primaryKeys = ["playlistId", "position"],
    indices = [Index("playlistId")],
)
data class PlaylistItemEntity(
    val playlistId: Long,
    val position: Int,
    val trackId: Long,
)

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val trackId: Long,
    val addedAt: Long,
)

@Entity(tableName = "play_stats")
data class PlayStatsEntity(
    @PrimaryKey val trackId: Long,
    val playCount: Int,
    val lastPlayedAt: Long,
)

@Entity(tableName = "eq_presets")
data class EqPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val bandLevels: String,
    val bassBoost: Int,
    val virtualizer: Int,
    val reverb: Int,
    val builtIn: Boolean,
)

@Entity(tableName = "lyrics_offsets")
data class LyricsOffsetEntity(
    @PrimaryKey val trackId: Long,
    val offsetMs: Long,
)

@Entity(tableName = "meta")
data class MetaEntity(
    @PrimaryKey val key: String,
    val value: String,
)
