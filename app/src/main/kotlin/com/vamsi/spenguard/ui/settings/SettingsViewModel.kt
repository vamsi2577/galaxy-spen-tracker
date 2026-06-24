package com.vamsi.spenguard.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vamsi.spenguard.data.prefs.SpenPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val alertDistance: Int = 50,
    val soundEnabled: Boolean = true,
    val vibrateEnabled: Boolean = true,
    val persistentNotification: Boolean = true,
    val historyDays: Int = 30
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefs: SpenPreferences
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        prefs.alertDistanceMeters,
        prefs.alertSoundEnabled,
        prefs.alertVibrateEnabled,
        prefs.persistentNotification,
        prefs.historyRetentionDays
    ) { dist, sound, vibrate, notif, days ->
        SettingsUiState(dist, sound, vibrate, notif, days)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun setAlertDistance(meters: Int) = viewModelScope.launch { prefs.setAlertDistance(meters) }
    fun setSoundEnabled(enabled: Boolean) = viewModelScope.launch { prefs.setAlertSound(enabled) }
    fun setVibrateEnabled(enabled: Boolean) = viewModelScope.launch { prefs.setAlertVibrate(enabled) }
    fun setPersistentNotification(enabled: Boolean) = viewModelScope.launch { prefs.setPersistentNotification(enabled) }
    fun setHistoryDays(days: Int) = viewModelScope.launch { prefs.setHistoryDays(days) }
}
