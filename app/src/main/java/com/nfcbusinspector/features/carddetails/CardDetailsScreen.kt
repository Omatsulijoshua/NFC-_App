package com.nfcbusinspector.features.carddetails

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.QuestionMark
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.nfcbusinspector.features.diagnostics.CompatibilityAssessment
import com.nfcbusinspector.features.diagnostics.DiagnosticExportActions
import com.nfcbusinspector.features.diagnostics.DiagnosticReport
import com.nfcbusinspector.nfc.CardScanResult
import com.nfcbusinspector.nfc.ScanOutcomeStatus
import com.nfcbusinspector.nfc.TechnologyCatalog
import com.nfcbusinspector.security.SensitiveDataPolicy
import com.nfcbusinspector.ui.theme.AmberWarningBg
import com.nfcbusinspector.ui.theme.AmberWarningBorder
import com.nfcbusinspector.ui.theme.AmberWarningText
import com.nfcbusinspector.ui.theme.InfoSlateBg
import com.nfcbusinspector.ui.theme.InfoSlateBorder
import com.nfcbusinspector.ui.theme.InfoSlateText
import com.nfcbusinspector.ui.theme.NfcBusInspectorTheme
import com.nfcbusinspector.ui.util.DateTimeFormatterUtil

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardDetailsScreen(
    uiState: CardDetailsUiState,
    onBackClick: () -> Unit,
    onToggleIncludeRawUidForTestTag: (Boolean) -> Unit = {},
    onExportFeedback: (String?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val result = uiState.scanResult
    var showRawUidWarningDialog by remember { mutableStateOf(false) }
    var showReportPreviewMode by remember { mutableStateOf<String?>(null) } // "TEXT" or "JSON"

    if (showRawUidWarningDialog) {
        AlertDialog(
            onDismissRequest = { showRawUidWarningDialog = false },
            title = { Text("Include raw UID for your own test tag?") },
            text = {
                Text(
                    "Raw card identifiers should only be included when exporting diagnostics for a " +
                        "blank or developer-owned test tag. Never include raw UIDs when sharing reports " +
                        "from personal or third-party transit cards."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRawUidWarningDialog = false
                        onToggleIncludeRawUidForTestTag(true)
                    },
                    modifier = Modifier.testTag("confirm_include_raw_uid_button")
                ) {
                    Text("Confirm — My Own Test Tag")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRawUidWarningDialog = false }) {
                    Text("Keep Masked")
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back"
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Card Inspection Details",
                    style = MaterialTheme.typography.headlineMedium
                )
            }
        }

        if (result == null) {
            item {
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (uiState.isLoading) "Loading inspection details…" else "Scan record not found.",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
            return@LazyColumn
        }

        // Honest status banner: never displays a misleading green "successful read" state for UID-only
        item {
            HonestStatusBanner(result = result)
        }

        if (!result.errorDetails.isNullOrBlank()) {
            item {
                OutlinedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_details_error_banner"),
                    colors = CardDefaults.outlinedCardColors(containerColor = AmberWarningBg),
                    border = BorderStroke(1.dp, AmberWarningBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Read Interruption / Diagnostic Warning",
                            style = MaterialTheme.typography.titleMedium,
                            color = AmberWarningText
                        )
                        Text(
                            text = result.errorDetails,
                            style = MaterialTheme.typography.bodyMedium,
                            color = AmberWarningText
                        )
                    }
                }
            }
        }

        // Core Summary (Masked UID + Timestamp)
        item {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Identifier & Timestamp",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Masked UID",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = result.maskedUid,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier.testTag("card_details_masked_uid")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "UID Length",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${result.uidByteCount} bytes",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Inspected At",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = DateTimeFormatterUtil.formatTimestamp(result.timestampMillis),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    HorizontalDivider()
                    Text(
                        text = SensitiveDataPolicy.UID_NOT_ACCOUNT_NOTICE,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Section 1: Detected Technology
        item {
            InspectionCategoryCard(
                icon = Icons.Default.Memory,
                title = "1. Detected Technology",
                subtitle = "Android TagTechnology classes exposed by this phone during RF activation"
            ) {
                if (result.detectedTechnologies.isEmpty()) {
                    Text(
                        text = "No standard Android TagTechnology classes reported.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    result.detectedTechnologies.forEachIndexed { index, tech ->
                        if (index > 0) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = tech.shortName,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                if (tech.isOptionalDeviceSpecific) {
                                    Surface(
                                        color = AmberWarningBg,
                                        border = BorderStroke(1.dp, AmberWarningBorder),
                                        shape = MaterialTheme.shapes.extraSmall
                                    ) {
                                        Text(
                                            text = "Device-dependent",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = AmberWarningText,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = tech.qualifiedName,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = FontFamily.Monospace
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = tech.standardDescription,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }

        // Section 2: Publicly Readable Data
        item {
            InspectionCategoryCard(
                icon = Icons.Default.Public,
                title = "2. Publicly Readable Data",
                subtitle = "Unencrypted handshake parameters and NFC Forum NDEF records"
            ) {
                if (result.publicMetadata.isEmpty() && result.ndefRecordsSummary.isEmpty()) {
                    Text(
                        text = "No public metadata or NDEF records were exposed by the card.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    result.publicMetadata.entries.forEach { (key, value) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = key,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(0.45f)
                            )
                            Text(
                                text = value,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Medium
                                ),
                                modifier = Modifier.weight(0.55f)
                            )
                        }
                    }

                    if (result.ndefRecordsSummary.isNotEmpty()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        Text(
                            text = "Readable NDEF Records:",
                            style = MaterialTheme.typography.titleMedium
                        )
                        result.ndefRecordsSummary.forEach { record ->
                            Text(
                                text = "• $record",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }

        // Section 3: Data Requiring Issuer Authorization
        item {
            InspectionCategoryCard(
                icon = Icons.Default.Lock,
                title = "3. Data Requiring Issuer Authorization",
                subtitle = "Protected transit applications that cannot be read without operator keys"
            ) {
                val notes = result.authorizationRequiredNotes.ifEmpty {
                    listOf(SensitiveDataPolicy.PROTECTED_TRANSIT_DATA_NOTICE)
                }
                notes.forEach { note ->
                    Text(
                        text = "• $note",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
        }

        // Section 4: Unknown or Unsupported Data
        item {
            InspectionCategoryCard(
                icon = Icons.Default.QuestionMark,
                title = "4. Unknown or Unsupported Data",
                subtitle = "Information that cannot be inferred from unauthenticated RF observation"
            ) {
                val notes = result.unknownOrUnsupportedNotes.ifEmpty {
                    listOf(
                        "Stored fare balance or pass validity (may be server-authoritative or encrypted).",
                        "Card issuer identity, account holder, and proprietary file layout."
                    )
                }
                notes.forEach { note ->
                    Text(
                        text = "• $note",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
        }

        // Section 5 (Phase 4): Technical Diagnostic Report & Export
        item {
            DiagnosticReportAndExportCard(
                uiState = uiState,
                hasRawUidAvailable = !result.rawUidInMemoryOnly.isNullOrBlank(),
                onRequestToggleRawUid = { requested ->
                    if (requested) {
                        showRawUidWarningDialog = true
                    } else {
                        onToggleIncludeRawUidForTestTag(false)
                    }
                },
                onCopyTextClick = {
                    val copied = DiagnosticExportActions.copyToClipboard(
                        context = context,
                        label = "NFC Diagnostic Report",
                        text = uiState.formattedTextReport
                    )
                    onExportFeedback(if (copied) "Plain-text diagnostic report copied to clipboard." else "Clipboard copy unavailable.")
                },
                onShareTextClick = {
                    DiagnosticExportActions.shareViaAndroidSharesheet(
                        context = context,
                        chooserTitle = "Share NFC Diagnostic Report",
                        subject = "NFC Bus Card Diagnostic Report (${result.maskedUid})",
                        body = uiState.formattedTextReport,
                        mimeType = "text/plain"
                    )
                },
                onCopyJsonClick = {
                    val copied = DiagnosticExportActions.copyToClipboard(
                        context = context,
                        label = "NFC Diagnostic JSON",
                        text = uiState.formattedJsonReport
                    )
                    onExportFeedback(if (copied) "Versioned JSON diagnostic report copied to clipboard." else "Clipboard copy unavailable.")
                },
                onShareJsonClick = {
                    DiagnosticExportActions.shareViaAndroidSharesheet(
                        context = context,
                        chooserTitle = "Export NFC Diagnostic JSON",
                        subject = "nfc_diagnostic_${result.scanId}.json",
                        body = uiState.formattedJsonReport,
                        mimeType = "application/json"
                    )
                },
                previewMode = showReportPreviewMode,
                onTogglePreviewMode = { mode ->
                    showReportPreviewMode = if (showReportPreviewMode == mode) null else mode
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiagnosticReportAndExportCard(
    uiState: CardDetailsUiState,
    hasRawUidAvailable: Boolean,
    onRequestToggleRawUid: (Boolean) -> Unit,
    onCopyTextClick: () -> Unit,
    onShareTextClick: () -> Unit,
    onCopyJsonClick: () -> Unit,
    onShareJsonClick: () -> Unit,
    previewMode: String?,
    onTogglePreviewMode: (String) -> Unit
) {
    val report = uiState.diagnosticReport

    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("diagnostic_report_export_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Assignment,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "5. Technical Diagnostic Report & Export",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (report != null) {
                Text(
                    text = "Compatibility Assessment:",
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    report.compatibilityAssessments.forEach { assessment ->
                        Surface(
                            color = InfoSlateBg,
                            border = BorderStroke(1.dp, InfoSlateBorder),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = assessment.label,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = InfoSlateText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Explicit Warning about Fare Balance / Top-Up
            OutlinedCard(
                colors = CardDefaults.outlinedCardColors(containerColor = AmberWarningBg),
                border = BorderStroke(1.dp, AmberWarningBorder)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = AmberWarningText,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = DiagnosticReport.EXPLICIT_TRANSIT_WARNING,
                        style = MaterialTheme.typography.bodyMedium,
                        color = AmberWarningText
                    )
                }
            }

            HorizontalDivider()

            // Deliberate "include raw UID for my own test tag" option with warning
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = uiState.includeRawUidForOwnedTestTag,
                    onCheckedChange = onRequestToggleRawUid,
                    enabled = hasRawUidAvailable,
                    modifier = Modifier.testTag("include_raw_uid_checkbox")
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Include raw UID for my own test tag",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = if (hasRawUidAvailable) {
                            "Masked by default. Enable only when exporting a report for your own test tag."
                        } else {
                            "Raw UID was not persisted for this scan (masked by default privacy settings)."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!uiState.exportFeedbackMessage.isNullOrBlank()) {
                Text(
                    text = uiState.exportFeedbackMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("export_feedback_message")
                )
            }

            // Export Actions: Copy Text & Share Text
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCopyTextClick,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("copy_report_text_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy Text")
                }

                Button(
                    onClick = onShareTextClick,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("share_report_text_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share Report")
                }
            }

            // Export Actions: Copy JSON & Share JSON
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCopyJsonClick,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("copy_report_json_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Code,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy JSON")
                }

                OutlinedButton(
                    onClick = onShareJsonClick,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("share_report_json_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export JSON")
                }
            }

            // On-screen preview toggles for Text / JSON payload verification
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(
                    onClick = { onTogglePreviewMode("TEXT") },
                    modifier = Modifier.testTag("toggle_text_preview_button")
                ) {
                    Text(if (previewMode == "TEXT") "Hide Text Preview" else "Preview Text Report")
                }
                TextButton(
                    onClick = { onTogglePreviewMode("JSON") },
                    modifier = Modifier.testTag("toggle_json_preview_button")
                ) {
                    Text(if (previewMode == "JSON") "Hide JSON Preview" else "Preview JSON (v1)")
                }
            }

            if (previewMode != null) {
                val previewContent = if (previewMode == "JSON") {
                    uiState.formattedJsonReport
                } else {
                    uiState.formattedTextReport
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = previewContent,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Monospace
                        ),
                        modifier = Modifier
                            .padding(12.dp)
                            .horizontalScroll(rememberScrollState())
                            .testTag("diagnostic_report_preview_box")
                    )
                }
            }
        }
    }
}

@Composable
private fun HonestStatusBanner(result: CardScanResult) {
    val isWarningOrUidOnly =
        result.outcomeStatus == ScanOutcomeStatus.TECHNOLOGY_IDENTIFIED_PROTECTED_NOT_INSPECTED ||
            result.outcomeStatus == ScanOutcomeStatus.UNSUPPORTED_TECHNOLOGY ||
            result.outcomeStatus == ScanOutcomeStatus.SCAN_ERROR

    val bgColor = if (isWarningOrUidOnly) InfoSlateBg else MaterialTheme.colorScheme.primaryContainer
    val borderColor = if (isWarningOrUidOnly) InfoSlateBorder else MaterialTheme.colorScheme.primary
    val textColor = if (isWarningOrUidOnly) InfoSlateText else MaterialTheme.colorScheme.onPrimaryContainer

    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("honest_status_banner"),
        colors = CardDefaults.outlinedCardColors(containerColor = bgColor),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = result.outcomeStatus.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = textColor
                )
                Text(
                    text = "Only publicly exposed RF protocol parameters were observed. No fare balance, account number, or encrypted transit application data was read.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = textColor
                )
            }
        }
    }
}

@Composable
private fun InspectionCategoryCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            content()
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CardDetailsScreenPreview() {
    val sample = CardScanResult(
        scanId = "preview-1",
        timestampMillis = 1732752000000L,
        maskedUid = "04:A2:••:••:••:••:••",
        uidByteCount = 7,
        detectedTechnologies = listOf(
            TechnologyCatalog.describe("android.nfc.tech.NfcA"),
            TechnologyCatalog.describe("android.nfc.tech.IsoDep")
        ),
        publicMetadata = mapOf(
            "ATQA" to "0x0344",
            "SAK" to "0x20 (ISO-DEP compliant)"
        ),
        ndefRecordsSummary = emptyList(),
        outcomeStatus = ScanOutcomeStatus.TECHNOLOGY_IDENTIFIED_PROTECTED_NOT_INSPECTED,
        authorizationRequiredNotes = listOf(SensitiveDataPolicy.PROTECTED_TRANSIT_DATA_NOTICE),
        unknownOrUnsupportedNotes = listOf("Fare balance cannot be determined without operator keys.")
    )
    NfcBusInspectorTheme {
        CardDetailsScreen(
            uiState = CardDetailsUiState(
                isLoading = false,
                scanResult = sample,
                diagnosticReport = DiagnosticReport(
                    scanId = sample.scanId,
                    scanDateTimeUtc = "2024-11-28 00:00:00 UTC",
                    scanTimestampMillis = sample.timestampMillis,
                    deviceManufacturer = "Samsung",
                    deviceModel = "SM-S921B",
                    androidVersion = "14",
                    androidSdkInt = 34,
                    nfcHardwareSupported = true,
                    nfcEnabledState = "Enabled",
                    maskedUid = sample.maskedUid,
                    uidByteCount = 7,
                    isLikelyRandomUid = false,
                    technologyClasses = listOf("android.nfc.tech.NfcA", "android.nfc.tech.IsoDep"),
                    technologySummaries = listOf("NFC-A", "ISO-DEP"),
                    publicMetadata = sample.publicMetadata,
                    ndefRecords = emptyList(),
                    readLimitations = sample.authorizationRequiredNotes,
                    compatibilityAssessments = listOf(
                        CompatibilityAssessment.BASIC_NFC_DETECTION_SUCCEEDED,
                        CompatibilityAssessment.ISODEP_DETECTED_PROTOCOL_NOT_IDENTIFIED
                    )
                )
            ),
            onBackClick = {}
        )
    }
}
