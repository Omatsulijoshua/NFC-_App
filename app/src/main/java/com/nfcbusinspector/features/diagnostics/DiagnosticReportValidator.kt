package com.nfcbusinspector.features.diagnostics

import org.json.JSONObject

/**
 * Validates exported diagnostic reports (both plain-text and JSON) before sharing or copying
 * to ensure schema integrity and verify that raw UIDs are never leaked when default masking is active.
 */
object DiagnosticReportValidator {

    data class ValidationResult(
        val isValid: Boolean,
        val errorReason: String? = null
    )

    private val REQUIRED_JSON_KEYS = listOf(
        "schemaVersion",
        "reportType",
        "scanId",
        "scanDateTimeUtc",
        "scanTimestampMillis",
        "device",
        "identifier",
        "technologyClasses",
        "publicMetadata",
        "ndefRecords",
        "compatibilityAssessment",
        "readLimitations",
        "warning"
    )

    private val UNMASKED_UID_REGEX = Regex("""^([0-9A-Fa-f]{2}:){2,}[0-9A-Fa-f]{2}$""")

    fun validateJsonExport(
        jsonString: String,
        rawUidThatMustBeRedactedWhenNotOptedIn: String? = null,
        includeRawUidOptIn: Boolean = false
    ): ValidationResult {
        if (jsonString.isBlank()) {
            return ValidationResult(false, "Exported JSON string is empty.")
        }

        if (!includeRawUidOptIn && !rawUidThatMustBeRedactedWhenNotOptedIn.isNullOrBlank()) {
            if (jsonString.contains(rawUidThatMustBeRedactedWhenNotOptedIn, ignoreCase = true)) {
                return ValidationResult(
                    isValid = false,
                    errorReason = "Privacy violation: Raw UID appeared in JSON export while opt-in was disabled."
                )
            }
        }

        val parsed = runCatching { JSONObject(jsonString) }.getOrElse { err ->
            return ValidationResult(false, "Malformed JSON: ${err.message}")
        }

        for (key in REQUIRED_JSON_KEYS) {
            if (!parsed.has(key)) {
                return ValidationResult(false, "Missing required JSON field: '$key'.")
            }
        }

        val schemaVersion = parsed.optInt("schemaVersion", -1)
        if (schemaVersion != DiagnosticReport.CURRENT_SCHEMA_VERSION) {
            return ValidationResult(false, "Unsupported schemaVersion: $schemaVersion.")
        }

        val identifier = parsed.optJSONObject("identifier")
            ?: return ValidationResult(false, "Missing 'identifier' object in JSON.")

        val maskedUid = identifier.optString("maskedUid", "")
        if (maskedUid.isBlank()) {
            return ValidationResult(false, "Identifier 'maskedUid' cannot be blank.")
        }
        if (UNMASKED_UID_REGEX.matches(maskedUid)) {
            return ValidationResult(
                isValid = false,
                errorReason = "Privacy violation: Field 'maskedUid' contains an unmasked raw hex identifier."
            )
        }

        val rawIncluded = identifier.optBoolean("rawUidIncluded", false)
        if (!includeRawUidOptIn && rawIncluded) {
            return ValidationResult(false, "JSON flag 'rawUidIncluded' must be false by default.")
        }
        if (!includeRawUidOptIn && !identifier.isNull("rawUidForOwnedTestTag")) {
            return ValidationResult(false, "Field 'rawUidForOwnedTestTag' must be null by default.")
        }

        return ValidationResult(isValid = true)
    }

    fun validatePlainTextExport(
        plainText: String,
        rawUidThatMustBeRedactedWhenNotOptedIn: String? = null,
        includeRawUidOptIn: Boolean = false
    ): ValidationResult {
        if (plainText.isBlank()) {
            return ValidationResult(false, "Exported plain-text report is empty.")
        }

        if (!includeRawUidOptIn && !rawUidThatMustBeRedactedWhenNotOptedIn.isNullOrBlank()) {
            if (plainText.contains(rawUidThatMustBeRedactedWhenNotOptedIn, ignoreCase = true)) {
                return ValidationResult(
                    isValid = false,
                    errorReason = "Privacy violation: Raw UID appeared in plain-text report while opt-in was disabled."
                )
            }
        }

        if (!plainText.contains(DiagnosticReport.EXPLICIT_TRANSIT_WARNING)) {
            return ValidationResult(false, "Mandatory fare balance disclaimer is missing from plain-text report.")
        }

        return ValidationResult(isValid = true)
    }
}
