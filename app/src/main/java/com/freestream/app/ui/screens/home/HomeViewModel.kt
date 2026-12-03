package com.freestream.app.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.freestream.app.data.local.WatchHistoryEntity
import com.freestream.app.data.remote.AnimeListItem
import com.freestream.app.data.repository.AnimeRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val featuredAnime: List<AnimeListItem> = emptyList(),
    val todayDay: String = "",
    val todayAnime: List<AnimeListItem> = emptyList(),
    val ongoingAnime: List<AnimeListItem> = emptyList(),
    val topAnime: List<AnimeListItem> = emptyList()
)

class HomeViewModel(private val repository: AnimeRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    val watchHistory: StateFlow<List<WatchHistoryEntity>> = repository
        .observeWatchHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        loadHomeData()
    }

    fun loadHomeData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val (top, ongoing, today) = coroutineScope {
                    val topDeferred = async { repository.getTopAnime(limit = 12) }
                    val ongoingDeferred = async { repository.getOngoingAnime() }
                    val todayDeferred = async { repository.getTodayAnime() }

                    Triple(
                        topDeferred.await(),
                        ongoingDeferred.await(),
                        todayDeferred.await()
                    )
                }

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        featuredAnime = top.take(5),
                        todayDay = today.day,
                        todayAnime = today.data,
                        ongoingAnime = ongoing,
                        topAnime = top
                    )
                }
            } catch (e: Exception) {
                val friendlyError = if (e is java.net.UnknownHostException || e is java.net.ConnectException) {
                    "Tidak ada koneksi internet. Buka tab Pustaka → Unduhan untuk menonton offline."
                } else {
                    e.localizedMessage ?: "Terjadi kesalahan koneksi"
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = friendlyError
                    )
                }
            }
        }
    }

    class Factory(private val repository: AnimeRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(repository) as T
        }
    }
}
