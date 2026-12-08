package com.nfctagworkbench.diagnostic

import kotlinx.serialization.Serializable

@Serializable
data class DiagnosticReport(
    val schemaVersion: String,
    val reportType: String,
    val scanId: String,
    val capturedAtUtc: String,
    val platform: String,
    val appVersion: String,
    val host: HostDetails,
    val reader: ReaderDetails,
    val nfcState: NfcAvailabilityState,
    val card: ObservedCardDetails,
    val ndef: NdefInspectionResult,
    val readOperationsPerformed: List<DocumentedReadOperation>,
    val errorsAndLimitations: List<DiagnosticNotice>,
    val compatibilityAssessment: CompatibilityAssessment,
    val authorizationContext: AuthorizationContext
)

@Serializable
data class HostDetails(
    val osName: String,
    val osVersion: String,
    val apiLevel: Int? = null,
    val deviceManufacturer: String? = null,
    val deviceModel: String? = null,
    val architecture: String? = null
)

@Serializable
data class ReaderDetails(
    val source: String,
    val readerName: String? = null,
    val readerModel: String? = null,
    val firmwareVersion: String? = null,
    val connectionMode: String,
    val isConnected: Boolean
)

@Serializable
data class NfcAvailabilityState(
    val hardwareSupported: Boolean,
    val enabled: Boolean,
    val pcscServiceStatus: String,
    val scanMode: String
)

@Serializable
data class ObservedCardDetails(
    val cardDetected: Boolean,
    val uidMasked: String? = null,
    val uidByteLength: Int? = null,
    val rawUidIncluded: Boolean = false,
    val rawUid: String? = null,
    val userCardLabel: String? = null,
    val technologies: List<String>,
    val publicMetadata: ObservedPublicMetadata
)

@Serializable
data class ObservedPublicMetadata(
    val atqaHex: String? = null,
    val sakHex: String? = null,
    val atrHex: String? = null,
    val protocol: String? = null,
    val reportedMemoryBytes: Int? = null,
    val reportedSectorCount: Int? = null,
    val historicalBytesHex: String? = null,
    val additionalObservedFields: Map<String, String> = emptyMap()
)

@Serializable
data class NdefInspectionResult(
    val status: String,
    val isWritableFlag: Boolean? = null,
    val maxSizeBytes: Int? = null,
    val records: List<NdefRecordSummary>
)

@Serializable
data class NdefRecordSummary(
    val tnf: String,
    val type: String,
    val id: String? = null,
    val payloadByteLength: Int,
    val decodedPreview: String? = null,
    val languageCode: String? = null
)

@Serializable
data class DocumentedReadOperation(
    val operationId: String,
    val description: String,
    val standardOrApi: String,
    val succeeded: Boolean,
    val protectedAccessAttempted: Boolean,
    val writeAttempted: Boolean
)

@Serializable
data class DiagnosticNotice(
    val code: String,
    val severity: String,
    val message: String
)

@Serializable
data class CompatibilityAssessment(
    val status: String,
    val cardDetectionSucceeded: Boolean,
    val publicContentReadable: Boolean,
    val protectedContentAccessible: Boolean,
    val writeEligibleInTestLab: Boolean,
    val summary: String,
    val observedBasis: List<String>
)

@Serializable
data class AuthorizationContext(
    val mode: String,
    val operatorAuthorized: Boolean,
    val disclaimer: String
)
