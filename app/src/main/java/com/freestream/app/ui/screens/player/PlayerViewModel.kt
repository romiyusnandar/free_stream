package com.freestream.app.ui.screens.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.freestream.app.data.remote.AnimeDetail
import com.freestream.app.data.remote.EpisodeSummary
import com.freestream.app.data.remote.ResolvedPlayback
import com.freestream.app.data.remote.StreamExtractor
import com.freestream.app.data.remote.StreamSource
import com.freestream.app.data.repository.AnimeRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlayerUiState(
    val isLoading: Boolean = true,
    val isResolvingStream: Boolean = false,
    val error: String? = null,
    val anime: AnimeDetail? = null,
    val allEpisodes: List<EpisodeSummary> = emptyList(),
    val currentEpisode: EpisodeSummary? = null,
    val selectedStream: StreamSource? = null,
    val resolvedPlayback: ResolvedPlayback? = null,
    val ascendingOrder: Boolean = false,
    val reportMessage: String? = null
)

class PlayerViewModel(
    private val animeSlug: String,
    initialEpisodeId: String,
    private val repository: AnimeRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    val isFavorite: StateFlow<Boolean> = repository
        .observeIsFavorite(animeSlug)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private var resolveJob: Job? = null

    init {
        loadEpisode(initialEpisodeId)
    }

    private fun pickBestStream(streams: List<StreamSource>): StreamSource? {
        // Prefer Filedon (supports native ad-free ExoPlayer extraction), 720p first
        return streams.firstOrNull {
            it.serverName.equals("filedon", ignoreCase = true) && it.quality.contains("720")
        } ?: streams.firstOrNull {
            it.serverName.equals("filedon", ignoreCase = true)
        } ?: streams.firstOrNull {
            it.quality.contains("720")
        } ?: streams.firstOrNull()
    }

    fun loadEpisode(episodeId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, reportMessage = null) }
            try {
                val detailRes = repository.getAnimeDetail(animeSlug)
                val episodes = detailRes.episodes.sortedBy { it.episodeNumber }
                val target = episodes.find { it.id == episodeId }
                    ?: episodes.firstOrNull()

                if (target == null) {
                    _uiState.update {
                        it.copy(isLoading = false, error = "Episode tidak ditemukan")
                    }
                    return@launch
                }

                val defaultStream = pickBestStream(target.streams)

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        anime = detailRes.data,
                        allEpisodes = episodes,
                        currentEpisode = target,
                        selectedStream = defaultStream,
                        resolvedPlayback = null
                    )
                }

                if (defaultStream != null) {
                    resolveStream(defaultStream)
                }

                repository.recordWatchHistory(
                    animeSlug = detailRes.data.slug,
                    animeTitle = detailRes.data.displayTitle,
                    animePoster = detailRes.data.poster,
                    episodeId = target.id,
                    episodeNumber = target.episodeNumber,
                    episodeTitle = target.title
                )
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = e.localizedMessage ?: "Gagal memuat episode"
                    )
                }
            }
        }
    }

    fun selectStream(stream: StreamSource) {
        _uiState.update {
            it.copy(
                selectedStream = stream,
                resolvedPlayback = null,
                reportMessage = null
            )
        }
        resolveStream(stream)
    }

    fun reloadCurrentStream() {
        val current = _uiState.value.selectedStream ?: return
        resolveStream(current)
    }

    private fun resolveStream(stream: StreamSource) {
        resolveJob?.cancel()
        resolveJob = viewModelScope.launch {
            _uiState.update { it.copy(isResolvingStream = true) }
            val resolved = StreamExtractor.resolve(stream.url)
            _uiState.update {
                it.copy(
                    isResolvingStream = false,
                    resolvedPlayback = resolved
                )
            }
        }
    }

    fun selectEpisode(episode: EpisodeSummary) {
        val anime = _uiState.value.anime ?: return
        val defaultStream = pickBestStream(episode.streams)
        _uiState.update {
            it.copy(
                currentEpisode = episode,
                selectedStream = defaultStream,
                resolvedPlayback = null,
                reportMessage = null
            )
        }
        if (defaultStream != null) {
            resolveStream(defaultStream)
        }
        viewModelScope.launch {
            repository.recordWatchHistory(
                animeSlug = anime.slug,
                animeTitle = anime.displayTitle,
                animePoster = anime.poster,
                episodeId = episode.id,
                episodeNumber = episode.episodeNumber,
                episodeTitle = episode.title
            )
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

    fun reportCurrentStream() {
        val state = _uiState.value
        val anime = state.anime ?: return
        val ep = state.currentEpisode ?: return
        val stream = state.selectedStream

        val desc = if (stream != null) {
            "Server ${stream.serverName} (${stream.quality}) tidak dapat diputar"
        } else {
            "Episode ${ep.formattedNumber} tidak dapat diputar"
        }

        viewModelScope.launch {
            runCatching {
                repository.reportBrokenStream(
                    animeId = anime.id,
                    episodeId = ep.id,
                    reason = "video_not_playing",
                    description = desc
                )
            }.onSuccess {
                _uiState.update { it.copy(reportMessage = "Laporan berhasil dikirim. Terima kasih!") }
            }.onFailure {
                _uiState.update { it.copy(reportMessage = "Gagal mengirim laporan.") }
            }
        }
    }

    class Factory(
        private val animeSlug: String,
        private val episodeId: String,
        private val repository: AnimeRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PlayerViewModel(animeSlug, episodeId, repository) as T
        }
    }
}
