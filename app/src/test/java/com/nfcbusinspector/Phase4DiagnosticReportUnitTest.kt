package com.nfcbusinspector

import com.google.common.truth.Truth.assertThat
import com.nfcbusinspector.domain.models.DeviceNfcCapabilityReport
import com.nfcbusinspector.domain.models.NfcAvailabilityState
import com.nfcbusinspector.features.diagnostics.CompatibilityAssessment
import com.nfcbusinspector.features.diagnostics.DiagnosticReport
import com.nfcbusinspector.features.diagnostics.DiagnosticReportGenerator
import com.nfcbusinspector.nfc.CardScanResult
import com.nfcbusinspector.nfc.ScanOutcomeStatus
import com.nfcbusinspector.nfc.TechnologyCatalog
import org.json.JSONObject
import org.junit.Test

class Phase4DiagnosticReportUnitTest {

    private val generator = DiagnosticReportGenerator()

    private val sampleDeviceCapability = DeviceNfcCapabilityReport(
        availabilityState = NfcAvailabilityState.SUPPORTED_AND_ENABLED,
        isHardwareSupported = true,
        isNfcEnabled = true,
        deviceManufacturer = "Samsung",
        deviceModel = "SM-S921B",
        androidReleaseVersion = "14",
        androidSdkInt = 34,
        supportsNxpMifareClassicFeature = true,
        exposedTechnologyClasses = listOf(
            TechnologyCatalog.describe("android.nfc.tech.NfcA"),
            TechnologyCatalog.describe("android.nfc.tech.IsoDep"),
            TechnologyCatalog.describe("android.nfc.tech.MifareClassic")
        )
    )

    private val sampleIsoDepScan = CardScanResult(
        scanId = "scan-diag-001",
        timestampMillis = 1732752000000L,
        maskedUid = "04:A2:••:••:••:••:••",
        rawUidInMemoryOnly = "04:A2:5C:91:33:80:12",
        uidByteCount = 7,
        isLikelyRandomUid = false,
        detectedTechnologies = listOf(
            TechnologyCatalog.describe("android.nfc.tech.NfcA"),
            TechnologyCatalog.describe("android.nfc.tech.IsoDep")
        ),
        publicMetadata = linkedMapOf(
            "NFC-A ATQA" to "0x0344",
            "NFC-A SAK" to "0x20 (ISO/IEC 14443-4 compliant)"
        ),
        ndefRecordsSummary = emptyList(),
        outcomeStatus = ScanOutcomeStatus.TECHNOLOGY_IDENTIFIED_PROTECTED_NOT_INSPECTED,
        authorizationRequiredNotes = listOf("Transit application requires issuer authorization."),
        unknownOrUnsupportedNotes = listOf("Fare balance cannot be determined.")
    )

    @Test
    fun `DiagnosticReportGenerator masks raw UID by default in both text and JSON exports`() {
        val report = generator.buildReport(
            scan = sampleIsoDepScan,
            deviceCapability = sampleDeviceCapability,
            includeRawUidForOwnedTestTag = false
        )

        assertThat(report.maskedUid).isEqualTo("04:A2:••:••:••:••:••")
        assertThat(report.rawUidForOwnedTestTag).isNull()

        val plainText = generator.formatAsPlainText(report)
        assertThat(plainText).contains("Masked UID: 04:A2:••:••:••:••:••")
        assertThat(plainText).contains("Raw UID: Redacted by default privacy policy")
        assertThat(plainText).doesNotContain("04:A2:5C:91:33:80:12")
        assertThat(plainText).contains(DiagnosticReport.EXPLICIT_TRANSIT_WARNING)

        val jsonString = generator.formatAsVersionedJson(report)
        assertThat(jsonString).doesNotContain("04:A2:5C:91:33:80:12")

        val parsedJson = JSONObject(jsonString)
        assertThat(parsedJson.getInt("schemaVersion")).isEqualTo(1)
        assertThat(parsedJson.getString("scanId")).isEqualTo("scan-diag-001")
        assertThat(parsedJson.getString("warning")).isEqualTo(DiagnosticReport.EXPLICIT_TRANSIT_WARNING)

        val identifierObj = parsedJson.getJSONObject("identifier")
        assertThat(identifierObj.getString("maskedUid")).isEqualTo("04:A2:••:••:••:••:••")
        assertThat(identifierObj.getBoolean("rawUidIncluded")).isFalse()
        assertThat(identifierObj.isNull("rawUidForOwnedTestTag")).isTrue()
    }

