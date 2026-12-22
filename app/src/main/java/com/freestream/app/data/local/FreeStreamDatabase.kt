package com.freestream.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FavoriteAnimeEntity::class,
        WatchHistoryEntity::class,
        DownloadedEpisodeEntity::class,
        WatchedEpisodeEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class FreeStreamDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun watchHistoryDao(): WatchHistoryDao
    abstract fun downloadDao(): DownloadDao
    abstract fun watchedEpisodeDao(): WatchedEpisodeDao

    companion object {
        @Volatile
        private var INSTANCE: FreeStreamDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE watch_history ADD COLUMN positionMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE watch_history ADD COLUMN durationMs INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS downloaded_episodes (
                        episodeId TEXT NOT NULL PRIMARY KEY,
                        animeSlug TEXT NOT NULL,
                        animeTitle TEXT NOT NULL,
                        animePoster TEXT NOT NULL,
                        episodeNumber REAL NOT NULL,
                        episodeTitle TEXT NOT NULL,
                        quality TEXT NOT NULL,
                        fileName TEXT NOT NULL,
                        fileUri TEXT NOT NULL,
                        systemDownloadId INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        downloadedBytes INTEGER NOT NULL DEFAULT 0,
                        totalBytes INTEGER NOT NULL DEFAULT 0,
                        downloadedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloaded_episodes ADD COLUMN errorMessage TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS watched_episodes (
                        episodeId TEXT NOT NULL PRIMARY KEY,
                        animeSlug TEXT NOT NULL,
                        watchedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_watched_episodes_animeSlug ON watched_episodes(animeSlug)"
                )
                // Seed existing last-watched episodes from watch_history so users keep their progress
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO watched_episodes (episodeId, animeSlug, watchedAt)
                    SELECT episodeId, animeSlug, watchedAt FROM watch_history
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): FreeStreamDatabase {
            return INSTANCE ?: synchronized(this) {
                Room.databaseBuilder(
                    context.applicationContext,
                    FreeStreamDatabase::class.java,
                    "freestream_local.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
