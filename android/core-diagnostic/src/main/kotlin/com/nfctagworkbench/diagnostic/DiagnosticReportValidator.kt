package com.nfctagworkbench.diagnostic

import java.time.Instant

data class ValidationIssue(
    val field: String,
    val code: String,
    val message: String
)

data class ValidationResult(
    val issues: List<ValidationIssue>
) {
    val isValid: Boolean get() = issues.isEmpty()
}

data class ValidationOptions(
    val allowExplicitRawUid: Boolean = false
)

object DiagnosticReportValidator {
    private val UTC_ISO_REGEX = Regex("""^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d{1,9})?Z$""")

    fun validate(report: DiagnosticReport, options: ValidationOptions = ValidationOptions()): ValidationResult {
        val issues = mutableListOf<ValidationIssue>()

        if (report.schemaVersion != DiagnosticSchemaConstants.CURRENT_SCHEMA_VERSION) {
            issues += ValidationIssue(
                field = "schemaVersion",
                code = "UNSUPPORTED_SCHEMA_VERSION",
                message = "Expected schemaVersion '${DiagnosticSchemaConstants.CURRENT_SCHEMA_VERSION}', got '${report.schemaVersion}'."
            )
        }

        if (report.reportType != DiagnosticSchemaConstants.REPORT_TYPE) {
            issues += ValidationIssue(
                field = "reportType",
                code = "INVALID_REPORT_TYPE",
                message = "Expected reportType '${DiagnosticSchemaConstants.REPORT_TYPE}', got '${report.reportType}'."
            )
        }

        if (report.scanId.isBlank()) {
            issues += ValidationIssue("scanId", "MISSING_SCAN_ID", "scanId must be non-empty.")
        }

        val timestampValid = UTC_ISO_REGEX.matches(report.capturedAtUtc) &&
            runCatching { Instant.parse(report.capturedAtUtc) }.isSuccess
        if (!timestampValid) {
            issues += ValidationIssue(
                field = "capturedAtUtc",
                code = "INVALID_UTC_TIMESTAMP",
                message = "capturedAtUtc must be a valid ISO-8601 UTC timestamp ending with 'Z'."
            )
        }

        validateEnum(report.platform, DiagnosticSchemaConstants.ALLOWED_PLATFORMS, "platform", issues)
        if (report.appVersion.isBlank()) {
            issues += ValidationIssue("appVersion", "MISSING_APP_VERSION", "appVersion must be non-empty.")
        }
        if (report.host.osName.isBlank()) {
            issues += ValidationIssue("host.osName", "MISSING_OS_NAME", "host.osName must be non-empty.")
        }
        if (report.host.osVersion.isBlank()) {
            issues += ValidationIssue("host.osVersion", "MISSING_OS_VERSION", "host.osVersion must be non-empty.")
        }

        validateEnum(report.reader.source, DiagnosticSchemaConstants.ALLOWED_READER_SOURCES, "reader.source", issues)
        validateEnum(report.reader.connectionMode, DiagnosticSchemaConstants.ALLOWED_CONNECTION_MODES, "reader.connectionMode", issues)
        validateEnum(report.nfcState.pcscServiceStatus, DiagnosticSchemaConstants.ALLOWED_PCSC_STATUSES, "nfcState.pcscServiceStatus", issues)
        validateEnum(report.nfcState.scanMode, DiagnosticSchemaConstants.ALLOWED_SCAN_MODES, "nfcState.scanMode", issues)
        validateEnum(report.ndef.status, DiagnosticSchemaConstants.ALLOWED_NDEF_STATUSES, "ndef.status", issues)
        validateEnum(report.compatibilityAssessment.status, DiagnosticSchemaConstants.ALLOWED_COMPATIBILITY_STATUSES, "compatibilityAssessment.status", issues)
        validateEnum(report.authorizationContext.mode, DiagnosticSchemaConstants.ALLOWED_AUTHORIZATION_MODES, "authorizationContext.mode", issues)

        if (!report.card.rawUidIncluded && !report.card.rawUid.isNullOrEmpty()) {
            issues += ValidationIssue(
                field = "card.rawUid",
                code = "PRIVACY_RAW_UID_LEAK",
                message = "card.rawUid must be null when card.rawUidIncluded is false."
            )
        }

        if (!options.allowExplicitRawUid && (report.card.rawUidIncluded || !report.card.rawUid.isNullOrEmpty())) {
            issues += ValidationIssue(
                field = "card.rawUidIncluded",
                code = "PRIVACY_DEFAULT_VIOLATION",
                message = "Raw UID is prohibited under the default privacy policy."
            )
        }

        val uidLen = report.card.uidByteLength
        if (uidLen != null && (uidLen < 0 || uidLen > 32)) {
            issues += ValidationIssue(
                field = "card.uidByteLength",
                code = "INVALID_UID_LENGTH",
                message = "card.uidByteLength must be between 0 and 32."
            )
        }

        if (report.card.cardDetected && uidLen != null && uidLen > 0) {
            if (!UidMasker.isProperlyMasked(report.card.uidMasked, uidLen)) {
                issues += ValidationIssue(
                    field = "card.uidMasked",
                    code = "INVALID_MASKED_UID",
                    message = "card.uidMasked must mask trailing UID bytes (e.g., C2:A6:••:••) and match uidByteLength."
                )
            }
        }

        for (key in report.card.publicMetadata.additionalObservedFields.keys) {
            val normalized = key.filter { it.isLetterOrDigit() }.lowercase()
            val hit = DiagnosticSchemaConstants.FORBIDDEN_METADATA_TOKENS.firstOrNull { normalized.contains(it) }
            if (hit != null) {
                issues += ValidationIssue(
                    field = "card.publicMetadata.additionalObservedFields.$key",
                    code = "FORBIDDEN_METADATA_KEY",
                    message = "Metadata key '$key' violates privacy/non-inference rules (matched forbidden token '$hit')."
                )
            }
        }

        report.readOperationsPerformed.forEachIndexed { index, op ->
            if (op.protectedAccessAttempted) {
                issues += ValidationIssue(
                    field = "readOperationsPerformed[$index].protectedAccessAttempted",
                    code = "SECURITY_PROTECTED_ACCESS_FORBIDDEN",
                    message = "Protected memory access must never be attempted."
                )
            }
            if (report.authorizationContext.mode == "read_only_inspection" && op.writeAttempted) {
                issues += ValidationIssue(
                    field = "readOperationsPerformed[$index].writeAttempted",
                    code = "SECURITY_WRITE_FORBIDDEN",
                    message = "Writes must never be attempted in read_only_inspection mode."
                )
            }
        }

        if (report.compatibilityAssessment.protectedContentAccessible) {
            issues += ValidationIssue(
                field = "compatibilityAssessment.protectedContentAccessible",
                code = "INVALID_PROTECTED_ACCESS_CLAIM",
                message = "protectedContentAccessible must remain false."
            )
        }

        for (notice in report.errorsAndLimitations) {
            validateEnum(notice.severity, DiagnosticSchemaConstants.ALLOWED_NOTICE_SEVERITIES, "errorsAndLimitations.severity", issues)
        }

        if (report.compatibilityAssessment.summary.isBlank()) {
            issues += ValidationIssue("compatibilityAssessment.summary", "MISSING_SUMMARY", "compatibilityAssessment.summary must be non-empty.")
        }

        if (report.authorizationContext.disclaimer.isBlank()) {
            issues += ValidationIssue("authorizationContext.disclaimer", "MISSING_DISCLAIMER", "authorizationContext.disclaimer must be non-empty.")
        }

        return ValidationResult(issues)
    }

    private fun validateEnum(
        value: String,
        allowed: Set<String>,
        field: String,
        issues: MutableList<ValidationIssue>
    ) {
        if (value !in allowed) {
            issues += ValidationIssue(field, "INVALID_ENUM_VALUE", "Value '$value' is not allowed for '$field'.")
        }
    }
}
