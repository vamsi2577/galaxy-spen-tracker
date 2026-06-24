package com.vamsi.spenguard.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vamsi.spenguard.data.db.SpenEvent
import com.vamsi.spenguard.data.repository.SpenEventRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import javax.inject.Inject

data class HistoryUiState(
    val events: List<SpenEvent> = emptyList(),
    val isLoading: Boolean = true
)

@HiltViewModel
class HistoryViewModel @Inject constructor(
    repository: SpenEventRepository
) : ViewModel() {

    val uiState: StateFlow<HistoryUiState> = repository.allEvents
        .map { HistoryUiState(events = it, isLoading = false) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HistoryUiState()
        )
}
