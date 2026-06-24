package com.vamsi.spenguard.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vamsi.spenguard.data.db.SpenEvent
import com.vamsi.spenguard.data.prefs.SpenPreferences
import com.vamsi.spenguard.data.repository.SpenEventRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val penIsOut: Boolean = false,
    val activeEvent: SpenEvent? = null,
    val recentEvents: List<SpenEvent> = emptyList(),
    val isLoading: Boolean = true
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: SpenEventRepository,
    private val prefs: SpenPreferences
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        prefs.penIsOut,
        repository.activeEvent,
        repository.recentEvents
    ) { penIsOut, activeEvent, recent ->
        HomeUiState(
            penIsOut = penIsOut,
            activeEvent = activeEvent,
            recentEvents = recent,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )

    fun onIHaveIt() {
        viewModelScope.launch {
            repository.onManualDismiss()
        }
    }
}
