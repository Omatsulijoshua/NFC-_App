package com.nfcbusinspector.features.diagnostics

import com.nfcbusinspector.domain.models.DeviceNfcCapabilityReport
import com.nfcbusinspector.nfc.CardScanResult
import com.nfcbusinspector.nfc.ScanOutcomeStatus
import com.nfcbusinspector.ui.util.DateTimeFormatterUtil
import org.json.JSONArray
import org.json.JSONObject
import java.time.ZoneOffset
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Standardized compatibility assessment statements required for diagnostic reports.
 */
enum class CompatibilityAssessment(val label: String) {
    BASIC_NFC_DETECTION_SUCCEEDED("Basic NFC detection succeeded"),
    NDEF_DATA_READABLE("NDEF data readable"),
    ISODEP_DETECTED_PROTOCOL_NOT_IDENTIFIED("ISO-DEP detected; application protocol not identified"),
    MIFARE_API_EXPOSED_BY_PHONE("MIFARE API exposed by this phone"),
    UNSUPPORTED_OR_UNKNOWN("Unsupported or unknown")
}

/**
 * Structured, reproducible technical diagnostic report for a single NFC scan.
 */
data class DiagnosticReport(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val scanId: String,
    val scanDateTimeUtc: String,
    val scanTimestampMillis: Long,
    val deviceManufacturer: String,
    val deviceModel: String,
    val androidVersion: String,
    val androidSdkInt: Int,
    val nfcHardwareSupported: Boolean,
    val nfcEnabledState: String,
    val maskedUid: String,
    val rawUidForOwnedTestTag: String? = null,
    val uidByteCount: Int,
    val isLikelyRandomUid: Boolean,
    val technologyClasses: List<String>,
    val technologySummaries: List<String>,
    val publicMetadata: Map<String, String>,
    val ndefRecords: List<String>,
    val readLimitations: List<String>,
    val compatibilityAssessments: List<CompatibilityAssessment>,
    val explicitFareBalanceWarning: String = EXPLICIT_TRANSIT_WARNING
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
        const val EXPLICIT_TRANSIT_WARNING =
            "WARNING: This report does not establish the card's fare balance, account status, authenticity, " +
                "or ability to top up. Protected transit applications require official operator authorization."
    }
}

@Singleton
class DiagnosticReportGenerator @Inject constructor() {

    /**
     * Builds a reproducible [DiagnosticReport].
     *
     * By default, [includeRawUidForOwnedTestTag] is `false` so raw identifiers are never leaked
     * into reports or exports unless deliberately opted in for a developer-owned test tag.
     */
    fun buildReport(
        scan: CardScanResult,
        deviceCapability: DeviceNfcCapabilityReport,
        includeRawUidForOwnedTestTag: Boolean = false
    ): DiagnosticReport {
        val techClassNames = scan.detectedTechnologies.map { it.qualifiedName }
        val techSummaries = scan.detectedTechnologies.map { "${it.shortName} (${it.qualifiedName})" }

        val assessments = evaluateCompatibilityAssessments(scan, techClassNames)

        val limitations = buildList {
            if (!scan.errorDetails.isNullOrBlank()) {
                add("Scan Error / Interruption: ${scan.errorDetails}")
            }
            addAll(scan.authorizationRequiredNotes)
            addAll(scan.unknownOrUnsupportedNotes)
        }.distinct()

        val rawUidToInclude = if (includeRawUidForOwnedTestTag) {
            scan.rawUidInMemoryOnly
        } else {
            null
        }

        val nfcStateLabel = when {
            !deviceCapability.isHardwareSupported -> "Unsupported"
            deviceCapability.isNfcEnabled -> "Enabled"
            else -> "Disabled"
        }

        return DiagnosticReport(
            schemaVersion = DiagnosticReport.CURRENT_SCHEMA_VERSION,
            scanId = scan.scanId,
            scanDateTimeUtc = DateTimeFormatterUtil.formatTimestamp(scan.timestampMillis, ZoneOffset.UTC) + " UTC",
            scanTimestampMillis = scan.timestampMillis,
            deviceManufacturer = deviceCapability.deviceManufacturer,
            deviceModel = deviceCapability.deviceModel,
            androidVersion = deviceCapability.androidReleaseVersion,
            androidSdkInt = deviceCapability.androidSdkInt,
            nfcHardwareSupported = deviceCapability.isHardwareSupported,
            nfcEnabledState = nfcStateLabel,
            maskedUid = scan.maskedUid,
            rawUidForOwnedTestTag = rawUidToInclude,
            uidByteCount = scan.uidByteCount,
            isLikelyRandomUid = scan.isLikelyRandomUid,
            technologyClasses = techClassNames,
            technologySummaries = techSummaries,
            publicMetadata = scan.publicMetadata,
            ndefRecords = scan.ndefRecordsSummary,
            readLimitations = limitations,
            compatibilityAssessments = assessments
        )
    }

    /**
     * Evaluates compatibility assessment statements strictly from observed facts without fabricating data.
     */
    fun evaluateCompatibilityAssessments(
        scan: CardScanResult,
        techClassNames: List<String> = scan.detectedTechnologies.map { it.qualifiedName }
    ): List<CompatibilityAssessment> {
        if (techClassNames.isEmpty() || scan.outcomeStatus == ScanOutcomeStatus.UNSUPPORTED_TECHNOLOGY) {
            return listOf(CompatibilityAssessment.UNSUPPORTED_OR_UNKNOWN)
        }

        val list = mutableListOf<CompatibilityAssessment>()
        list.add(CompatibilityAssessment.BASIC_NFC_DETECTION_SUCCEEDED)

        if (scan.ndefRecordsSummary.isNotEmpty() ||
            scan.outcomeStatus == ScanOutcomeStatus.PUBLIC_NDEF_READABLE
        ) {
            list.add(CompatibilityAssessment.NDEF_DATA_READABLE)
        }

        if ("android.nfc.tech.IsoDep" in techClassNames) {
            list.add(CompatibilityAssessment.ISODEP_DETECTED_PROTOCOL_NOT_IDENTIFIED)
        }

        if ("android.nfc.tech.MifareClassic" in techClassNames ||
            "android.nfc.tech.MifareUltralight" in techClassNames
        ) {
            list.add(CompatibilityAssessment.MIFARE_API_EXPOSED_BY_PHONE)
        }

        return list
    }

