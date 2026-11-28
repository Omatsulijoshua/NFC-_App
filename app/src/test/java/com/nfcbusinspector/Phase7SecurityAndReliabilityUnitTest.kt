package com.nfcbusinspector

import android.app.Activity
import android.nfc.NdefRecord
import com.google.common.truth.Truth.assertThat
import com.nfcbusinspector.domain.models.ActiveScanPhase
import com.nfcbusinspector.domain.models.DeviceNfcCapabilityReport
import com.nfcbusinspector.domain.models.NfcAvailabilityState
import com.nfcbusinspector.features.diagnostics.DiagnosticReportGenerator
import com.nfcbusinspector.features.diagnostics.DiagnosticReportValidator
import com.nfcbusinspector.features.scan.ScanViewModel
import com.nfcbusinspector.nfc.CardScanResult
import com.nfcbusinspector.nfc.NdefReadOutcome
import com.nfcbusinspector.nfc.NdefReader
import com.nfcbusinspector.nfc.RawNdefRecordSnapshot
import com.nfcbusinspector.nfc.RawTagSnapshot
import com.nfcbusinspector.nfc.ScanOutcomeStatus
import com.nfcbusinspector.nfc.TagTechnologyInspector
import com.nfcbusinspector.nfc.TechnologyCatalog
import com.nfcbusinspector.security.SensitiveDataPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class Phase7SecurityAndReliabilityUnitTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val ndefReader = NdefReader()
    private val inspector = TagTechnologyInspector(ndefReader)
    private val reportGenerator = DiagnosticReportGenerator()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `AndroidManifest requests only NFC permission and disables automatic cloud backup`() {
        val manifestCandidates = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml")
        )
        val manifestFile = manifestCandidates.firstOrNull { it.exists() }
        assertThat(manifestFile).isNotNull()

        val content = manifestFile!!.readText()
        assertThat(content).contains("android.permission.NFC")
        assertThat(content).contains("android:allowBackup=\"false\"")

        // Verify zero unnecessary or privacy-invasive permissions
        val forbiddenPermissions = listOf(
            "android.permission.INTERNET",
            "android.permission.ACCESS_FINE_LOCATION",
            "android.permission.ACCESS_COARSE_LOCATION",
            "android.permission.READ_CONTACTS",
            "android.permission.READ_SMS",
            "android.permission.READ_CALL_LOG"
        )
        forbiddenPermissions.forEach { forbidden ->
            assertThat(content).doesNotContain(forbidden)
        }
    }

    @Test
    fun `SensitiveDataPolicy redacts raw hex UIDs from log or crash strings`() {
        val rawCrashMsg = "Failed reading tag 04:A2:5C:91:33:80:12 during ISO-DEP check; backup ID 08:11:22:33"
        val sanitized = SensitiveDataPolicy.sanitizeForLoggingOrCrashReport(rawCrashMsg)

        assertThat(sanitized).doesNotContain("04:A2:5C:91:33:80:12")
        assertThat(sanitized).doesNotContain("08:11:22:33")
        assertThat(sanitized).contains("04:A2:••:••:••:••:••")
        assertThat(sanitized).contains("08:11:••:••")
    }

    @Test
    fun `DiagnosticReportValidator validates clean exports and catches any unmasked UID leakage`() {
        val capability = DeviceNfcCapabilityReport(
            availabilityState = NfcAvailabilityState.SUPPORTED_AND_ENABLED,
            isHardwareSupported = true,
            isNfcEnabled = true,
            deviceManufacturer = "Samsung",
            deviceModel = "SM-S921B",
            androidReleaseVersion = "14",
            androidSdkInt = 34,
            supportsNxpMifareClassicFeature = true,
            exposedTechnologyClasses = listOf(TechnologyCatalog.describe("android.nfc.tech.NfcA"))
        )
        val scan = CardScanResult(
            scanId = "qa-scan-1",
            timestampMillis = 1732752000000L,
            maskedUid = "04:A2:••:••:••:••:••",
            rawUidInMemoryOnly = "04:A2:5C:91:33:80:12",
            uidByteCount = 7,
            detectedTechnologies = listOf(TechnologyCatalog.describe("android.nfc.tech.NfcA")),
            publicMetadata = mapOf("NFC-A ATQA" to "0x0344"),
            ndefRecordsSummary = emptyList(),
            outcomeStatus = ScanOutcomeStatus.TECHNOLOGY_IDENTIFIED_PROTECTED_NOT_INSPECTED,
            authorizationRequiredNotes = listOf("Requires issuer authorization."),
            unknownOrUnsupportedNotes = emptyList()
        )

        val defaultReport = reportGenerator.buildReport(scan, capability, includeRawUidForOwnedTestTag = false)
        val validJson = reportGenerator.formatAsVersionedJson(defaultReport)
        val validText = reportGenerator.formatAsPlainText(defaultReport)

        val jsonCheck = DiagnosticReportValidator.validateJsonExport(
            jsonString = validJson,
            rawUidThatMustBeRedactedWhenNotOptedIn = "04:A2:5C:91:33:80:12",
            includeRawUidOptIn = false
        )
        assertThat(jsonCheck.isValid).isTrue()

        val textCheck = DiagnosticReportValidator.validatePlainTextExport(
            plainText = validText,
            rawUidThatMustBeRedactedWhenNotOptedIn = "04:A2:5C:91:33:80:12",
            includeRawUidOptIn = false
        )
        assertThat(textCheck.isValid).isTrue()

        // If raw UID accidentally leaked into a default report, validator must reject it
        val tamperedJsonObj = org.json.JSONObject(validJson).apply {
            getJSONObject("identifier").put("maskedUid", "04:A2:5C:91:33:80:12")
        }
        val leakedCheck = DiagnosticReportValidator.validateJsonExport(
            jsonString = tamperedJsonObj.toString(2),
            rawUidThatMustBeRedactedWhenNotOptedIn = "04:A2:5C:91:33:80:12",
            includeRawUidOptIn = false
        )
        assertThat(leakedCheck.isValid).isFalse()
        assertThat(leakedCheck.errorReason).contains("Privacy violation")
    }

    @Test
    fun `NdefReader handles malformed URI, empty text, binary MIME, and unknown TNF payloads gracefully`() {
        val malformedRecords = listOf(
            // Empty URI payload
            RawNdefRecordSnapshot(
                tnf = NdefRecord.TNF_WELL_KNOWN,
                type = "U".toByteArray(Charsets.US_ASCII),
                payload = byteArrayOf()
            ),
            // Empty Text payload
            RawNdefRecordSnapshot(
                tnf = NdefRecord.TNF_WELL_KNOWN,
                type = "T".toByteArray(Charsets.US_ASCII),
                payload = byteArrayOf()
            ),
            // Non-printable binary MIME record
            RawNdefRecordSnapshot(
                tnf = NdefRecord.TNF_MIME_MEDIA,
                type = "application/octet-stream".toByteArray(Charsets.US_ASCII),
                payload = byteArrayOf(0x00, 0xFF.toByte(), 0x7F, 0x80.toByte())
            ),
            // Unknown TNF
            RawNdefRecordSnapshot(
                tnf = NdefRecord.TNF_UNKNOWN,
                type = byteArrayOf(),
                payload = byteArrayOf(0x01, 0x02)
            ),
            // Empty TNF
            RawNdefRecordSnapshot(
                tnf = NdefRecord.TNF_EMPTY,
                type = byteArrayOf(),
                payload = byteArrayOf()
            )
        )

        val decoded = ndefReader.parseRawNdefRecords(malformedRecords)
        assertThat(decoded).hasSize(5)
        assertThat(decoded[0]).contains("Malformed URI record")
        assertThat(decoded[1]).contains("Malformed Text record")
        assertThat(decoded[2]).contains("00 FF 7F 80")
        assertThat(decoded[3]).contains("Unknown TNF record")
        assertThat(decoded[4]).contains("Empty NDEF record")
    }

    @Test
    fun `ScanViewModel handles tag removal, unsupported tags, repeated taps, cancellation, and background transitions`() = runTest {
        val checker = FakeNfcCapabilityChecker(NfcAvailabilityState.SUPPORTED_AND_ENABLED)
        val readerController = FakeNfcReaderController()
        val historyRepo = FakeScanHistoryRepository()
        val prefsRepo = FakeUserPreferencesRepository()
        val viewModel = ScanViewModel(checker, readerController, inspector, historyRepo, prefsRepo)
        val activity = Activity()

        // 1. Background / Foreground transitions
        viewModel.onScreenResumed(activity)
        assertThat(viewModel.uiState.value.isForegroundReaderModeActive).isTrue()

        viewModel.onScreenPausedOrDisposed(activity)
        assertThat(viewModel.uiState.value.isForegroundReaderModeActive).isFalse()

        viewModel.onScreenResumed(activity)
        assertThat(viewModel.uiState.value.isForegroundReaderModeActive).isTrue()

        // 2. Tag removal during read (TagLostException)
        val tagLostSnapshot = RawTagSnapshot(
            uidBytes = byteArrayOf(0x04, 0x11, 0x22, 0x33),
            techList = listOf("android.nfc.tech.NfcA"),
            wasTagLost = true,
            connectionError = "Card removed from NFC field during NFC-A check (TagLostException)."
        )
        viewModel.processTagSnapshot(tagLostSnapshot)
        assertThat(viewModel.uiState.value.phase).isEqualTo(ActiveScanPhase.SCAN_ERROR)
        assertThat(viewModel.uiState.value.statusDetailMessage).contains("TagLostException")

        // 3. Cancellation / Reset to waiting
        viewModel.cancelActiveScan()
        assertThat(viewModel.uiState.value.phase).isEqualTo(ActiveScanPhase.WAITING_FOR_CARD)
        assertThat(viewModel.uiState.value.completedScanId).isNull()

        // 4. Unsupported tag (empty techList)
        val unsupportedSnapshot = RawTagSnapshot(
            uidBytes = byteArrayOf(0x01, 0x02, 0x03, 0x04),
            techList = emptyList()
        )
        viewModel.processTagSnapshot(unsupportedSnapshot)
        assertThat(viewModel.uiState.value.phase).isEqualTo(ActiveScanPhase.UNSUPPORTED_TECHNOLOGY)

        // 5. Repeated taps debounce once a scan completes
        viewModel.cancelActiveScan()
        val validSnapshot = RawTagSnapshot(
            uidBytes = byteArrayOf(0x04, 0xA2.toByte(), 0x5C, 0x91.toByte(), 0x33, 0x80.toByte(), 0x12),
            techList = listOf("android.nfc.tech.NfcA", "android.nfc.tech.IsoDep"),
            nfcAAtqa = byteArrayOf(0x03, 0x44),
            nfcASak = 0x20,
            ndefOutcome = NdefReadOutcome(isNdefPresent = false)
        )
        viewModel.processTagSnapshot(validSnapshot)
        val firstCompletedId = viewModel.uiState.value.completedScanId
        assertThat(firstCompletedId).isNotNull()
        val countAfterFirst = historyRepo.observeAllScans().first().size

        // Second rapid tap while already completed is ignored until reset
        viewModel.processTagSnapshot(validSnapshot)
        assertThat(viewModel.uiState.value.completedScanId).isEqualTo(firstCompletedId)
        assertThat(historyRepo.observeAllScans().first().size).isEqualTo(countAfterFirst)
    }
}
