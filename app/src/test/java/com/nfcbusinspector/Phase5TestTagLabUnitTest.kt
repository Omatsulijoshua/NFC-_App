package com.nfcbusinspector

import com.google.common.truth.Truth.assertThat
import com.nfcbusinspector.domain.models.NfcAvailabilityState
import com.nfcbusinspector.features.testtaglab.TestTagLabEngine
import com.nfcbusinspector.features.testtaglab.TestTagLabMode
import com.nfcbusinspector.features.testtaglab.TestTagLabOperationResult
import com.nfcbusinspector.features.testtaglab.TestTagLabViewModel
import com.nfcbusinspector.features.testtaglab.TestTagRecordDraft
import com.nfcbusinspector.features.testtaglab.TestTagRecordType
import com.nfcbusinspector.features.testtaglab.WriteEligibilityResult
import com.nfcbusinspector.nfc.NdefReadOutcome
import com.nfcbusinspector.nfc.NdefReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class Phase5TestTagLabUnitTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val ndefReader = NdefReader()
    private val engine = TestTagLabEngine(ndefReader)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `TestTagLabEngine builds exact NDEF Text and URI record previews`() {
        val textDraft = TestTagRecordDraft(
            type = TestTagRecordType.TEXT,
            textOrUriContent = "Lab Verification 42",
            languageCode = "en"
        )
        val textPreview = engine.buildRecordPreview(textDraft)
        assertThat(textPreview.isValid).isTrue()
        assertThat(textPreview.expectedDecodedSummary)
            .isEqualTo("Record #1: Text [en]: \"Lab Verification 42\"")
        assertThat(textPreview.estimatedNdefMessageBytes).isGreaterThan(20)
        assertThat(textPreview.payloadHexPreview).isNotEmpty()

        val uriDraft = TestTagRecordDraft(
            type = TestTagRecordType.URI,
            textOrUriContent = "https://developer.android.com/nfc"
        )
        val uriPreview = engine.buildRecordPreview(uriDraft)
        assertThat(uriPreview.isValid).isTrue()
        assertThat(uriPreview.expectedDecodedSummary)
            .isEqualTo("Record #1: URI: https://developer.android.com/nfc")

        val invalidUriDraft = TestTagRecordDraft(
            type = TestTagRecordType.URI,
            textOrUriContent = "not-a-valid-url"
        )
        val invalidPreview = engine.buildRecordPreview(invalidUriDraft)
        assertThat(invalidPreview.isValid).isFalse()
        assertThat(invalidPreview.validationError).contains("https:// or http://")
    }

    @Test
    fun `TestTagLabEngine blocks all writes when explicit user confirmation is missing`() {
        val eligibility = engine.evaluateWriteEligibility(
            techList = listOf("android.nfc.tech.NfcA", "android.nfc.tech.Ndef"),
            isNdefWritable = true,
            maxCapacityBytes = 504,
            requiredBytes = 28,
            userConfirmedAuthorizedTestTag = false
        )

        assertThat(eligibility).isInstanceOf(WriteEligibilityResult.BlockedExplicitConfirmationMissing::class.java)
    }

    @Test
    fun `TestTagLabEngine blocks detected transport cards (IsoDep, NfcB, NfcF, and non-NDEF MIFARE)`() {
        // ISO-DEP transit card (even if user checked confirmation box)
        val isoDepResult = engine.evaluateWriteEligibility(
            techList = listOf("android.nfc.tech.NfcA", "android.nfc.tech.IsoDep"),
            isNdefWritable = null,
            maxCapacityBytes = null,
            requiredBytes = 24,
            userConfirmedAuthorizedTestTag = true
        )
        assertThat(isoDepResult).isInstanceOf(WriteEligibilityResult.BlockedSuspectedTransitOrNonNdefCard::class.java)

        // ISO-DEP card that also exposes Ndef (such as an HCE/Type 4 smart card)
        val isoDepWithNdefResult = engine.evaluateWriteEligibility(
            techList = listOf("android.nfc.tech.NfcA", "android.nfc.tech.IsoDep", "android.nfc.tech.Ndef"),
            isNdefWritable = true,
            maxCapacityBytes = 256,
            requiredBytes = 24,
            userConfirmedAuthorizedTestTag = true
        )
        assertThat(isoDepWithNdefResult)
            .isInstanceOf(WriteEligibilityResult.BlockedSuspectedTransitOrNonNdefCard::class.java)

        // FeliCa (NFC-F) transit card
        val nfcFResult = engine.evaluateWriteEligibility(
            techList = listOf("android.nfc.tech.NfcF"),
            isNdefWritable = null,
            maxCapacityBytes = null,
            requiredBytes = 24,
            userConfirmedAuthorizedTestTag = true
        )
        assertThat(nfcFResult).isInstanceOf(WriteEligibilityResult.BlockedSuspectedTransitOrNonNdefCard::class.java)

        // Non-NDEF MIFARE Classic card
        val mifareClassicNonNdef = engine.evaluateWriteEligibility(
            techList = listOf("android.nfc.tech.NfcA", "android.nfc.tech.MifareClassic"),
            isNdefWritable = null,
            maxCapacityBytes = null,
            requiredBytes = 24,
            userConfirmedAuthorizedTestTag = true
        )
        assertThat(mifareClassicNonNdef)
            .isInstanceOf(WriteEligibilityResult.BlockedSuspectedTransitOrNonNdefCard::class.java)
    }

    @Test
    fun `TestTagLabEngine blocks read-only tags and insufficient capacity tags`() {
        val readOnlyResult = engine.evaluateWriteEligibility(
            techList = listOf("android.nfc.tech.NfcA", "android.nfc.tech.Ndef"),
            isNdefWritable = false,
            maxCapacityBytes = 144,
            requiredBytes = 24,
            userConfirmedAuthorizedTestTag = true
        )
        assertThat(readOnlyResult).isInstanceOf(WriteEligibilityResult.BlockedReadOnlyTag::class.java)

        val capacityResult = engine.evaluateWriteEligibility(
            techList = listOf("android.nfc.tech.NfcA", "android.nfc.tech.Ndef"),
            isNdefWritable = true,
            maxCapacityBytes = 48,
            requiredBytes = 120,
            userConfirmedAuthorizedTestTag = true
        )
        assertThat(capacityResult).isInstanceOf(WriteEligibilityResult.BlockedInsufficientCapacity::class.java)
    }

    @Test
    fun `TestTagLabEngine verifies written NDEF content by comparing read-back records`() {
        val draft = TestTagRecordDraft(
            type = TestTagRecordType.TEXT,
            textOrUriContent = "Verified Test Tag Payload",
            languageCode = "en"
        )
        val preview = engine.buildRecordPreview(draft)

        val matchingReadBack = NdefReadOutcome(
            isNdefPresent = true,
            decodedRecords = listOf("Record #1: Text [en]: \"Verified Test Tag Payload\"")
        )
        val verifiedResult = engine.verifyReadBackResult("04:E1:••:••", preview, matchingReadBack)
        assertThat(verifiedResult).isInstanceOf(TestTagLabOperationResult.WriteAndVerifySuccess::class.java)

        val mismatchReadBack = NdefReadOutcome(
            isNdefPresent = true,
            decodedRecords = listOf("Record #1: Text [en]: \"Different Content\"")
        )
        val failedResult = engine.verifyReadBackResult("04:E1:••:••", preview, mismatchReadBack)
        assertThat(failedResult).isInstanceOf(TestTagLabOperationResult.OperationFailed::class.java)
    }

    @Test
    fun `TestTagLabViewModel requires explicit confirmation before writing and blocks transit cards`() = runTest {
        val checker = FakeNfcCapabilityChecker(NfcAvailabilityState.SUPPORTED_AND_ENABLED)
        val readerController = FakeNfcReaderController()
        val viewModel = TestTagLabViewModel(checker, readerController, engine)

        viewModel.selectMode(TestTagLabMode.WRITE_AND_VERIFY)
        assertThat(viewModel.uiState.value.userConfirmedAuthorizedTestTag).isFalse()

        // Attempt write without checking confirmation box -> blocked
        viewModel.simulateAuthorizedTestTagWriteAndVerify()
        assertThat(viewModel.uiState.value.lastOperationResult)
            .isInstanceOf(TestTagLabOperationResult.OperationBlocked::class.java)

        // Check confirmation box and run authorized blank NTAG215 write + verify -> succeeds
        viewModel.setUserConfirmedAuthorizedTestTag(true)
        viewModel.simulateAuthorizedTestTagWriteAndVerify()
        val success = viewModel.uiState.value.lastOperationResult
        assertThat(success).isInstanceOf(TestTagLabOperationResult.WriteAndVerifySuccess::class.java)

        // Simulate tapping an ISO-DEP bus card -> blocked even when confirmation is checked
        viewModel.simulateTransitCardBlockedInLab()
        val blockedTransit = viewModel.uiState.value.lastOperationResult
        assertThat(blockedTransit).isInstanceOf(TestTagLabOperationResult.OperationBlocked::class.java)
        assertThat((blockedTransit as TestTagLabOperationResult.OperationBlocked).reason)
            .contains("never writes to third-party bus or smart cards")
    }
}
