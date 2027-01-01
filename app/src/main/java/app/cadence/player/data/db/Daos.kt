package app.cadence.player.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface QueueDao {
    @Query("SELECT * FROM queues ORDER BY sortOrder ASC")
    fun observeQueues(): Flow<List<QueueEntity>>

    @Query("SELECT * FROM queues ORDER BY sortOrder ASC")
    suspend fun getQueues(): List<QueueEntity>

    @Query("SELECT * FROM queue_items WHERE queueId = :queueId ORDER BY position ASC")
    suspend fun getItems(queueId: Long): List<QueueItemEntity>

    @Query("SELECT * FROM queue_items ORDER BY queueId, position")
    suspend fun getAllItems(): List<QueueItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQueue(queue: QueueEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(items: List<QueueItemEntity>)

    @Query("DELETE FROM queue_items WHERE queueId = :queueId")
    suspend fun deleteItems(queueId: Long)

    @Query("DELETE FROM queues WHERE id = :queueId")
    suspend fun deleteQueue(queueId: Long)

    @Query("DELETE FROM queues")
    suspend fun deleteAllQueues()

    @Query("DELETE FROM queue_items")
    suspend fun deleteAllItems()

    @Query("UPDATE queues SET positionMs = :positionMs WHERE id = :id")
    suspend fun updatePosition(id: Long, positionMs: Long)

    @Query("UPDATE queues SET currentIndex = :index, positionMs = :positionMs WHERE id = :id")
    suspend fun updateIndex(id: Long, index: Int, positionMs: Long)

    @Transaction
    suspend fun replaceQueue(queue: QueueEntity, items: List<QueueItemEntity>) {
        upsertQueue(queue)
        deleteItems(queue.id)
        if (items.isNotEmpty()) upsertItems(items)
    }
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY name COLLATE NOCASE ASC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists ORDER BY name COLLATE NOCASE ASC")
    suspend fun getPlaylists(): List<PlaylistEntity>

    @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun getItems(playlistId: Long): List<PlaylistItemEntity>

    @Query("SELECT * FROM playlist_items")
    suspend fun getAllItems(): List<PlaylistItemEntity>

    @Insert
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylist(playlist: PlaylistEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(items: List<PlaylistItemEntity>)

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId")
    suspend fun deleteItems(playlistId: Long)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("UPDATE playlists SET name = :name, updatedAt = :updatedAt WHERE id = :id")
    suspend fun rename(id: Long, name: String, updatedAt: Long)

    @Transaction
    suspend fun replaceItems(playlistId: Long, items: List<PlaylistItemEntity>) {
        deleteItems(playlistId)
        if (items.isNotEmpty()) upsertItems(items)
    }
}

@Dao
interface FavoriteDao {
    @Query("SELECT trackId FROM favorites")
    fun observeIds(): Flow<List<Long>>

    @Query("SELECT trackId FROM favorites")
    suspend fun getIds(): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun add(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE trackId = :trackId")
    suspend fun remove(trackId: Long)

    @Query("DELETE FROM favorites")
    suspend fun clear()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<FavoriteEntity>)
}

@Dao
interface PlayStatsDao {
    @Query("SELECT * FROM play_stats")
    fun observeAll(): Flow<List<PlayStatsEntity>>

    @Query("SELECT * FROM play_stats")
    suspend fun getAll(): List<PlayStatsEntity>

    @Query("SELECT * FROM play_stats WHERE trackId = :trackId")
    suspend fun get(trackId: Long): PlayStatsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PlayStatsEntity)

    @Query("DELETE FROM play_stats")
    suspend fun clear()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<PlayStatsEntity>)
}

@Dao
interface EqPresetDao {
    @Query("SELECT * FROM eq_presets ORDER BY builtIn DESC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<EqPresetEntity>>

    @Query("SELECT * FROM eq_presets")
    suspend fun getAll(): List<EqPresetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: EqPresetEntity): Long

    @Query("DELETE FROM eq_presets WHERE id = :id AND builtIn = 0")
    suspend fun deleteCustom(id: Long)

    @Query("DELETE FROM eq_presets WHERE builtIn = 0")
    suspend fun clearCustom()
}

@Dao
interface LyricsOffsetDao {
    @Query("SELECT * FROM lyrics_offsets WHERE trackId = :trackId")
    suspend fun get(trackId: Long): LyricsOffsetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LyricsOffsetEntity)
}

@Dao
interface AudiobookProgressDao {
    @Query("SELECT * FROM audiobook_progress")
    suspend fun getAll(): List<AudiobookProgressEntity>

    @Query("SELECT * FROM audiobook_progress WHERE bookId = :bookId")
    suspend fun get(bookId: String): AudiobookProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AudiobookProgressEntity)
}

@Dao
interface MetaDao {
    @Query("SELECT value FROM meta WHERE key = :key")
    suspend fun get(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entity: MetaEntity)
}
