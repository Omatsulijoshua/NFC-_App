package com.nfcbusinspector.features.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nfcbusinspector.data.local.preferences.InspectorUserPreferences
import com.nfcbusinspector.data.local.preferences.UserPreferencesRepository
import com.nfcbusinspector.data.repositories.ScanHistoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val allowRawTestTagUidStorage: Boolean = false,
    val statusMessage: String? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val scanHistoryRepository: ScanHistoryRepository
) : ViewModel() {

    private val statusMessageFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        userPreferencesRepository.preferencesFlow,
        statusMessageFlow
    ) { prefs, message ->
        SettingsUiState(
            allowRawTestTagUidStorage = prefs.allowRawTestTagUidStorage,
            statusMessage = message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(
            allowRawTestTagUidStorage = InspectorUserPreferences().allowRawTestTagUidStorage
        )
    )

    fun setAllowRawTestTagUidStorage(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setAllowRawTestTagUidStorage(enabled)
            statusMessageFlow.value = if (enabled) {
                "Raw UID storage enabled for controlled test tags only."
            } else {
                "Raw UID storage disabled (default privacy mode active)."
            }
        }
    }

    fun clearAllLocalData() {
        viewModelScope.launch {
            scanHistoryRepository.clearAllScans()
            userPreferencesRepository.setAllowRawTestTagUidStorage(false)
            statusMessageFlow.value = "All local scan history deleted and privacy preferences reset to default."
        }
    }
}
