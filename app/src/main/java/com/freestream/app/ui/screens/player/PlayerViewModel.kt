package com.freestream.app.ui.screens.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.freestream.app.data.download.EpisodeDownloadManager
import com.freestream.app.data.local.AppPreferences
import com.freestream.app.data.local.DownloadedEpisodeEntity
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
import kotlinx.coroutines.flow.map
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
    val isPlayingFromLocalStorage: Boolean = false,
    val pendingCellularStream: StreamSource? = null,
    val isPausedForCellularMidPlayback: Boolean = false,
    val resumePositionMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val ascendingOrder: Boolean = false,
    val reportMessage: String? = null
)

class PlayerViewModel(
    private val appContext: Context,
    private val animeSlug: String,
    initialEpisodeId: String,
    private val repository: AnimeRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    val isFavorite: StateFlow<Boolean> = repository
        .observeIsFavorite(animeSlug)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val completedDownloadIds: StateFlow<Set<String>> = repository
        .observeAllDownloads()
        .map { list ->
            list.filter { it.status == EpisodeDownloadManager.STATUS_COMPLETED }
                .map { it.episodeId }
                .toSet()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private var resolveJob: Job? = null
    private var latestKnownPositionMs: Long = 0L
    private var hasConfirmedCellularForSession: Boolean = false
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    init {
        registerCellularNetworkMonitor()
        loadEpisode(initialEpisodeId)
    }

    private fun registerCellularNetworkMonitor() {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                checkCellularMidPlayback()
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                checkCellularMidPlayback()
            }

            override fun onLost(network: Network) {
                // Wi-Fi dropped; active network may now switch to cellular
                checkCellularMidPlayback()
            }
        }
        runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, callback)
            networkCallback = callback
        }
    }

    override fun onCleared() {
        super.onCleared()
        val cb = networkCallback ?: return
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        runCatching { cm?.unregisterNetworkCallback(cb) }
        networkCallback = null
    }

    private fun isOnCellularNetwork(): Boolean {
        return runCatching {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) &&
                !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                !caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        }.getOrDefault(false)
    }

    private fun isOnWifiOrEthernet(): Boolean {
        return runCatching {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        }.getOrDefault(false)
    }

    /**
     * Checks whether an already-running online playback has switched onto cellular data
     * (e.g., Wi-Fi dropped mid-stream or user resumed same episode from mini-player on cellular).
     * Automatically re-arms the protection whenever Wi-Fi/Ethernet reconnects.
     */
    fun checkCellularMidPlayback() {
        if (isOnWifiOrEthernet()) {
            hasConfirmedCellularForSession = false
            return
        }
        val state = _uiState.value
        if (!AppPreferences.warnCellularDataState.value) return
        if (hasConfirmedCellularForSession) return
        if (state.isPlayingFromLocalStorage) return
        if (state.pendingCellularStream != null) return
        if (state.resolvedPlayback == null) return
        if (isOnCellularNetwork()) {
            _uiState.update { it.copy(isPausedForCellularMidPlayback = true) }
        }
    }

    fun confirmCellularPlayback() {
        val state = _uiState.value
        hasConfirmedCellularForSession = true
        val pending = state.pendingCellularStream
        _uiState.update {
            it.copy(
                pendingCellularStream = null,
                isPausedForCellularMidPlayback = false
            )
        }
        if (pending != null) {
            resolveStream(pending)
        }
    }

    fun dismissCellularWarning() {
        _uiState.update {
            it.copy(
                pendingCellularStream = null,
                isPausedForCellularMidPlayback = false
            )
        }
    }

    /**
     * Upgrades an active WebEmbed playback to native ExoPlayer when WebView intercepts
     * a direct HLS (.m3u8) master playlist URL (e.g., VidHide/VidHigh SPA player).
     */
    fun upgradeToNativeHls(m3u8Url: String, referer: String?) {
        val current = _uiState.value.resolvedPlayback
        if (current !is ResolvedPlayback.WebEmbed) return
        _uiState.update {
            it.copy(
                resolvedPlayback = ResolvedPlayback.NativeVideo(
                    videoUrl = m3u8Url,
                    referer = referer
                )
            )
        }
    }

    private fun isLocalUri(url: String): Boolean {
        return url.startsWith("content://") || url.startsWith("file://")
    }

    private fun buildOfflineStreamSource(dl: DownloadedEpisodeEntity, playableUri: String): StreamSource {
        return StreamSource(
            id = "offline_${dl.episodeId}",
            serverName = "Offline",
            url = playableUri,
            quality = dl.quality
        )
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
            _uiState.update {
                it.copy(
                    isLoading = true,
                    error = null,
                    reportMessage = null,
                    isPlayingFromLocalStorage = false
                )
            }

            // 1. Sync active DownloadManager tasks & check local storage first (ZERO mobile data!)
            val localMatch = EpisodeDownloadManager.findLocalDownloadForPlayback(
                context = appContext,
                downloadDao = repository.downloadDao,
                episodeId = episodeId,
                animeSlug = animeSlug
            )

            if (localMatch != null) {
                val localDownload = localMatch.entity
                val playableUri = localMatch.playableUri
                if (playableUri == null) {
                    // File was recorded as COMPLETED but moved/deleted from storage.
                    // Never silently fall back to online streaming to protect user's data!
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isPlayingFromLocalStorage = false,
                            error = "File unduhan tidak ditemukan di penyimpanan (mungkin sudah dipindah atau dihapus). Hapus entri di tab Unduhan jika ingin streaming online."
                        )
                    }
                    return@launch
                }

                val completedList = repository.getCompletedAnimeDownloads(localDownload.animeSlug)
                val offlineEpisodes = completedList.mapNotNull { dl ->
                    val uri = EpisodeDownloadManager.resolveAccessibleLocalUri(appContext, dl)
                        ?: dl.fileUri.takeIf { it.isNotBlank() }
                        ?: return@mapNotNull null
                    val src = buildOfflineStreamSource(dl, uri)
                    EpisodeSummary(
                        id = dl.episodeId,
                        episodeNumber = dl.episodeNumber,
                        title = dl.episodeTitle,
                        thumbnail = dl.animePoster,
                        streams = listOf(src)
                    )
                }.ifEmpty {
                    val src = buildOfflineStreamSource(localDownload, playableUri)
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
                val offlineSource = buildOfflineStreamSource(localDownload, playableUri)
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
                        resolvedPlayback = ResolvedPlayback.NativeVideo(videoUrl = playableUri),
                        isPlayingFromLocalStorage = true,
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

                // Silently enrich full episode list in background for non-imported downloads
                // (never touches selectedStream, resolvedPlayback, or local playback state)
                if (!localDownload.episodeId.startsWith("local_")) {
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
                }
                return@launch
            }

            if (episodeId.startsWith("local_")) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isPlayingFromLocalStorage = false,
                        error = "File video lokal tidak ditemukan di penyimpanan."
                    )
                }
                return@launch
            }

            // 2. Online streaming path (with second local-storage check for imported videos!)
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

                // Second check: match imported local files by (animeSlug / displayTitle + episodeNumber)
                val importedMatch = EpisodeDownloadManager.findLocalDownloadForPlayback(
                    context = appContext,
                    downloadDao = repository.downloadDao,
                    episodeId = target.id,
                    animeSlug = detailRes.data.slug,
                    animeTitle = detailRes.data.displayTitle,
                    episodeNumber = target.episodeNumber
                )

                if (importedMatch != null) {
                    val playableUri = importedMatch.playableUri
                    if (playableUri == null) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isPlayingFromLocalStorage = false,
                                anime = detailRes.data,
                                allEpisodes = episodes,
                                currentEpisode = target,
                                error = "File unduhan tidak ditemukan di penyimpanan (mungkin sudah dipindah atau dihapus). Hapus entri di tab Unduhan jika ingin streaming online."
                            )
                        }
                        return@launch
                    }

                    val offlineSource = buildOfflineStreamSource(importedMatch.entity, playableUri)
                    val mergedTarget = target.copy(streams = listOf(offlineSource) + target.streams)

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = null,
                            anime = detailRes.data,
                            allEpisodes = episodes,
                            currentEpisode = mergedTarget,
                            selectedStream = offlineSource,
                            resolvedPlayback = ResolvedPlayback.NativeVideo(videoUrl = playableUri),
                            isPlayingFromLocalStorage = true,
                            resumePositionMs = resumePos
                        )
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
                        resolvedPlayback = null,
                        isPlayingFromLocalStorage = false,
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
                        isPlayingFromLocalStorage = false,
                        error = e.localizedMessage ?: "Gagal memuat episode"
                    )
                }
            }
        }
    }

    fun selectStream(stream: StreamSource) {
        val local = isLocalUri(stream.url)
        _uiState.update {
            it.copy(
                selectedStream = stream,
                resolvedPlayback = null,
                isPlayingFromLocalStorage = local,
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

    fun savePlaybackProgress(
        positionMs: Long,
        durationMs: Long,
        expectedEpisodeId: String? = null
    ) {
        if (positionMs < 0L || durationMs <= 0L) return
        val anime = _uiState.value.anime ?: return
        val ep = _uiState.value.currentEpisode ?: return
        if (expectedEpisodeId != null && ep.id != expectedEpisodeId) return
        latestKnownPositionMs = positionMs
        repository.saveWatchProgressAsync(
            animeSlug = anime.slug,
            animeTitle = anime.displayTitle,
            animePoster = anime.poster,
            episodeId = ep.id,
            episodeNumber = ep.episodeNumber,
            episodeTitle = ep.title,
            positionMs = positionMs,
            durationMs = durationMs
        )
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
        if (isLocalUri(stream.url)) {
            _uiState.update {
                it.copy(
                    isResolvingStream = false,
                    isPlayingFromLocalStorage = true,
                    pendingCellularStream = null,
                    resolvedPlayback = ResolvedPlayback.NativeVideo(videoUrl = stream.url)
                )
            }
            return
        }
        if (AppPreferences.warnCellularDataState.value &&
            !hasConfirmedCellularForSession &&
            isOnCellularNetwork()
        ) {
            _uiState.update {
                it.copy(
                    isResolvingStream = false,
                    isPlayingFromLocalStorage = false,
                    pendingCellularStream = stream
                )
            }
            return
        }
        resolveJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isResolvingStream = true,
                    isPlayingFromLocalStorage = false,
                    pendingCellularStream = null
                )
            }
            val resolved = StreamExtractor.resolve(stream.url)
            _uiState.update {
                it.copy(
                    isResolvingStream = false,
                    isPlayingFromLocalStorage = false,
                    resolvedPlayback = resolved
                )
            }
        }
    }

    fun selectEpisode(episode: EpisodeSummary) {
        val anime = _uiState.value.anime ?: return
        latestKnownPositionMs = 0L
        viewModelScope.launch {
            val localMatch = EpisodeDownloadManager.findLocalDownloadForPlayback(
                context = appContext,
                downloadDao = repository.downloadDao,
                episodeId = episode.id,
                animeSlug = anime.slug,
                animeTitle = anime.displayTitle,
                episodeNumber = episode.episodeNumber
            )

            if (localMatch != null && localMatch.playableUri == null) {
                _uiState.update {
                    it.copy(
                        currentEpisode = episode,
                        selectedStream = null,
                        resolvedPlayback = null,
                        isPlayingFromLocalStorage = false,
                        error = "File unduhan Episode ${episode.formattedNumber} tidak ditemukan di penyimpanan (mungkin sudah dipindah atau dihapus). Hapus entri di tab Unduhan jika ingin streaming online."
                    )
                }
                return@launch
            }

            val offlineSource = localMatch?.playableUri?.let { uri ->
                buildOfflineStreamSource(localMatch.entity, uri)
            }
            val nonOfflineStreams = episode.streams.filterNot { isLocalUri(it.url) }
            val enrichedEpisode = if (offlineSource != null) {
                episode.copy(streams = listOf(offlineSource) + nonOfflineStreams)
            } else {
                episode
            }
            val defaultStream = offlineSource ?: pickBestStream(episode.streams)

            _uiState.update {
                it.copy(
                    error = null,
                    currentEpisode = enrichedEpisode,
                    selectedStream = defaultStream,
                    resolvedPlayback = if (offlineSource != null) {
                        ResolvedPlayback.NativeVideo(videoUrl = offlineSource.url)
                    } else {
                        null
                    },
                    isPlayingFromLocalStorage = offlineSource != null,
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
        private val appContext: Context,
        private val animeSlug: String,
        private val episodeId: String,
        private val repository: AnimeRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PlayerViewModel(appContext.applicationContext, animeSlug, episodeId, repository) as T
        }
    }
}
