package com.freestream.app.ui.screens.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.freestream.app.data.remote.AnimeListItem
import com.freestream.app.data.repository.AnimeRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExploreUiState(
    val query: String = "",
    val selectedStatus: String? = null,
    val selectedDay: String? = null,
    val items: List<AnimeListItem> = emptyList(),
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val error: String? = null
)

class ExploreViewModel(private val repository: AnimeRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(ExploreUiState())
    val uiState: StateFlow<ExploreUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    init {
        loadCatalog(reset = true)
    }

    fun onQueryChange(newQuery: String) {
        _uiState.update { it.copy(query = newQuery) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(350)
            if (newQuery.isBlank()) {
                loadCatalog(reset = true)
            } else {
                performSearch(newQuery.trim())
            }
        }
    }

    fun onStatusSelected(status: String?) {
        _uiState.update { it.copy(selectedStatus = status, query = "") }
        loadCatalog(reset = true)
    }

    fun onDaySelected(day: String?) {
        _uiState.update { it.copy(selectedDay = day, query = "") }
        loadCatalog(reset = true)
    }

    fun loadNextPage() {
        val state = _uiState.value
        if (state.query.isNotBlank() || state.isLoading || state.isLoadingMore) return
        if (state.currentPage >= state.totalPages) return
        loadCatalog(reset = false)
    }

    fun retry() {
        val q = _uiState.value.query.trim()
        if (q.isNotBlank()) {
            viewModelScope.launch { performSearch(q) }
        } else {
            loadCatalog(reset = true)
        }
    }

    private suspend fun performSearch(query: String) {
        _uiState.update { it.copy(isLoading = true, error = null) }
        try {
            val results = repository.searchAnime(query)
            _uiState.update {
                it.copy(
                    items = results,
                    currentPage = 1,
                    totalPages = 1,
                    isLoading = false
                )
            }
        } catch (e: Exception) {
            _uiState.update {
                it.copy(isLoading = false, error = e.localizedMessage ?: "Pencarian gagal")
            }
        }
    }

    private fun loadCatalog(reset: Boolean) {
        viewModelScope.launch {
            val nextPage = if (reset) 1 else _uiState.value.currentPage + 1
            _uiState.update {
                if (reset) it.copy(isLoading = true, error = null)
                else it.copy(isLoadingMore = true, error = null)
            }
            try {
                val response = repository.getAnimeList(
                    page = nextPage,
                    limit = 24,
                    status = _uiState.value.selectedStatus,
                    day = _uiState.value.selectedDay
                )
                _uiState.update { state ->
                    val merged = if (reset) response.data else (state.items + response.data).distinctBy { it.slug }
                    state.copy(
                        items = merged,
                        currentPage = response.meta.currentPage,
                        totalPages = response.meta.totalPages,
                        isLoading = false,
                        isLoadingMore = false
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        error = e.localizedMessage ?: "Gagal memuat katalog"
                    )
                }
            }
        }
    }

    class Factory(private val repository: AnimeRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ExploreViewModel(repository) as T
        }
    }
}
