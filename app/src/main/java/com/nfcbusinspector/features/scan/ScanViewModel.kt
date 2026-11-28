package com.nfcbusinspector.features.scan

import android.app.Activity
import android.nfc.Tag
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nfcbusinspector.data.local.preferences.UserPreferencesRepository
import com.nfcbusinspector.data.repositories.ScanHistoryRepository
import com.nfcbusinspector.domain.models.ActiveScanPhase
import com.nfcbusinspector.domain.models.DeviceNfcCapabilityReport
import com.nfcbusinspector.domain.models.NfcAvailabilityState
import com.nfcbusinspector.nfc.NfcCapabilityChecker
import com.nfcbusinspector.nfc.NfcReaderController
import com.nfcbusinspector.nfc.RawTagSnapshot
import com.nfcbusinspector.nfc.TagTechnologyInspector
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

data class ScanUiState(
    val capabilityReport: DeviceNfcCapabilityReport,
    val phase: ActiveScanPhase = ActiveScanPhase.WAITING_FOR_CARD,
    val isForegroundReaderModeActive: Boolean = false,
    val statusDetailMessage: String? = null,
    val completedScanId: String? = null
) {
    val availability: NfcAvailabilityState
        get() = capabilityReport.availabilityState
}

@HiltViewModel
class ScanViewModel @Inject constructor(
    private val nfcCapabilityChecker: NfcCapabilityChecker,
    private val nfcReaderController: NfcReaderController,
    private val tagTechnologyInspector: TagTechnologyInspector,
    private val scanHistoryRepository: ScanHistoryRepository,
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO

    private val isScanInFlight = AtomicBoolean(false)
    private var activeScanJob: Job? = null

    private val _uiState = MutableStateFlow(createInitialState())
    val uiState: StateFlow<ScanUiState> = _uiState.asStateFlow()

    private fun createInitialState(): ScanUiState {
        val capability = nfcCapabilityChecker.inspectDeviceCapabilities()
        val initialPhase = when (capability.availabilityState) {
            NfcAvailabilityState.SUPPORTED_AND_ENABLED -> ActiveScanPhase.WAITING_FOR_CARD
            NfcAvailabilityState.SUPPORTED_BUT_DISABLED -> ActiveScanPhase.NFC_DISABLED
            NfcAvailabilityState.UNSUPPORTED_HARDWARE -> ActiveScanPhase.NFC_UNSUPPORTED
        }
        return ScanUiState(
            capabilityReport = capability,
            phase = initialPhase,
            isForegroundReaderModeActive = false
        )
    }

    fun onScreenResumed(activity: Activity?) {
        val capability = nfcCapabilityChecker.inspectDeviceCapabilities()
        val nextPhase = when (capability.availabilityState) {
            NfcAvailabilityState.SUPPORTED_AND_ENABLED -> {
                if (_uiState.value.phase == ActiveScanPhase.NFC_DISABLED ||
                    _uiState.value.phase == ActiveScanPhase.NFC_UNSUPPORTED
                ) {
                    ActiveScanPhase.WAITING_FOR_CARD
                } else {
                    _uiState.value.phase
                }
            }
            NfcAvailabilityState.SUPPORTED_BUT_DISABLED -> ActiveScanPhase.NFC_DISABLED
            NfcAvailabilityState.UNSUPPORTED_HARDWARE -> ActiveScanPhase.NFC_UNSUPPORTED
        }

        val readerActive = if (activity != null &&
            capability.availabilityState == NfcAvailabilityState.SUPPORTED_AND_ENABLED
        ) {
            nfcReaderController.enableForegroundReaderMode(activity, ::onTagDiscovered)
        } else {
            false
        }

        _uiState.update {
            it.copy(
                capabilityReport = capability,
                phase = nextPhase,
                isForegroundReaderModeActive = readerActive
            )
        }
    }

    fun onScreenPausedOrDisposed(activity: Activity?) {
        cancelActiveScan()
        if (activity != null) {
            nfcReaderController.disableForegroundReaderMode(activity)
        }
        _uiState.update {
            it.copy(isForegroundReaderModeActive = false)
        }
    }

    /**
     * Cancels any in-flight scan operation and resets the scan state safely.
     */
    fun cancelActiveScan() {
        activeScanJob?.cancel()
        activeScanJob = null
        isScanInFlight.set(false)
        val currentReaderActive = _uiState.value.isForegroundReaderModeActive
        _uiState.value = createInitialState().copy(isForegroundReaderModeActive = currentReaderActive)
    }

    /**
     * Handles live Android [Tag] discovery on a background coroutine without blocking the main thread.
     * Debounces rapid repeated taps while a scan is already in flight or completed.
     */
    fun onTagDiscovered(tag: Tag) {
        if (_uiState.value.completedScanId != null) return
        if (!isScanInFlight.compareAndSet(false, true)) return

        activeScanJob = viewModelScope.launch {
            try {
                _uiState.update {
                    it.copy(
                        phase = ActiveScanPhase.CARD_DETECTED,
                        statusDetailMessage = "Card detected in RF field. Inspecting exposed technologies (read-only)…"
                    )
                }

                val result = withContext(ioDispatcher) {
                    tagTechnologyInspector.inspectTag(tag)
                }
                val persistRawOptIn = userPreferencesRepository.preferencesFlow.first().allowRawTestTagUidStorage
                scanHistoryRepository.saveScan(result, persistRawUidForTestTag = persistRawOptIn)

                if (result.errorDetails != null) {
                    _uiState.update {
                        it.copy(
                            phase = ActiveScanPhase.SCAN_ERROR,
                            statusDetailMessage = result.errorDetails,
                            completedScanId = result.scanId
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            phase = ActiveScanPhase.COMPLETE,
                            completedScanId = result.scanId
                        )
                    }
                }
            } finally {
                isScanInFlight.set(false)
            }
        }
    }

    /**
     * Processes a pre-extracted [RawTagSnapshot] through the debounced scan pipeline.
     */
    internal fun processTagSnapshot(snapshot: RawTagSnapshot) {
        if (_uiState.value.completedScanId != null) return
        if (!isScanInFlight.compareAndSet(false, true)) return

        activeScanJob = viewModelScope.launch {
            try {
                _uiState.update {
                    it.copy(
                        phase = ActiveScanPhase.READING_PUBLIC_DATA,
                        statusDetailMessage = "Inspecting exposed TagTechnology list (read-only)…"
                    )
                }

                val result = tagTechnologyInspector.buildScanResult(snapshot)
                val persistRawOptIn = userPreferencesRepository.preferencesFlow.first().allowRawTestTagUidStorage
                scanHistoryRepository.saveScan(result, persistRawUidForTestTag = persistRawOptIn)

                when {
                    result.errorDetails != null -> {
                        _uiState.update {
                            it.copy(
                                phase = ActiveScanPhase.SCAN_ERROR,
                                statusDetailMessage = result.errorDetails
                            )
                        }
                    }
                    snapshot.techList.isEmpty() -> {
                        _uiState.update {
                            it.copy(
                                phase = ActiveScanPhase.UNSUPPORTED_TECHNOLOGY,
                                statusDetailMessage = "Tag exposed zero recognized Android TagTechnology interfaces."
                            )
                        }
                    }
                    else -> {
                        _uiState.update {
                            it.copy(
                                phase = ActiveScanPhase.COMPLETE,
                                completedScanId = result.scanId
                            )
                        }
                    }
                }
            } finally {
                isScanInFlight.set(false)
            }
        }
    }

    fun resetToWaiting() {
        cancelActiveScan()
    }

    fun reportScanError(message: String) {
        isScanInFlight.set(false)
        _uiState.update {
            it.copy(
                phase = ActiveScanPhase.SCAN_ERROR,
                statusDetailMessage = message
            )
        }
    }

    fun reportUnsupportedTechnology(message: String) {
        isScanInFlight.set(false)
        _uiState.update {
            it.copy(
                phase = ActiveScanPhase.UNSUPPORTED_TECHNOLOGY,
                statusDetailMessage = message
            )
        }
    }
}
