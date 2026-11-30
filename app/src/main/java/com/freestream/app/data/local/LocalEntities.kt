package com.freestream.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorite_anime")
data class FavoriteAnimeEntity(
    @PrimaryKey val slug: String,
    val animeId: String,
    val title: String,
    val poster: String,
    val rating: String,
    val status: String,
    val type: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val animeSlug: String,
    val animeTitle: String,
    val animePoster: String,
    val episodeId: String,
    val episodeNumber: Double,
    val episodeTitle: String,
    val watchedAt: Long = System.currentTimeMillis()
) {
    val formattedEpisodeNumber: String
        get() = if (episodeNumber % 1.0 == 0.0) {
            episodeNumber.toInt().toString()
        } else {
            episodeNumber.toString()
        }
}
