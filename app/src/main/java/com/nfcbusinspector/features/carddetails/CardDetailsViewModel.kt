package com.nfcbusinspector.features.carddetails

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nfcbusinspector.data.repositories.ScanHistoryRepository
import com.nfcbusinspector.features.diagnostics.DiagnosticReport
import com.nfcbusinspector.features.diagnostics.DiagnosticReportGenerator
import com.nfcbusinspector.features.diagnostics.DiagnosticReportValidator
import com.nfcbusinspector.nfc.CardScanResult
import com.nfcbusinspector.nfc.NfcCapabilityChecker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CardDetailsUiState(
    val isLoading: Boolean = true,
    val scanResult: CardScanResult? = null,
    val includeRawUidForOwnedTestTag: Boolean = false,
    val diagnosticReport: DiagnosticReport? = null,
    val formattedTextReport: String = "",
    val formattedJsonReport: String = "",
    val exportFeedbackMessage: String? = null
)

@HiltViewModel
class CardDetailsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val scanHistoryRepository: ScanHistoryRepository,
    private val nfcCapabilityChecker: NfcCapabilityChecker,
    private val diagnosticReportGenerator: DiagnosticReportGenerator
) : ViewModel() {

    private val scanId: String? = savedStateHandle["scanId"]

    private val _uiState = MutableStateFlow(CardDetailsUiState(isLoading = true))
    val uiState: StateFlow<CardDetailsUiState> = _uiState.asStateFlow()

    init {
        loadScanDetails()
    }

    fun loadScanDetails(overrideScanId: String? = null) {
        val targetId = overrideScanId ?: scanId
        if (targetId.isNullOrBlank()) {
            _uiState.value = CardDetailsUiState(isLoading = false, scanResult = null)
            return
        }
        viewModelScope.launch {
            val record = scanHistoryRepository.getScanById(targetId)
            rebuildReportState(record, includeRawUid = false)
        }
    }

    /**
     * Deliberate per-export toggle to include the raw UID strictly for a user-confirmed test tag.
     * Always defaults to `false`.
     */
    fun setIncludeRawUidForOwnedTestTag(includeRawUid: Boolean) {
        val currentScan = _uiState.value.scanResult ?: return
        rebuildReportState(currentScan, includeRawUid = includeRawUid)
    }

    fun notifyExportFeedback(message: String?) {
        _uiState.update { it.copy(exportFeedbackMessage = message) }
    }

    private fun rebuildReportState(record: CardScanResult?, includeRawUid: Boolean) {
        if (record == null) {
            _uiState.value = CardDetailsUiState(isLoading = false, scanResult = null)
            return
        }
        val capability = nfcCapabilityChecker.inspectDeviceCapabilities()
        val effectiveIncludeRaw = includeRawUid && !record.rawUidInMemoryOnly.isNullOrBlank()
        val report = diagnosticReportGenerator.buildReport(
            scan = record,
            deviceCapability = capability,
            includeRawUidForOwnedTestTag = effectiveIncludeRaw
        )
        val textReport = diagnosticReportGenerator.formatAsPlainText(report)
        val jsonReport = diagnosticReportGenerator.formatAsVersionedJson(report)

        val jsonValidation = DiagnosticReportValidator.validateJsonExport(
            jsonString = jsonReport,
            rawUidThatMustBeRedactedWhenNotOptedIn = record.rawUidInMemoryOnly,
            includeRawUidOptIn = effectiveIncludeRaw
        )
        val textValidation = DiagnosticReportValidator.validatePlainTextExport(
            plainText = textReport,
            rawUidThatMustBeRedactedWhenNotOptedIn = record.rawUidInMemoryOnly,
            includeRawUidOptIn = effectiveIncludeRaw
        )
        val validationWarning = listOfNotNull(
            jsonValidation.errorReason,
            textValidation.errorReason
        ).joinToString(" ").takeIf { it.isNotBlank() }

        _uiState.value = CardDetailsUiState(
            isLoading = false,
            scanResult = record,
            includeRawUidForOwnedTestTag = effectiveIncludeRaw,
            diagnosticReport = report,
            formattedTextReport = textReport,
            formattedJsonReport = jsonReport,
            exportFeedbackMessage = validationWarning
        )
    }
}
