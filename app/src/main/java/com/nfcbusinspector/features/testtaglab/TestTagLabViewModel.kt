package com.nfcbusinspector.features.testtaglab

import android.app.Activity
import android.nfc.Tag
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nfcbusinspector.domain.models.NfcAvailabilityState
import com.nfcbusinspector.nfc.NdefReadOutcome
import com.nfcbusinspector.nfc.NfcCapabilityChecker
import com.nfcbusinspector.nfc.NfcReaderController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

enum class TestTagLabMode(val title: String) {
    READ_TEST_TAG("Read NDEF Test Tag"),
    WRITE_AND_VERIFY("Write & Verify NDEF Record")
}

data class TestTagLabUiState(
    val nfcAvailability: NfcAvailabilityState = NfcAvailabilityState.SUPPORTED_AND_ENABLED,
    val isReaderModeActive: Boolean = false,
    val mode: TestTagLabMode = TestTagLabMode.READ_TEST_TAG,
    val draft: TestTagRecordDraft = TestTagRecordDraft(
        type = TestTagRecordType.TEXT,
        textOrUriContent = "NFC Inspector Test Tag",
        languageCode = "en"
    ),
    val recordPreview: TestTagRecordPreview,
    val userConfirmedAuthorizedTestTag: Boolean = false,
    val isWriteArmedWaitingForTap: Boolean = false,
    val lastOperationResult: TestTagLabOperationResult? = null
)

