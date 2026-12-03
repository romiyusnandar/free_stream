package com.freestream.app.ui.screens.library

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.freestream.app.data.download.EpisodeDownloadManager
import com.freestream.app.data.local.DownloadedEpisodeEntity
import com.freestream.app.data.local.FavoriteAnimeEntity
import com.freestream.app.data.local.WatchHistoryEntity
import com.freestream.app.data.repository.AnimeRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LibraryViewModel(private val repository: AnimeRepository) : ViewModel() {

    val favorites: StateFlow<List<FavoriteAnimeEntity>> = repository
        .observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val history: StateFlow<List<WatchHistoryEntity>> = repository
        .observeWatchHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val downloads: StateFlow<List<DownloadedEpisodeEntity>> = repository
        .observeAllDownloads()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun syncDownloads(context: Context) {
        viewModelScope.launch {
            EpisodeDownloadManager.syncActiveDownloads(context, repository.downloadDao)
        }
    }

    fun deleteDownload(context: Context, item: DownloadedEpisodeEntity) {
        viewModelScope.launch {
            EpisodeDownloadManager.deleteDownload(context, repository.downloadDao, item)
        }
    }

    fun deleteDownloads(context: Context, items: List<DownloadedEpisodeEntity>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            for (item in items) {
                EpisodeDownloadManager.deleteDownload(context, repository.downloadDao, item)
            }
        }
    }

    fun importLocalVideos(context: Context, uris: List<Uri>, onResult: (Int) -> Unit) {
        viewModelScope.launch {
            val imported = EpisodeDownloadManager.importLocalVideosFromUris(
                context = context,
                downloadDao = repository.downloadDao,
                uris = uris
            )
            onResult(imported)
        }
    }

    fun retryDownload(
        context: Context,
        item: DownloadedEpisodeEntity,
        onResult: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = EpisodeDownloadManager.retryDownload(context, repository, item)
            onResult(res.message)
        }
    }

    fun retryFailedDownloads(
        context: Context,
        failedItems: List<DownloadedEpisodeEntity>,
        onResult: (String) -> Unit
    ) {
        if (failedItems.isEmpty()) return
        viewModelScope.launch {
            var ok = 0
            var fail = 0
            for (item in failedItems.sortedBy { it.episodeNumber }) {
                val res = EpisodeDownloadManager.retryDownload(context, repository, item)
                if (res.success) ok++ else fail++
            }
            val msg = when {
                ok > 0 && fail > 0 -> "Mengulang $ok episode • $fail masih gagal"
                ok > 0 -> "Mengulang $ok episode"
                else -> "Gagal mengulang unduhan"
            }
            onResult(msg)
        }
    }

    fun removeFavorite(slug: String) {
        viewModelScope.launch { repository.removeFavorite(slug) }
    }

    fun removeHistoryItem(slug: String) {
        viewModelScope.launch { repository.removeHistoryItem(slug) }
    }

    fun clearAllHistory() {
        viewModelScope.launch { repository.clearAllHistory() }
    }

    class Factory(private val repository: AnimeRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LibraryViewModel(repository) as T
        }
    }
}
