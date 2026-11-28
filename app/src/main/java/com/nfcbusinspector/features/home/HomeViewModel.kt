package com.nfcbusinspector.features.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nfcbusinspector.data.repositories.ScanHistoryRepository
import com.nfcbusinspector.domain.models.DeviceNfcCapabilityReport
import com.nfcbusinspector.domain.models.NfcAvailabilityState
import com.nfcbusinspector.nfc.CardScanResult
import com.nfcbusinspector.nfc.NfcCapabilityChecker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class HomeUiState(
    val capabilityReport: DeviceNfcCapabilityReport = DeviceNfcCapabilityReport(
        availabilityState = NfcAvailabilityState.SUPPORTED_AND_ENABLED,
        isHardwareSupported = true,
        isNfcEnabled = true,
        deviceManufacturer = "Samsung",
        deviceModel = "Android Device",
        androidReleaseVersion = "14",
        androidSdkInt = 34,
        supportsNxpMifareClassicFeature = false,
        exposedTechnologyClasses = emptyList()
    ),
    val recentScans: List<CardScanResult> = emptyList(),
    val isLoading: Boolean = false
) {
    val nfcAvailability: NfcAvailabilityState
        get() = capabilityReport.availabilityState
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val nfcCapabilityChecker: NfcCapabilityChecker,
    scanHistoryRepository: ScanHistoryRepository
) : ViewModel() {

    private val capabilityReportFlow = MutableStateFlow(
        nfcCapabilityChecker.inspectDeviceCapabilities()
    )

    val uiState: StateFlow<HomeUiState> = combine(
        capabilityReportFlow,
        scanHistoryRepository.observeRecentScans(limit = 5)
    ) { report, recent ->
        HomeUiState(
            capabilityReport = report,
            recentScans = recent,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(
            capabilityReport = capabilityReportFlow.value,
            isLoading = true
        )
    )

    fun refreshNfcAvailability() {
        capabilityReportFlow.value = nfcCapabilityChecker.inspectDeviceCapabilities()
    }
}
