package com.nfcbusinspector.features.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nfcbusinspector.data.repositories.ScanHistoryRepository
import com.nfcbusinspector.nfc.CardScanResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HistoryUiState(
    val scans: List<CardScanResult> = emptyList(),
    val isLoading: Boolean = false
)

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val scanHistoryRepository: ScanHistoryRepository
) : ViewModel() {

    val uiState: StateFlow<HistoryUiState> = scanHistoryRepository
        .observeAllScans()
        .map { scans -> HistoryUiState(scans = scans, isLoading = false) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HistoryUiState(isLoading = true)
        )

    fun deleteScan(scanId: String) {
        viewModelScope.launch {
            scanHistoryRepository.deleteScan(scanId)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            scanHistoryRepository.clearAllScans()
        }
    }
}
