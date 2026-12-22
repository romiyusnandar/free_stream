package com.freestream.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorite_anime ORDER BY addedAt DESC")
    fun observeFavorites(): Flow<List<FavoriteAnimeEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_anime WHERE slug = :slug)")
    fun observeIsFavorite(slug: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(favorite: FavoriteAnimeEntity)

    @Query("DELETE FROM favorite_anime WHERE slug = :slug")
    suspend fun deleteFavorite(slug: String)
}

@Dao
interface WatchHistoryDao {
    @Query("SELECT * FROM watch_history ORDER BY watchedAt DESC")
    fun observeHistory(): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE animeSlug = :slug LIMIT 1")
    fun observeAnimeHistory(slug: String): Flow<WatchHistoryEntity?>

    @Query("SELECT * FROM watch_history WHERE animeSlug = :slug LIMIT 1")
    suspend fun getAnimeHistory(slug: String): WatchHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(history: WatchHistoryEntity)

    @Query(
        "UPDATE watch_history SET positionMs = :positionMs, durationMs = :durationMs, watchedAt = :watchedAt " +
            "WHERE animeSlug = :animeSlug AND episodeId = :episodeId"
    )
    suspend fun updatePlaybackProgress(
        animeSlug: String,
        episodeId: String,
        positionMs: Long,
        durationMs: Long,
        watchedAt: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM watch_history WHERE animeSlug = :slug")
    suspend fun deleteHistoryItem(slug: String)

    @Query("DELETE FROM watch_history")
    suspend fun clearAllHistory()
}

@Dao
interface WatchedEpisodeDao {
    @Query("SELECT episodeId FROM watched_episodes WHERE animeSlug = :slug")
    fun observeWatchedEpisodeIds(slug: String): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun markWatched(watched: WatchedEpisodeEntity)

    @Query("DELETE FROM watched_episodes WHERE episodeId = :episodeId")
    suspend fun unmarkWatched(episodeId: String)

    @Query("DELETE FROM watched_episodes WHERE animeSlug = :slug")
    suspend fun clearWatchedForAnime(slug: String)

    @Query("DELETE FROM watched_episodes")
    suspend fun clearAllWatched()
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloaded_episodes ORDER BY downloadedAt DESC")
    fun observeAllDownloads(): Flow<List<DownloadedEpisodeEntity>>

    @Query("SELECT * FROM downloaded_episodes")
    suspend fun getAllDownloadsOnce(): List<DownloadedEpisodeEntity>

    @Query("SELECT * FROM downloaded_episodes WHERE animeSlug = :slug ORDER BY episodeNumber ASC")
    fun observeAnimeDownloads(slug: String): Flow<List<DownloadedEpisodeEntity>>

    @Query("SELECT * FROM downloaded_episodes WHERE episodeId = :episodeId LIMIT 1")
    suspend fun getDownload(episodeId: String): DownloadedEpisodeEntity?

    @Query("SELECT * FROM downloaded_episodes WHERE status = 'DOWNLOADING'")
    suspend fun getActiveDownloads(): List<DownloadedEpisodeEntity>

    @Query("SELECT * FROM downloaded_episodes WHERE status = 'QUEUED' ORDER BY downloadedAt ASC, episodeNumber ASC")
    suspend fun getQueuedDownloads(): List<DownloadedEpisodeEntity>

    @Query("SELECT * FROM downloaded_episodes WHERE animeSlug = :slug AND status = 'COMPLETED' ORDER BY episodeNumber ASC")
    suspend fun getCompletedAnimeDownloads(slug: String): List<DownloadedEpisodeEntity>

    @Query("SELECT * FROM downloaded_episodes WHERE status = 'COMPLETED'")
    suspend fun getAllCompletedDownloads(): List<DownloadedEpisodeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownload(download: DownloadedEpisodeEntity)

    @Query(
        "UPDATE downloaded_episodes SET status = :status, downloadedBytes = :downloadedBytes, " +
            "totalBytes = :totalBytes, fileUri = :fileUri, errorMessage = :errorMessage WHERE episodeId = :episodeId"
    )
    suspend fun updateDownloadState(
        episodeId: String,
        status: String,
        downloadedBytes: Long,
        totalBytes: Long,
        fileUri: String,
        errorMessage: String = ""
    )

    @Query("DELETE FROM downloaded_episodes WHERE episodeId = :episodeId")
    suspend fun deleteDownload(episodeId: String)

    @Query("DELETE FROM downloaded_episodes")
    suspend fun clearAllDownloads()
}
