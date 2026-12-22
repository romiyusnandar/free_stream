package com.freestream.app.data.local

import androidx.room.Entity
import androidx.room.Index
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
    val watchedAt: Long = System.currentTimeMillis(),
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
) {
    val formattedEpisodeNumber: String
        get() = if (episodeNumber % 1.0 == 0.0) {
            episodeNumber.toInt().toString()
        } else {
            episodeNumber.toString()
        }

    val progressFraction: Float
        get() = if (durationMs > 0L) {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val formattedProgressTime: String?
        get() = if (durationMs > 0L && positionMs > 0L) {
            "${formatDuration(positionMs)} / ${formatDuration(durationMs)}"
        } else {
            null
        }
}

@Entity(tableName = "downloaded_episodes")
data class DownloadedEpisodeEntity(
    @PrimaryKey val episodeId: String,
    val animeSlug: String,
    val animeTitle: String,
    val animePoster: String,
    val episodeNumber: Double,
    val episodeTitle: String,
    val quality: String,
    val fileName: String,
    val fileUri: String,
    val systemDownloadId: Long,
    val status: String, // QUEUED, DOWNLOADING, COMPLETED, FAILED
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val downloadedAt: Long = System.currentTimeMillis(),
    val errorMessage: String = ""
) {
    val formattedEpisodeNumber: String
        get() = if (episodeNumber % 1.0 == 0.0) {
            episodeNumber.toInt().toString()
        } else {
            episodeNumber.toString()
        }

    val progressFraction: Float
        get() = if (totalBytes > 0L) {
            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

@Entity(
    tableName = "watched_episodes",
    indices = [Index(value = ["animeSlug"])]
)
data class WatchedEpisodeEntity(
    @PrimaryKey val episodeId: String,
    val animeSlug: String,
    val watchedAt: Long = System.currentTimeMillis()
)

private fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}
