package app.cadence.player.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        QueueEntity::class,
        QueueItemEntity::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class,
        FavoriteEntity::class,
        PlayStatsEntity::class,
        EqPresetEntity::class,
        LyricsOffsetEntity::class,
        MetaEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class CadenceDatabase : RoomDatabase() {
    abstract fun queueDao(): QueueDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun playStatsDao(): PlayStatsDao
    abstract fun eqPresetDao(): EqPresetDao
    abstract fun lyricsOffsetDao(): LyricsOffsetDao
    abstract fun metaDao(): MetaDao

    companion object {
        fun create(context: Context): CadenceDatabase =
            Room.databaseBuilder(context, CadenceDatabase::class.java, "cadence.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
