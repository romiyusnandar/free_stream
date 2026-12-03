package com.freestream.app.ui.screens.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.freestream.app.data.download.EpisodeDownloadManager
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
    val resumePositionMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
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
    private var latestKnownPositionMs: Long = 0L

    init {
        loadEpisode(initialEpisodeId)
    }

    private fun pickBestStream(streams: List<StreamSource>): StreamSource? {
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
            val localDownload = repository.getDownload(episodeId)
                ?.takeIf { it.status == EpisodeDownloadManager.STATUS_COMPLETED && it.fileUri.isNotBlank() }

            // 1. Instant 100% offline playback whenever this episode is already downloaded!
            if (localDownload != null) {
                val completedList = repository.getCompletedAnimeDownloads(localDownload.animeSlug)
                val offlineEpisodes = completedList.map { dl ->
                    val src = StreamSource(
                        id = "offline_${dl.episodeId}",
                        serverName = "Offline",
                        url = dl.fileUri,
                        quality = dl.quality
                    )
                    EpisodeSummary(
                        id = dl.episodeId,
                        episodeNumber = dl.episodeNumber,
                        title = dl.episodeTitle,
                        thumbnail = dl.animePoster,
                        streams = listOf(src)
                    )
                }.ifEmpty {
                    val src = StreamSource(
                        id = "offline_${localDownload.episodeId}",
                        serverName = "Offline",
                        url = localDownload.fileUri,
                        quality = localDownload.quality
                    )
                    listOf(
                        EpisodeSummary(
                            id = localDownload.episodeId,
                            episodeNumber = localDownload.episodeNumber,
                            title = localDownload.episodeTitle,
                            thumbnail = localDownload.animePoster,
                            streams = listOf(src)
                        )
                    )
                }

                val offlineTarget = offlineEpisodes.find { it.id == localDownload.episodeId }
                    ?: offlineEpisodes.first()
                val offlineSource = offlineTarget.streams.first()
                val offlineAnime = AnimeDetail(
                    id = localDownload.animeSlug,
                    titleEnglish = localDownload.animeTitle,
                    titleJapanese = localDownload.animeTitle,
                    poster = localDownload.animePoster,
                    slug = localDownload.animeSlug
                )
                val savedHistory = repository.getAnimeHistory(localDownload.animeSlug)
                val resumePos = if (savedHistory != null && savedHistory.episodeId == localDownload.episodeId) {
                    val nearEnd = savedHistory.durationMs > 0L &&
                        savedHistory.positionMs.toFloat() / savedHistory.durationMs.toFloat() >= 0.95f
                    if (nearEnd) 0L else savedHistory.positionMs
                } else {
                    0L
                }
                latestKnownPositionMs = resumePos

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = null,
                        anime = offlineAnime,
                        allEpisodes = offlineEpisodes,
                        currentEpisode = offlineTarget,
                        selectedStream = offlineSource,
                        resolvedPlayback = ResolvedPlayback.NativeVideo(videoUrl = offlineSource.url),
                        resumePositionMs = resumePos
                    )
                }

                repository.recordWatchHistory(
                    animeSlug = localDownload.animeSlug,
                    animeTitle = localDownload.animeTitle,
                    animePoster = localDownload.animePoster,
                    episodeId = localDownload.episodeId,
                    episodeNumber = localDownload.episodeNumber,
                    episodeTitle = localDownload.episodeTitle,
                    positionMs = resumePos,
                    durationMs = savedHistory?.takeIf { it.episodeId == localDownload.episodeId }?.durationMs ?: 0L
                )

                // Silently enrich full episode list in background if internet is available
                launch {
                    runCatching { repository.getAnimeDetail(animeSlug) }.onSuccess { detailRes ->
                        val episodes = detailRes.episodes.sortedBy { it.episodeNumber }
                        val onlineTarget = episodes.find { it.id == episodeId }
                        val mergedTarget = if (onlineTarget != null) {
                            onlineTarget.copy(streams = listOf(offlineSource) + onlineTarget.streams)
                        } else {
                            offlineTarget
                        }
                        _uiState.update { cur ->
                            if (cur.currentEpisode?.id == episodeId) {
                                cur.copy(
                                    anime = detailRes.data,
                                    allEpisodes = episodes,
                                    currentEpisode = mergedTarget
                                )
                            } else {
                                cur
                            }
                        }
                    }
                }
                return@launch
            }

            // 2. Online streaming path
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

                // Restore saved playback position if same episode & not already finished (>95%)
                val savedHistory = repository.getAnimeHistory(detailRes.data.slug)
                val resumePos = if (savedHistory != null && savedHistory.episodeId == target.id) {
                    val nearEnd = savedHistory.durationMs > 0L &&
                        savedHistory.positionMs.toFloat() / savedHistory.durationMs.toFloat() >= 0.95f
                    if (nearEnd) 0L else savedHistory.positionMs
                } else {
                    0L
                }
                latestKnownPositionMs = resumePos

                val defaultStream = pickBestStream(target.streams)

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        anime = detailRes.data,
                        allEpisodes = episodes,
                        currentEpisode = target,
                        selectedStream = defaultStream,
                        resolvedPlayback = null,
                        resumePositionMs = resumePos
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
                    episodeTitle = target.title,
                    positionMs = resumePos,
                    durationMs = savedHistory?.takeIf { it.episodeId == target.id }?.durationMs ?: 0L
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
                resumePositionMs = latestKnownPositionMs,
                reportMessage = null
            )
        }
        resolveStream(stream)
    }

    fun reloadCurrentStream() {
        val current = _uiState.value.selectedStream ?: return
        _uiState.update { it.copy(resumePositionMs = latestKnownPositionMs) }
        resolveStream(current)
    }

    fun setPlaybackSpeed(speed: Float) {
        _uiState.update { it.copy(playbackSpeed = speed) }
    }

    fun savePlaybackProgress(positionMs: Long, durationMs: Long) {
        if (positionMs < 0L || durationMs <= 0L) return
        latestKnownPositionMs = positionMs
        val anime = _uiState.value.anime ?: return
        val ep = _uiState.value.currentEpisode ?: return
        viewModelScope.launch {
            repository.updatePlaybackProgress(
                animeSlug = anime.slug,
                episodeId = ep.id,
                positionMs = positionMs,
                durationMs = durationMs
            )
        }
    }

    fun playNextEpisodeIfAvailable(): Boolean {
        val state = _uiState.value
        val current = state.currentEpisode ?: return false
        val idx = state.allEpisodes.indexOfFirst { it.id == current.id }
        val next = state.allEpisodes.getOrNull(idx + 1) ?: return false
        selectEpisode(next)
        return true
    }

    private fun resolveStream(stream: StreamSource) {
        resolveJob?.cancel()
        if (stream.url.startsWith("content://") || stream.url.startsWith("file://")) {
            _uiState.update {
                it.copy(
                    isResolvingStream = false,
                    resolvedPlayback = ResolvedPlayback.NativeVideo(videoUrl = stream.url)
                )
            }
            return
        }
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
        latestKnownPositionMs = 0L
        viewModelScope.launch {
            val localDownload = repository.getDownload(episode.id)
                ?.takeIf { it.status == EpisodeDownloadManager.STATUS_COMPLETED && it.fileUri.isNotBlank() }
            val offlineSource = localDownload?.let {
                StreamSource(
                    id = "offline_${it.episodeId}",
                    serverName = "Offline",
                    url = it.fileUri,
                    quality = it.quality
                )
            }
            val enrichedEpisode = if (offlineSource != null) {
                episode.copy(streams = listOf(offlineSource) + episode.streams)
            } else {
                episode
            }
            val defaultStream = offlineSource ?: pickBestStream(episode.streams)

            _uiState.update {
                it.copy(
                    currentEpisode = enrichedEpisode,
                    selectedStream = defaultStream,
                    resolvedPlayback = if (offlineSource != null) {
                        ResolvedPlayback.NativeVideo(videoUrl = offlineSource.url)
                    } else {
                        null
                    },
                    resumePositionMs = 0L,
                    reportMessage = null
                )
            }
            if (offlineSource == null && defaultStream != null) {
                resolveStream(defaultStream)
            }
            repository.recordWatchHistory(
                animeSlug = anime.slug,
                animeTitle = anime.displayTitle,
                animePoster = anime.poster,
                episodeId = episode.id,
                episodeNumber = episode.episodeNumber,
                episodeTitle = episode.title,
                positionMs = 0L,
                durationMs = 0L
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
