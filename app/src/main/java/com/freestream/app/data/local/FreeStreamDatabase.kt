package com.freestream.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [FavoriteAnimeEntity::class, WatchHistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class FreeStreamDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun watchHistoryDao(): WatchHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: FreeStreamDatabase? = null

        fun getInstance(context: Context): FreeStreamDatabase {
            return INSTANCE ?: synchronized(this) {
                Room.databaseBuilder(
                    context.applicationContext,
                    FreeStreamDatabase::class.java,
                    "freestream_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