    /**
     * Formats the [DiagnosticReport] as a clean, reproducible plain-text report for clipboard or Sharesheet.
     */
    fun formatAsPlainText(report: DiagnosticReport): String {
        return buildString {
            appendLine("=== NFC BUS CARD INSPECTOR - DIAGNOSTIC REPORT (v${report.schemaVersion}) ===")
            appendLine()
            appendLine("[1. Device & NFC Environment]")
            appendLine("Device: ${report.deviceManufacturer} ${report.deviceModel}")
            appendLine("Android Version: ${report.androidVersion} (API ${report.androidSdkInt})")
            appendLine("NFC Hardware Supported: ${if (report.nfcHardwareSupported) "Yes" else "No"}")
            appendLine("NFC Enabled State: ${report.nfcEnabledState}")
            appendLine()
            appendLine("[2. Scan Metadata & Identifier]")
            appendLine("Scan ID: ${report.scanId}")
            appendLine("Scan Date/Time: ${report.scanDateTimeUtc}")
            appendLine("Masked UID: ${report.maskedUid}")
            if (!report.rawUidForOwnedTestTag.isNullOrBlank()) {
                appendLine("Raw Test-Tag UID (Explicit Opt-In): ${report.rawUidForOwnedTestTag}")
            } else {
                appendLine("Raw UID: Redacted by default privacy policy")
            }
            appendLine("UID Length: ${report.uidByteCount} bytes")
            appendLine("Random Anti-Collision UID (0x08 prefix): ${if (report.isLikelyRandomUid) "Yes" else "No"}")
            appendLine()
            appendLine("[3. Detected Technology Classes]")
            if (report.technologySummaries.isEmpty()) {
                appendLine("- None observed")
            } else {
                report.technologySummaries.forEach { appendLine("- $it") }
            }
            appendLine()
            appendLine("[4. Public Metadata Obtained]")
            if (report.publicMetadata.isEmpty()) {
                appendLine("- None")
            } else {
                report.publicMetadata.forEach { (key, value) ->
                    appendLine("- $key: $value")
                }
            }
            appendLine()
            appendLine("[5. NDEF Information]")
            if (report.ndefRecords.isEmpty()) {
                appendLine("- No readable NDEF records present")
            } else {
                report.ndefRecords.forEach { appendLine("- $it") }
            }
            appendLine()
            appendLine("[6. Compatibility Assessment]")
            report.compatibilityAssessments.forEach { assessment ->
                appendLine("- ${assessment.label}")
            }
            appendLine()
            appendLine("[7. Read Limitations & Authorization Boundaries]")
            report.readLimitations.forEach { limitation ->
                appendLine("- $limitation")
            }
            appendLine()
            appendLine("[8. Mandatory Disclaimer]")
            appendLine(report.explicitFareBalanceWarning)
        }.trimEnd()
    }

    /**
     * Formats the [DiagnosticReport] as a valid, versioned JSON document for technical debugging.
     */
    fun formatAsVersionedJson(report: DiagnosticReport): String {
        val root = JSONObject()
        root.put("schemaVersion", report.schemaVersion)
        root.put("reportType", "nfc_bus_card_inspector_diagnostic")
        root.put("scanId", report.scanId)
        root.put("scanDateTimeUtc", report.scanDateTimeUtc)
        root.put("scanTimestampMillis", report.scanTimestampMillis)

        val deviceObj = JSONObject().apply {
            put("manufacturer", report.deviceManufacturer)
            put("model", report.deviceModel)
            put("androidVersion", report.androidVersion)
            put("androidSdkInt", report.androidSdkInt)
            put("nfcHardwareSupported", report.nfcHardwareSupported)
            put("nfcEnabledState", report.nfcEnabledState)
        }
        root.put("device", deviceObj)

        val identifierObj = JSONObject().apply {
            put("maskedUid", report.maskedUid)
            put("rawUidIncluded", report.rawUidForOwnedTestTag != null)
            if (report.rawUidForOwnedTestTag != null) {
                put("rawUidForOwnedTestTag", report.rawUidForOwnedTestTag)
            } else {
                put("rawUidForOwnedTestTag", JSONObject.NULL)
            }
            put("uidByteCount", report.uidByteCount)
            put("isLikelyRandomUid", report.isLikelyRandomUid)
        }
        root.put("identifier", identifierObj)

        root.put("technologyClasses", JSONArray(report.technologyClasses))

        val metadataObj = JSONObject()
        report.publicMetadata.forEach { (k, v) -> metadataObj.put(k, v) }
        root.put("publicMetadata", metadataObj)

        root.put("ndefRecords", JSONArray(report.ndefRecords))
        root.put(
            "compatibilityAssessment",
            JSONArray(report.compatibilityAssessments.map { it.label })
        )
        root.put("readLimitations", JSONArray(report.readLimitations))
        root.put("warning", report.explicitFareBalanceWarning)

        return root.toString(2)
    }
}
