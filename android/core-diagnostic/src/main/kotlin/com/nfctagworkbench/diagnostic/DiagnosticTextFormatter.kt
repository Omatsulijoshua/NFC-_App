package com.nfctagworkbench.diagnostic

object DiagnosticTextFormatter {
    fun formatReadableText(report: DiagnosticReport): String = buildString {
        appendLine("NFC TAG WORKBENCH — DIAGNOSTIC REPORT")
        appendLine("=====================================")
        appendLine("Schema Version : ${report.schemaVersion}")
        appendLine("Report Type    : ${report.reportType}")
        appendLine("Scan ID        : ${report.scanId}")
        appendLine("Captured (UTC) : ${report.capturedAtUtc}")
        appendLine("Operation Mode : ${report.authorizationContext.mode}")
        appendLine("Platform       : ${report.platform} (app ${report.appVersion})")
        appendLine("Host           : ${report.host.deviceManufacturer ?: ""} ${report.host.deviceModel ?: report.host.osName} (${report.host.osName} ${report.host.osVersion})")
        appendLine("Reader         : ${report.reader.readerName ?: report.reader.source} [${report.reader.connectionMode}]")
        appendLine()
        appendLine("TAG METADATA")
        appendLine("------------")
        appendLine("Detected       : ${report.card.cardDetected}")
        appendLine("UID (Masked)   : ${report.card.uidMasked ?: "N/A"} (${report.card.uidByteLength ?: 0} bytes)")
        if (!report.card.userCardLabel.isNullOrBlank()) {
            appendLine("User Label     : ${report.card.userCardLabel}")
        }
        appendLine("Technologies   : ${report.card.technologies.joinToString(", ").ifEmpty { "None" }}")
        report.card.publicMetadata.atqaHex?.let { appendLine("ATQA           : $it") }
        report.card.publicMetadata.sakHex?.let { appendLine("SAK            : $it") }
        report.card.publicMetadata.atrHex?.let { appendLine("ATR            : $it") }
        report.card.publicMetadata.reportedMemoryBytes?.let { appendLine("Memory Size    : $it bytes") }
        appendLine()
        appendLine("NDEF RECORDS")
        appendLine("------------")
        appendLine("NDEF Status    : ${report.ndef.status}")
        report.ndef.isWritableFlag?.let { appendLine("Writable       : $it") }
        report.ndef.maxSizeBytes?.let { appendLine("Max NDEF Size  : $it bytes") }
        if (report.ndef.records.isEmpty()) {
            appendLine("Records        : None")
        } else {
            report.ndef.records.forEachIndexed { i, rec ->
                appendLine("  [${i + 1}] ${rec.tnf} / ${rec.type} (${rec.payloadByteLength} B): ${rec.decodedPreview ?: "(binary)"}")
            }
        }
        appendLine()
        appendLine("ASSESSMENT")
        appendLine("----------")
        appendLine("Status         : ${report.compatibilityAssessment.status}")
        appendLine("Summary        : ${report.compatibilityAssessment.summary}")
        if (report.errorsAndLimitations.isNotEmpty()) {
            appendLine()
            appendLine("NOTICES")
            appendLine("-------")
            report.errorsAndLimitations.forEach { n ->
                appendLine("  [${n.severity.uppercase()}] ${n.code}: ${n.message}")
            }
        }
        appendLine()
        appendLine("DISCLAIMER")
        appendLine("----------")
        appendLine(report.authorizationContext.disclaimer)
    }
}
