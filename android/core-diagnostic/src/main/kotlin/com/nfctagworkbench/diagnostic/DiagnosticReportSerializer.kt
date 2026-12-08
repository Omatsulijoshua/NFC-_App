package com.nfctagworkbench.diagnostic

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json

object DiagnosticReportSerializer {
    @OptIn(ExperimentalSerializationApi::class)
    val json: Json = Json {
        prettyPrint = true
        encodeDefaults = true
        explicitNulls = true
        ignoreUnknownKeys = false
    }

    fun serialize(report: DiagnosticReport, options: ValidationOptions = ValidationOptions()): String {
        val validation = DiagnosticReportValidator.validate(report, options)
        check(validation.isValid) {
            val details = validation.issues.joinToString("; ") { "${it.field}: ${it.code} (${it.message})" }
            "Cannot serialize invalid diagnostic report: $details"
        }
        return json.encodeToString(DiagnosticReport.serializer(), report)
    }

    fun deserialize(rawJson: String): DiagnosticReport {
        require(rawJson.isNotBlank()) { "JSON input must not be blank." }
        return json.decodeFromString(DiagnosticReport.serializer(), rawJson)
    }

    fun deserializeAndValidate(
        rawJson: String,
        options: ValidationOptions = ValidationOptions()
    ): Pair<DiagnosticReport, ValidationResult> {
        val report = deserialize(rawJson)
        val validation = DiagnosticReportValidator.validate(report, options)
        return report to validation
    }
}
