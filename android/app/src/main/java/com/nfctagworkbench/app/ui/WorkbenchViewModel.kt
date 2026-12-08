package com.nfctagworkbench.app.ui

import android.app.Application
import android.nfc.Tag
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nfctagworkbench.app.data.HistoryRecordEntry
import com.nfctagworkbench.app.data.ScanHistoryDatabase
import com.nfctagworkbench.app.data.WorkbenchPreferences
import com.nfctagworkbench.app.data.WorkbenchSettings
import com.nfctagworkbench.app.nfc.NfcTagEngine
import com.nfctagworkbench.app.nfc.TagInspectionSnapshot
import com.nfctagworkbench.app.nfc.TagOperationOutcome
import com.nfctagworkbench.diagnostic.DiagnosticReport
import com.nfctagworkbench.diagnostic.DiagnosticReportSerializer
import com.nfctagworkbench.diagnostic.DiagnosticTextFormatter
import com.nfctagworkbench.diagnostic.NdefPayloadCodec
import com.nfctagworkbench.diagnostic.WritableNdefDraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class NfcHardwareStatus {
    ENABLED,
    DISABLED,
    UNSUPPORTED
}

enum class ArmedNfcMode {
    READ,
    WRITE,
    CLEAR,
    LOCK
}

enum class BannerTone {
    INFO,
    SUCCESS,
    WARNING,
    ERROR
}

data class OperationBanner(
    val title: String,
    val message: String,
    val tone: BannerTone
)

enum class WorkbenchTab(val label: String) {
    READ("Read"),
    WRITE("Write"),
    TOOLS("Tools"),
    HISTORY("History"),
    SETTINGS("Settings")
}

data class WorkbenchUiState(
    val selectedTab: WorkbenchTab = WorkbenchTab.READ,
    val nfcStatus: NfcHardwareStatus = NfcHardwareStatus.ENABLED,
    val armedMode: ArmedNfcMode = ArmedNfcMode.READ,
    val isProcessingTag: Boolean = false,
    val lastSnapshot: TagInspectionSnapshot? = null,
    val revealSessionUid: Boolean = false,
    val banner: OperationBanner? = null,
    val writeQueue: List<WritableNdefDraft> = emptyList(),
    val history: List<HistoryRecordEntry> = emptyList(),
    val historyFilter: String = "all",
    val settings: WorkbenchSettings = WorkbenchSettings()
) {
    val estimatedWriteBytes: Int
        get() = writeQueue.sumOf { NdefPayloadCodec.encode(it).estimatedMessageBytes() }
}

class WorkbenchViewModel(application: Application) : AndroidViewModel(application) {
    private val database = ScanHistoryDatabase(application)
    private val preferences = WorkbenchPreferences(application)

    private val _uiState = MutableStateFlow(
        WorkbenchUiState(
            settings = preferences.load()
        )
    )
    val uiState: StateFlow<WorkbenchUiState> = _uiState.asStateFlow()

    init {
        refreshHistory()
    }

    fun selectTab(tab: WorkbenchTab) {
        _uiState.update { state ->
            // Disarm destructive/write modes if user navigates away from Write/Tools tabs
            val nextMode = when {
                state.armedMode == ArmedNfcMode.WRITE && tab != WorkbenchTab.WRITE -> ArmedNfcMode.READ
                (state.armedMode == ArmedNfcMode.CLEAR || state.armedMode == ArmedNfcMode.LOCK) && tab != WorkbenchTab.TOOLS -> ArmedNfcMode.READ
                else -> state.armedMode
            }
            state.copy(selectedTab = tab, armedMode = nextMode)
        }
    }

