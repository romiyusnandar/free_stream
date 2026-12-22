package com.freestream.app.ui.screens.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.freestream.app.data.remote.AnimeListItem
import com.freestream.app.data.repository.AnimeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

val SCHEDULE_DAYS = listOf(
    "Senin",
    "Selasa",
    "Rabu",
    "Kamis",
    "Jumat",
    "Sabtu",
    "Minggu"
)

fun currentIndonesianDayName(): String {
    return when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> "Senin"
        Calendar.TUESDAY -> "Selasa"
        Calendar.WEDNESDAY -> "Rabu"
        Calendar.THURSDAY -> "Kamis"
        Calendar.FRIDAY -> "Jumat"
        Calendar.SATURDAY -> "Sabtu"
        Calendar.SUNDAY -> "Minggu"
        else -> "Senin"
    }
}

data class ScheduleUiState(
    val todayDay: String = currentIndonesianDayName(),
    val selectedDay: String = currentIndonesianDayName(),
    val itemsByDay: Map<String, List<AnimeListItem>> = emptyMap(),
    val loadingDays: Set<String> = emptySet(),
    val errorByDay: Map<String, String> = emptyMap()
) {
    val currentItems: List<AnimeListItem>
        get() = itemsByDay[selectedDay].orEmpty()

    val isCurrentLoading: Boolean
        get() = selectedDay in loadingDays

    val currentError: String?
        get() = errorByDay[selectedDay]
}

class ScheduleViewModel(private val repository: AnimeRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(ScheduleUiState())
    val uiState: StateFlow<ScheduleUiState> = _uiState.asStateFlow()

    init {
        loadDay(_uiState.value.selectedDay)
    }

    fun selectDay(day: String) {
        if (day !in SCHEDULE_DAYS) return
        _uiState.update { it.copy(selectedDay = day) }
        val state = _uiState.value
        if (day !in state.itemsByDay && day !in state.loadingDays) {
            loadDay(day)
        }
    }

    fun retryCurrentDay() {
        loadDay(_uiState.value.selectedDay, forceRefresh = true)
    }

    private fun loadDay(day: String, forceRefresh: Boolean = false) {
        if (!forceRefresh && day in _uiState.value.itemsByDay) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    loadingDays = it.loadingDays + day,
                    errorByDay = it.errorByDay - day
                )
            }
            try {
                val response = repository.getAnimeList(
                    page = 1,
                    limit = 50,
                    status = "Ongoing",
                    day = day
                )
                _uiState.update {
                    it.copy(
                        itemsByDay = it.itemsByDay + (day to response.data),
                        loadingDays = it.loadingDays - day,
                        errorByDay = it.errorByDay - day
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        loadingDays = it.loadingDays - day,
                        errorByDay = it.errorByDay + (day to (e.localizedMessage ?: "Gagal memuat jadwal $day"))
                    )
                }
            }
        }
    }

    class Factory(private val repository: AnimeRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ScheduleViewModel(repository) as T
        }
    }
}