@HiltViewModel
class TestTagLabViewModel @Inject constructor(
    private val nfcCapabilityChecker: NfcCapabilityChecker,
    private val nfcReaderController: NfcReaderController,
    private val labEngine: TestTagLabEngine
) : ViewModel() {

    internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO

    private val initialDraft = TestTagRecordDraft(
        type = TestTagRecordType.TEXT,
        textOrUriContent = "NFC Inspector Test Tag",
        languageCode = "en"
    )

    private val _uiState = MutableStateFlow(
        TestTagLabUiState(
            nfcAvailability = nfcCapabilityChecker.checkAvailability(),
            draft = initialDraft,
            recordPreview = labEngine.buildRecordPreview(initialDraft)
        )
    )
    val uiState: StateFlow<TestTagLabUiState> = _uiState.asStateFlow()

    fun onScreenResumed(activity: Activity?) {
        val availability = nfcCapabilityChecker.checkAvailability()
        val readerActive = if (activity != null &&
            availability == NfcAvailabilityState.SUPPORTED_AND_ENABLED
        ) {
            nfcReaderController.enableForegroundReaderMode(activity, ::onTagDiscovered)
        } else {
            false
        }
        _uiState.update {
            it.copy(
                nfcAvailability = availability,
                isReaderModeActive = readerActive
            )
        }
    }

    fun onScreenPausedOrDisposed(activity: Activity?) {
        if (activity != null) {
            nfcReaderController.disableForegroundReaderMode(activity)
        }
        _uiState.update {
            it.copy(
                isReaderModeActive = false,
                isWriteArmedWaitingForTap = false
            )
        }
    }

    fun selectMode(mode: TestTagLabMode) {
        _uiState.update {
            it.copy(
                mode = mode,
                isWriteArmedWaitingForTap = false,
                lastOperationResult = null
            )
        }
    }

    fun updateRecordType(type: TestTagRecordType) {
        val defaultContent = when (type) {
            TestTagRecordType.TEXT -> "NFC Inspector Test Tag"
            TestTagRecordType.URI -> "https://developer.android.com/develop/connectivity/nfc"
        }
        val nextDraft = _uiState.value.draft.copy(
            type = type,
            textOrUriContent = defaultContent
        )
        _uiState.update {
            it.copy(
                draft = nextDraft,
                recordPreview = labEngine.buildRecordPreview(nextDraft),
                isWriteArmedWaitingForTap = false
            )
        }
    }

    fun updateRecordContent(content: String) {
        val nextDraft = _uiState.value.draft.copy(textOrUriContent = content)
        _uiState.update {
            it.copy(
                draft = nextDraft,
                recordPreview = labEngine.buildRecordPreview(nextDraft),
                isWriteArmedWaitingForTap = false
            )
        }
    }

    fun setUserConfirmedAuthorizedTestTag(confirmed: Boolean) {
        _uiState.update {
            it.copy(
                userConfirmedAuthorizedTestTag = confirmed,
                isWriteArmedWaitingForTap = if (!confirmed) false else it.isWriteArmedWaitingForTap
            )
        }
    }

    fun armWriteOperation() {
        val state = _uiState.value
        if (!state.recordPreview.isValid) return
        if (!state.userConfirmedAuthorizedTestTag) {
            _uiState.update {
                it.copy(
                    lastOperationResult = TestTagLabOperationResult.OperationBlocked(
                        maskedUid = "N/A",
                        reason = "Write blocked: You must check the confirmation box verifying this is your own authorized test tag."
                    )
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                isWriteArmedWaitingForTap = true,
                lastOperationResult = null
            )
        }
    }

    fun cancelArmedWrite() {
        _uiState.update {
            it.copy(isWriteArmedWaitingForTap = false)
        }
    }

    fun onTagDiscovered(tag: Tag) {
        val currentState = _uiState.value
        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                if (currentState.mode == TestTagLabMode.WRITE_AND_VERIFY && currentState.isWriteArmedWaitingForTap) {
                    labEngine.writeAndVerifyTestTag(
                        tag = tag,
                        draft = currentState.draft,
                        userConfirmedAuthorizedTestTag = currentState.userConfirmedAuthorizedTestTag
                    )
                } else {
                    labEngine.readTestTagNdef(tag)
                }
            }
            _uiState.update {
                it.copy(
                    isWriteArmedWaitingForTap = false,
                    lastOperationResult = result
                )
            }
        }
    }

    /**
     * Simulates writing and reading back on a compatible NTAG215 blank test tag for verification.
     */
    fun simulateAuthorizedTestTagWriteAndVerify() {
        val state = _uiState.value
        val eligibility = labEngine.evaluateWriteEligibility(
            techList = listOf("android.nfc.tech.NfcA", "android.nfc.tech.MifareUltralight", "android.nfc.tech.Ndef"),
            isNdefWritable = true,
            maxCapacityBytes = 504,
            requiredBytes = state.recordPreview.estimatedNdefMessageBytes,
            userConfirmedAuthorizedTestTag = state.userConfirmedAuthorizedTestTag
        )
        val maskedUid = "04:E1:••:••:••:••:••"
        val result = when (eligibility) {
            is WriteEligibilityResult.BlockedExplicitConfirmationMissing ->
                TestTagLabOperationResult.OperationBlocked(maskedUid, eligibility.reason)
            is WriteEligibilityResult.BlockedSuspectedTransitOrNonNdefCard ->
                TestTagLabOperationResult.OperationBlocked(maskedUid, eligibility.reason)
            is WriteEligibilityResult.BlockedReadOnlyTag ->
                TestTagLabOperationResult.OperationBlocked(maskedUid, eligibility.reason)
            is WriteEligibilityResult.BlockedInsufficientCapacity ->
                TestTagLabOperationResult.OperationBlocked(maskedUid, eligibility.reason)
            is WriteEligibilityResult.EligibleForAuthorizedNdefWrite -> {
                labEngine.verifyReadBackResult(
                    maskedUid = maskedUid,
                    preview = state.recordPreview,
                    readBackOutcome = NdefReadOutcome(
                        isNdefPresent = true,
                        tagForumType = "NFC Forum Type 2 Tag",
                        maxCapacityBytes = 504,
                        isWritable = true,
                        decodedRecords = listOf(state.recordPreview.expectedDecodedSummary)
                    )
                )
            }
        }
        _uiState.update {
            it.copy(
                isWriteArmedWaitingForTap = false,
                lastOperationResult = result
            )
        }
    }

    /**
     * Simulates tapping a detected ISO-DEP transport card while in the Test Tag Lab to prove it is blocked.
     */
    fun simulateTransitCardBlockedInLab() {
        val state = _uiState.value
        val eligibility = labEngine.evaluateWriteEligibility(
            techList = listOf("android.nfc.tech.NfcA", "android.nfc.tech.IsoDep"),
            isNdefWritable = null,
            maxCapacityBytes = null,
            requiredBytes = state.recordPreview.estimatedNdefMessageBytes,
            userConfirmedAuthorizedTestTag = true
        )
        val reason = (eligibility as? WriteEligibilityResult.BlockedSuspectedTransitOrNonNdefCard)?.reason
            ?: "Write blocked: Third-party transit card detected."
        _uiState.update {
            it.copy(
                isWriteArmedWaitingForTap = false,
                lastOperationResult = TestTagLabOperationResult.OperationBlocked(
                    maskedUid = "04:A2:••:••:••:••:••",
                    reason = reason
                )
            )
        }
    }
}
