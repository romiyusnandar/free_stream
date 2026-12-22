package com.freestream.app.ui.screens.detail

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.freestream.app.data.download.EpisodeDownloadManager
import com.freestream.app.data.local.DownloadedEpisodeEntity
import com.freestream.app.data.local.WatchHistoryEntity
import com.freestream.app.data.remote.AnimeDetail
import com.freestream.app.data.remote.AnimeListItem
import com.freestream.app.data.remote.EpisodeSummary
import com.freestream.app.data.repository.AnimeRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AnimeDetailUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val anime: AnimeDetail? = null,
    val episodes: List<EpisodeSummary> = emptyList(),
    val relatedAnime: List<AnimeListItem> = emptyList(),
    val recommendations: List<AnimeListItem> = emptyList(),
    val ascendingOrder: Boolean = false
)

class AnimeDetailViewModel(
    private val slug: String,
    private val repository: AnimeRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AnimeDetailUiState())
    val uiState: StateFlow<AnimeDetailUiState> = _uiState.asStateFlow()

    val isFavorite: StateFlow<Boolean> = repository
        .observeIsFavorite(slug)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val watchHistory: StateFlow<WatchHistoryEntity?> = repository
        .observeAnimeHistory(slug)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val watchedEpisodeIds: StateFlow<Set<String>> = repository
        .observeWatchedEpisodeIds(slug)
        .map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val downloadsByEpisodeId: StateFlow<Map<String, DownloadedEpisodeEntity>> = repository
        .observeAnimeDownloads(slug)
        .map { list -> list.associateBy { it.episodeId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private val _isQueueingDownload = MutableStateFlow(false)
    val isQueueingDownload: StateFlow<Boolean> = _isQueueingDownload.asStateFlow()

    init {
        loadDetail()
    }

    fun loadDetail() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val (detailRes, recs) = coroutineScope {
                    val detailDeferred = async { repository.getAnimeDetail(slug) }
                    val recDeferred = async {
                        runCatching { repository.getRecommendations(slug, limit = 10) }
                            .getOrDefault(emptyList())
                    }
                    detailDeferred.await() to recDeferred.await()
                }

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        anime = detailRes.data,
                        episodes = detailRes.episodes,
                        relatedAnime = detailRes.relatedAnime,
                        recommendations = recs
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = e.localizedMessage ?: "Gagal memuat detail anime"
                    )
                }
            }
        }
    }

    fun toggleFavorite() {
        val anime = _uiState.value.anime ?: return
        val currentlyFav = isFavorite.value
        viewModelScope.launch {
            repository.toggleFavorite(anime, currentlyFav)
        }
    }

    fun toggleSortOrder() {
        _uiState.update { it.copy(ascendingOrder = !it.ascendingOrder) }
    }

    fun syncDownloads(context: Context) {
        viewModelScope.launch {
            EpisodeDownloadManager.syncActiveDownloads(context, repository.downloadDao)
        }
    }

    fun downloadEpisode(
        context: Context,
        episode: EpisodeSummary,
        preferredQuality: String? = null,
        onResult: (String) -> Unit
    ) {
        val anime = _uiState.value.anime ?: return
        viewModelScope.launch {
            _isQueueingDownload.value = true
            val res = EpisodeDownloadManager.enqueueEpisodeDownload(
                context = context,
                downloadDao = repository.downloadDao,
                anime = anime,
                episode = episode,
                preferredQuality = preferredQuality
            )
            _isQueueingDownload.value = false
            onResult(res.message)
        }
    }

    fun downloadBatch(
        context: Context,
        episodes: List<EpisodeSummary>,
        preferredQuality: String? = null,
        onResult: (String) -> Unit
    ) {
        val anime = _uiState.value.anime ?: return
        if (episodes.isEmpty()) return
        viewModelScope.launch {
            _isQueueingDownload.value = true
            val res = EpisodeDownloadManager.enqueueBatchDownloads(
                context = context,
                downloadDao = repository.downloadDao,
                anime = anime,
                episodes = episodes,
                preferredQuality = preferredQuality
            )
            _isQueueingDownload.value = false
            val msg = buildString {
                if (res.queuedCount > 0) append("Mengunduh ${res.queuedCount} episode")
                if (res.skippedCount > 0) {
                    if (isNotEmpty()) append(" • ")
                    append("${res.skippedCount} sudah ada")
                }
                if (res.failedCount > 0) {
                    if (isNotEmpty()) append(" • ")
                    append("${res.failedCount} gagal")
                }
                if (isEmpty()) append("Tidak ada episode yang bisa diunduh")
            }
            onResult(msg)
        }
    }

    fun deleteDownload(context: Context, item: DownloadedEpisodeEntity) {
        viewModelScope.launch {
            EpisodeDownloadManager.deleteDownload(context, repository.downloadDao, item)
        }
    }

    class Factory(
        private val slug: String,
        private val repository: AnimeRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AnimeDetailViewModel(slug, repository) as T
        }
    }
}