    fun updateNfcStatus(status: NfcHardwareStatus) {
        _uiState.update { it.copy(nfcStatus = status) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    fun toggleRevealSessionUid() {
        _uiState.update { it.copy(revealSessionUid = !it.revealSessionUid) }
    }

    fun addDraftToWriteQueue(draft: WritableNdefDraft) {
        _uiState.update { it.copy(writeQueue = it.writeQueue + draft) }
    }

    fun removeDraftFromWriteQueue(index: Int) {
        _uiState.update { state ->
            if (index !in state.writeQueue.indices) state
            else state.copy(writeQueue = state.writeQueue.filterIndexed { i, _ -> i != index })
        }
    }

    fun clearWriteQueue() {
        _uiState.update { it.copy(writeQueue = emptyList(), armedMode = ArmedNfcMode.READ) }
    }

    fun armWriteMode() {
        if (_uiState.value.writeQueue.isEmpty()) {
            _uiState.update {
                it.copy(
                    banner = OperationBanner(
                        title = "Add a Record First",
                        message = "Add at least one NDEF record to the message queue before arming Write Mode.",
                        tone = BannerTone.WARNING
                    )
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                armedMode = ArmedNfcMode.WRITE,
                banner = OperationBanner(
                    title = "Write Mode Armed",
                    message = "Hold a writable NFC tag steady against the back of your device. Existing NDEF records will be overwritten.",
                    tone = BannerTone.INFO
                )
            )
        }
    }

    fun armClearMode() {
        _uiState.update {
            it.copy(
                armedMode = ArmedNfcMode.CLEAR,
                banner = OperationBanner(
                    title = "Clear / Erase Mode Armed",
                    message = "Hold a writable NFC tag against the back of your device to erase all standard NDEF records.",
                    tone = BannerTone.WARNING
                )
            )
        }
    }

    fun armLockMode() {
        _uiState.update {
            it.copy(
                armedMode = ArmedNfcMode.LOCK,
                banner = OperationBanner(
                    title = "Permanent Lock Mode Armed",
                    message = "Hold a writable NDEF tag against your device to lock it permanently read-only. This cannot be undone.",
                    tone = BannerTone.ERROR
                )
            )
        }
    }

    fun disarmToReadMode() {
        _uiState.update { it.copy(armedMode = ArmedNfcMode.READ, banner = null) }
    }

    fun onTagDiscovered(tag: Tag) {
        if (_uiState.value.isProcessingTag) return
        val mode = _uiState.value.armedMode
        val queueSnapshot = _uiState.value.writeQueue

        _uiState.update { it.copy(isProcessingTag = true) }

        viewModelScope.launch(Dispatchers.IO) {
            val outcome = when (mode) {
                ArmedNfcMode.READ -> NfcTagEngine.readTag(tag)
                ArmedNfcMode.WRITE -> NfcTagEngine.writeTag(tag, queueSnapshot)
                ArmedNfcMode.CLEAR -> NfcTagEngine.clearTag(tag)
                ArmedNfcMode.LOCK -> NfcTagEngine.lockTag(tag)
            }

            if (outcome is TagOperationOutcome.Success && _uiState.value.settings.autoSaveHistory) {
                runCatching { database.saveReport(outcome.snapshot.report) }
            }
            val latestHistory = runCatching { database.listAll() }.getOrDefault(_uiState.value.history)

            _uiState.update { state ->
                when (outcome) {
                    is TagOperationOutcome.Success -> state.copy(
                        isProcessingTag = false,
                        // Always disarm WRITE/CLEAR/LOCK immediately after one tag to avoid accidental second-card writes
                        armedMode = ArmedNfcMode.READ,
                        lastSnapshot = outcome.snapshot,
                        revealSessionUid = !state.settings.maskUidByDefault,
                        history = latestHistory,
                        banner = OperationBanner(
                            title = outcome.title,
                            message = outcome.detail,
                            tone = BannerTone.SUCCESS
                        )
                    )
                    is TagOperationOutcome.Failure -> state.copy(
                        isProcessingTag = false,
                        armedMode = ArmedNfcMode.READ,
                        history = latestHistory,
                        banner = OperationBanner(
                            title = outcome.title,
                            message = outcome.message,
                            tone = BannerTone.ERROR
                        )
                    )
                }
            }
        }
    }

    fun updateLastTagLabel(label: String) {
        val current = _uiState.value.lastSnapshot ?: return
        val sanitized = label.trim().take(120).ifEmpty { null }
        val updatedReport = current.report.copy(
            card = current.report.card.copy(userCardLabel = sanitized)
        )
        val updatedSnapshot = current.copy(report = updatedReport)
        _uiState.update { it.copy(lastSnapshot = updatedSnapshot) }
        viewModelScope.launch(Dispatchers.IO) {
            if (_uiState.value.settings.autoSaveHistory) {
                runCatching { database.saveReport(updatedReport) }
                refreshHistory()
            }
        }
    }

    fun updateHistoryLabel(scanId: String, label: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = runCatching { database.updateUserLabel(scanId, label) }.getOrNull()
            refreshHistory()
            if (updated != null && _uiState.value.lastSnapshot?.report?.scanId == scanId) {
                _uiState.update { s ->
                    s.copy(lastSnapshot = s.lastSnapshot?.copy(report = updated))
                }
            }
        }
    }

    fun setHistoryFilter(filter: String) {
        _uiState.update { it.copy(historyFilter = filter) }
    }

    fun deleteHistoryEntry(scanId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { database.deleteById(scanId) }
            refreshHistory()
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { database.clearAll() }
            refreshHistory()
            _uiState.update {
                it.copy(
                    banner = OperationBanner(
                        title = "History Cleared",
                        message = "All local scan records were permanently deleted from this device.",
                        tone = BannerTone.INFO
                    )
                )
            }
        }
    }

    fun setMaskUidByDefault(enabled: Boolean) {
        preferences.setMaskUidByDefault(enabled)
        _uiState.update {
            it.copy(
                settings = it.settings.copy(maskUidByDefault = enabled),
                revealSessionUid = !enabled
            )
        }
    }

    fun setAutoSaveHistory(enabled: Boolean) {
        preferences.setAutoSaveHistory(enabled)
        _uiState.update {
            it.copy(settings = it.settings.copy(autoSaveHistory = enabled))
        }
    }

    fun exportReportAsJson(report: DiagnosticReport): String =
        DiagnosticReportSerializer.serialize(report)

    fun exportReportAsText(report: DiagnosticReport): String =
        DiagnosticTextFormatter.formatReadableText(report)

    private fun refreshHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            val entries = runCatching { database.listAll() }.getOrDefault(emptyList())
            _uiState.update { it.copy(history = entries) }
        }
    }
}
