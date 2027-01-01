package app.cadence.player.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
        TrackEntity::class,
        AudiobookProgressEntity::class,
    ],
    version = 3,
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
    abstract fun trackDao(): TrackDao
    abstract fun audiobookProgressDao(): AudiobookProgressDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS tracks (
                        id INTEGER NOT NULL PRIMARY KEY,
                        uri TEXT NOT NULL,
                        path TEXT NOT NULL,
                        title TEXT NOT NULL,
                        artist TEXT NOT NULL,
                        album TEXT NOT NULL,
                        albumArtist TEXT NOT NULL,
                        genre TEXT NOT NULL,
                        durationMs INTEGER NOT NULL,
                        trackNumber INTEGER NOT NULL,
                        discNumber INTEGER NOT NULL,
                        year INTEGER NOT NULL,
                        dateAddedSec INTEGER NOT NULL,
                        dateModifiedSec INTEGER NOT NULL,
                        sizeBytes INTEGER NOT NULL,
                        mimeType TEXT NOT NULL,
                        folderPath TEXT NOT NULL,
                        folderName TEXT NOT NULL,
                        albumId INTEGER NOT NULL,
                        artistId INTEGER NOT NULL,
                        composer TEXT NOT NULL,
                        bitrate INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS audiobook_progress (
                        bookId TEXT NOT NULL PRIMARY KEY,
                        trackId INTEGER NOT NULL,
                        positionMs INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        fun create(context: Context): CadenceDatabase =
            Room.databaseBuilder(context, CadenceDatabase::class.java, "cadence.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .fallbackToDestructiveMigration()
                .build()
    }
}