    @Test
    fun `DiagnosticReportGenerator includes raw UID only when explicitly opted in for owned test tag`() {
        val report = generator.buildReport(
            scan = sampleIsoDepScan,
            deviceCapability = sampleDeviceCapability,
            includeRawUidForOwnedTestTag = true
        )

        assertThat(report.rawUidForOwnedTestTag).isEqualTo("04:A2:5C:91:33:80:12")

        val plainText = generator.formatAsPlainText(report)
        assertThat(plainText).contains("Raw Test-Tag UID (Explicit Opt-In): 04:A2:5C:91:33:80:12")

        val parsedJson = JSONObject(generator.formatAsVersionedJson(report))
        val identifierObj = parsedJson.getJSONObject("identifier")
        assertThat(identifierObj.getBoolean("rawUidIncluded")).isTrue()
        assertThat(identifierObj.getString("rawUidForOwnedTestTag")).isEqualTo("04:A2:5C:91:33:80:12")
    }

    @Test
    fun `DiagnosticReportGenerator produces reproducible output and evaluates all compatibility categories`() {
        val reportA = generator.buildReport(sampleIsoDepScan, sampleDeviceCapability)
        val reportB = generator.buildReport(sampleIsoDepScan, sampleDeviceCapability)

        assertThat(generator.formatAsPlainText(reportA))
            .isEqualTo(generator.formatAsPlainText(reportB))
        assertThat(generator.formatAsVersionedJson(reportA))
            .isEqualTo(generator.formatAsVersionedJson(reportB))

        // ISO-DEP card assessments
        assertThat(reportA.compatibilityAssessments).containsExactly(
            CompatibilityAssessment.BASIC_NFC_DETECTION_SUCCEEDED,
            CompatibilityAssessment.ISODEP_DETECTED_PROTOCOL_NOT_IDENTIFIED
        )

        // NDEF + MIFARE Ultralight tag assessments
        val ndefAndMifareScan = sampleIsoDepScan.copy(
            detectedTechnologies = listOf(
                TechnologyCatalog.describe("android.nfc.tech.NfcA"),
                TechnologyCatalog.describe("android.nfc.tech.MifareUltralight"),
                TechnologyCatalog.describe("android.nfc.tech.Ndef")
            ),
            ndefRecordsSummary = listOf("Record #1: Text [en]: \"Test Tag\""),
            outcomeStatus = ScanOutcomeStatus.PUBLIC_NDEF_READABLE
        )
        val ndefReport = generator.buildReport(ndefAndMifareScan, sampleDeviceCapability)
        assertThat(ndefReport.compatibilityAssessments).containsExactly(
            CompatibilityAssessment.BASIC_NFC_DETECTION_SUCCEEDED,
            CompatibilityAssessment.NDEF_DATA_READABLE,
            CompatibilityAssessment.MIFARE_API_EXPOSED_BY_PHONE
        )

        // Unsupported / empty tech list assessment
        val unsupportedScan = sampleIsoDepScan.copy(
            detectedTechnologies = emptyList(),
            outcomeStatus = ScanOutcomeStatus.UNSUPPORTED_TECHNOLOGY
        )
        val unsupportedReport = generator.buildReport(unsupportedScan, sampleDeviceCapability)
        assertThat(unsupportedReport.compatibilityAssessments).containsExactly(
            CompatibilityAssessment.UNSUPPORTED_OR_UNKNOWN
        )
    }
}
