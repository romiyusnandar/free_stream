package com.freestream.app.data.repository

import com.freestream.app.data.local.DownloadDao
import com.freestream.app.data.local.DownloadedEpisodeEntity
import com.freestream.app.data.local.FavoriteAnimeEntity
import com.freestream.app.data.local.FavoriteDao
import com.freestream.app.data.local.WatchHistoryDao
import com.freestream.app.data.local.WatchHistoryEntity
import com.freestream.app.data.local.WatchedEpisodeDao
import com.freestream.app.data.local.WatchedEpisodeEntity
import com.freestream.app.data.remote.AnimeDetail
import com.freestream.app.data.remote.AnimeDetailResponse
import com.freestream.app.data.remote.AnimeListItem
import com.freestream.app.data.remote.AnimeListResponse
import com.freestream.app.data.remote.AniverseApiService
import com.freestream.app.data.remote.EpisodeDetail
import com.freestream.app.data.remote.ReportStreamRequest
import com.freestream.app.data.remote.TodayResponse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AnimeRepository(
    private val api: AniverseApiService,
    private val favoriteDao: FavoriteDao,
    private val watchHistoryDao: WatchHistoryDao,
    val downloadDao: DownloadDao,
    private val watchedEpisodeDao: WatchedEpisodeDao
) {
    // Application-lived scope for critical local persistence so Activity/PiP teardown
    // or ViewModel clearance can never cancel an in-flight watch history write.
    private val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    suspend fun getTopAnime(limit: Int = 12): List<AnimeListItem> = api.getTopAnime(limit)

    suspend fun getOngoingAnime(): List<AnimeListItem> = api.getOngoingAnime().ongoing

    suspend fun getTodayAnime(): TodayResponse = api.getTodayAnime()

    suspend fun getAnimeList(
        page: Int = 1,
        limit: Int = 24,
        status: String? = null,
        day: String? = null,
        genre: String? = null
    ): AnimeListResponse = api.getAnimeList(page, limit, status, day, genre)

    suspend fun searchAnime(query: String): List<AnimeListItem> = api.searchAnime(query)

    suspend fun getAnimeDetail(slugOrId: String): AnimeDetailResponse = api.getAnimeDetail(slugOrId)

    suspend fun getRecommendations(slugOrId: String, limit: Int = 10): List<AnimeListItem> =
        api.getRecommendations(slugOrId, limit).data

    suspend fun getEpisodeDetail(id: String): EpisodeDetail = api.getEpisodeDetail(id)

    suspend fun reportBrokenStream(
        animeId: String,
        episodeId: String,
        reason: String = "video_not_playing",
        description: String
    ) {
        api.reportBrokenStream(
            ReportStreamRequest(
                animeId = animeId,
                episodeId = episodeId,
                reason = reason,
                description = description
            )
        )
    }

    // Local Favorites (no auth required)
    fun observeFavorites(): Flow<List<FavoriteAnimeEntity>> = favoriteDao.observeFavorites()

    fun observeIsFavorite(slug: String): Flow<Boolean> = favoriteDao.observeIsFavorite(slug)

    suspend fun toggleFavorite(anime: AnimeDetail, isCurrentlyFavorite: Boolean) {
        if (isCurrentlyFavorite) {
            favoriteDao.deleteFavorite(anime.slug)
        } else {
            favoriteDao.insertFavorite(
                FavoriteAnimeEntity(
                    slug = anime.slug,
                    animeId = anime.id,
                    title = anime.displayTitle,
                    poster = anime.poster,
                    rating = anime.rating,
                    status = anime.status,
                    type = anime.type
                )
            )
        }
    }

    suspend fun removeFavorite(slug: String) = favoriteDao.deleteFavorite(slug)

    // Local Watch History (no auth required)
    fun observeWatchHistory(): Flow<List<WatchHistoryEntity>> = watchHistoryDao.observeHistory()

    fun observeAnimeHistory(slug: String): Flow<WatchHistoryEntity?> =
        watchHistoryDao.observeAnimeHistory(slug)

    suspend fun getAnimeHistory(slug: String): WatchHistoryEntity? =
        watchHistoryDao.getAnimeHistory(slug)

    suspend fun recordWatchHistory(
        animeSlug: String,
        animeTitle: String,
        animePoster: String,
        episodeId: String,
        episodeNumber: Double,
        episodeTitle: String,
        positionMs: Long = 0L,
        durationMs: Long = 0L
    ) = withContext(NonCancellable + Dispatchers.IO) {
        val existing = watchHistoryDao.getAnimeHistory(animeSlug)
        val preservedPos = if (existing != null && existing.episodeId == episodeId && positionMs == 0L) {
            existing.positionMs
        } else {
            positionMs
        }
        val preservedDur = if (existing != null && existing.episodeId == episodeId && durationMs == 0L) {
            existing.durationMs
        } else {
            durationMs
        }
        val now = System.currentTimeMillis()
        watchHistoryDao.upsertHistory(
            WatchHistoryEntity(
                animeSlug = animeSlug,
                animeTitle = animeTitle,
                animePoster = animePoster,
                episodeId = episodeId,
                episodeNumber = episodeNumber,
                episodeTitle = episodeTitle,
                watchedAt = now,
                positionMs = preservedPos,
                durationMs = preservedDur
            )
        )
        watchedEpisodeDao.markWatched(
            WatchedEpisodeEntity(
                episodeId = episodeId,
                animeSlug = animeSlug,
                watchedAt = now
            )
        )
    }

    /**
     * Persists both the active episode and playback progress on an application-lived scope
     * so closing PiP or destroying the Activity cannot cancel the Room transaction.
     */
    fun saveWatchProgressAsync(
        animeSlug: String,
        animeTitle: String,
        animePoster: String,
        episodeId: String,
        episodeNumber: Double,
        episodeTitle: String,
        positionMs: Long,
        durationMs: Long
    ) {
        persistenceScope.launch {
            val now = System.currentTimeMillis()
            watchHistoryDao.upsertHistory(
                WatchHistoryEntity(
                    animeSlug = animeSlug,
                    animeTitle = animeTitle,
                    animePoster = animePoster,
                    episodeId = episodeId,
                    episodeNumber = episodeNumber,
                    episodeTitle = episodeTitle,
                    watchedAt = now,
                    positionMs = positionMs,
                    durationMs = durationMs
                )
            )
            watchedEpisodeDao.markWatched(
                WatchedEpisodeEntity(
                    episodeId = episodeId,
                    animeSlug = animeSlug,
                    watchedAt = now
                )
            )
        }
    }

    suspend fun updatePlaybackProgress(
        animeSlug: String,
        episodeId: String,
        positionMs: Long,
        durationMs: Long
    ) = withContext(NonCancellable + Dispatchers.IO) {
        watchHistoryDao.updatePlaybackProgress(
            animeSlug = animeSlug,
            episodeId = episodeId,
            positionMs = positionMs,
            durationMs = durationMs
        )
    }

    fun observeWatchedEpisodeIds(slug: String): Flow<List<String>> =
        watchedEpisodeDao.observeWatchedEpisodeIds(slug)

    suspend fun setEpisodeWatched(animeSlug: String, episodeId: String, watched: Boolean) =
        withContext(NonCancellable + Dispatchers.IO) {
            if (watched) {
                watchedEpisodeDao.markWatched(
                    WatchedEpisodeEntity(
                        episodeId = episodeId,
                        animeSlug = animeSlug
                    )
                )
            } else {
                watchedEpisodeDao.unmarkWatched(episodeId)
            }
        }

    suspend fun removeHistoryItem(slug: String) = watchHistoryDao.deleteHistoryItem(slug)

    suspend fun clearAllHistory() {
        watchHistoryDao.clearAllHistory()
        watchedEpisodeDao.clearAllWatched()
    }

    // Local Downloads
    fun observeAllDownloads(): Flow<List<DownloadedEpisodeEntity>> = downloadDao.observeAllDownloads()

    fun observeAnimeDownloads(slug: String): Flow<List<DownloadedEpisodeEntity>> =
        downloadDao.observeAnimeDownloads(slug)

    suspend fun getDownload(episodeId: String): DownloadedEpisodeEntity? =
        downloadDao.getDownload(episodeId)

    suspend fun getCompletedAnimeDownloads(slug: String): List<DownloadedEpisodeEntity> =
        downloadDao.getCompletedAnimeDownloads(slug)

    suspend fun getAllCompletedDownloads(): List<DownloadedEpisodeEntity> =
        downloadDao.getAllCompletedDownloads()
}
