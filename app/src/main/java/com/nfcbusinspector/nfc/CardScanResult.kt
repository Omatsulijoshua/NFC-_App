package com.nfcbusinspector.nfc

/**
 * Distinct read status classifications.
 *
 * Per product rules, detecting only a UID or RF technology must never display a misleading
 * green "successful read" state; instead it uses [TECHNOLOGY_IDENTIFIED_PROTECTED_NOT_INSPECTED].
 */
enum class ScanOutcomeStatus(
    val title: String,
    val badgeLabel: String
) {
    TECHNOLOGY_IDENTIFIED_PROTECTED_NOT_INSPECTED(
        title = "Technology identified; protected contents not inspected",
        badgeLabel = "RF Tech Observed"
    ),
    PUBLIC_NDEF_READABLE(
        title = "Technology identified & public NDEF records read",
        badgeLabel = "Public NDEF Read"
    ),
    UNSUPPORTED_TECHNOLOGY(
        title = "Unsupported or unrecognized card technology",
        badgeLabel = "Unsupported Tech"
    ),
    SCAN_ERROR(
        title = "Scan interrupted or card removed too quickly",
        badgeLabel = "Scan Error"
    )
}

/**
 * Represents a single observed Android NFC technology and its plain-language explanation.
 */
data class DetectedTechnologyInfo(
    val qualifiedName: String,
    val shortName: String,
    val standardDescription: String,
    val isOptionalDeviceSpecific: Boolean = false
)

/**
 * Represents the result of inspecting an NFC tag or smart card.
 */
data class CardScanResult(
    val scanId: String,
    val timestampMillis: Long,
    val maskedUid: String,
    val rawUidInMemoryOnly: String? = null,
    val uidByteCount: Int,
    val isLikelyRandomUid: Boolean = false,
    val detectedTechnologies: List<DetectedTechnologyInfo>,
    val publicMetadata: Map<String, String>,
    val ndefRecordsSummary: List<String>,
    val outcomeStatus: ScanOutcomeStatus,
    val authorizationRequiredNotes: List<String>,
    val unknownOrUnsupportedNotes: List<String>,
    val errorDetails: String? = null
)
