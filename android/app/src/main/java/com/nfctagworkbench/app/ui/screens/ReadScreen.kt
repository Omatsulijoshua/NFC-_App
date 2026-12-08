package com.nfctagworkbench.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Nfc
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nfctagworkbench.app.nfc.DecodedRecordUi
import com.nfctagworkbench.app.nfc.TagInspectionSnapshot
import com.nfctagworkbench.app.ui.NfcHardwareStatus
import com.nfctagworkbench.app.ui.WorkbenchUiState
import com.nfctagworkbench.app.ui.theme.WorkbenchColors
import com.nfctagworkbench.diagnostic.DiagnosticReport

@Composable
fun ReadScreen(
    state: WorkbenchUiState,
    onToggleRevealUid: () -> Unit,
    onSaveLabel: (String) -> Unit,
    onCopyText: (String, String) -> Unit,
    onOpenUri: (String) -> Unit,
    onShareJson: (DiagnosticReport) -> Unit,
    onShareText: (DiagnosticReport) -> Unit
) {
    var showLabelDialog by remember { mutableStateOf(false) }

    val snapshot = state.lastSnapshot
    if (showLabelDialog && snapshot != null) {
        var labelInput by remember(snapshot.report.scanId) {
            mutableStateOf(snapshot.report.card.userCardLabel.orEmpty())
        }
        AlertDialog(
            onDismissRequest = { showLabelDialog = false },
            title = { Text("Tag Label (Optional)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Attach an optional local label to help recognize this tag in History. Stored separately from the hardware UID.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WorkbenchColors.InkSecondary
                    )
                    OutlinedTextField(
                        value = labelInput,
                        onValueChange = { labelInput = it.take(120) },
                        label = { Text("Label") },
                        placeholder = { Text("e.g., Office Wi-Fi Sticker") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveLabel(labelInput)
                    showLabelDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showLabelDialog = false }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        if (snapshot == null) {
            item {
                ReadyToScanCard(nfcStatus = state.nfcStatus)
            }
        } else {
            item {
                TagOverviewCard(
                    snapshot = snapshot,
                    revealRawUid = state.revealSessionUid,
                    onToggleRevealUid = onToggleRevealUid,
                    onEditLabel = { showLabelDialog = true },
                    onShareJson = { onShareJson(snapshot.report) },
                    onShareText = { onShareText(snapshot.report) }
                )
            }

            item {
                Text(
                    text = "NDEF Records (${snapshot.decodedRecords.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = WorkbenchColors.InkPrimary
                )
            }

            if (snapshot.decodedRecords.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = WorkbenchColors.Surface),
                        border = BorderStroke(1.dp, WorkbenchColors.Border),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = when (snapshot.report.ndef.status) {
                                    "empty" -> "Tag is empty (0 NDEF records)"
                                    "ndef_formatable_no_public_ndef" -> "No public NDEF records found"
                                    else -> "No readable NDEF message"
                                },
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = snapshot.report.compatibilityAssessment.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = WorkbenchColors.InkSecondary
                            )
                        }
                    }
                }
            } else {
                items(snapshot.decodedRecords, key = { it.index }) { rec ->
                    NdefRecordCard(
                        record = rec,
                        onCopy = { onCopyText(rec.decoded.category, rec.decoded.primaryText) },
                        onOpenUri = onOpenUri
                    )
                }
            }

            item {
                TechnicalMetadataCard(snapshot = snapshot)
            }

            if (snapshot.report.errorsAndLimitations.isNotEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = WorkbenchColors.SurfaceMuted),
                        border = BorderStroke(1.dp, WorkbenchColors.Border),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Diagnostic Notices", style = MaterialTheme.typography.titleSmall)
                            snapshot.report.errorsAndLimitations.forEach { notice ->
                                Text(
                                    text = "• ${notice.message}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WorkbenchColors.InkSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun ReadyToScanCard(nfcStatus: NfcHardwareStatus) {
    Card(
        colors = CardDefaults.cardColors(containerColor = WorkbenchColors.Surface),
        border = BorderStroke(1.dp, WorkbenchColors.Border),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = WorkbenchColors.AccentSoft,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.size(64.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Nfc,
                    contentDescription = "NFC Ready",
                    tint = WorkbenchColors.Accent,
                    modifier = Modifier.padding(16.dp)
                )
            }
            Text(
                text = when (nfcStatus) {
                    NfcHardwareStatus.ENABLED -> "Ready to Read NFC Tag"
                    NfcHardwareStatus.DISABLED -> "NFC Is Turned Off"
                    NfcHardwareStatus.UNSUPPORTED -> "NFC Hardware Not Detected"
                },
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = when (nfcStatus) {
                    NfcHardwareStatus.ENABLED ->
                        "Hold an NFC tag or card against the back of your device to inspect public metadata and NDEF records."
                    NfcHardwareStatus.DISABLED ->
                        "Enable NFC in your Android system settings to read, write, or clear tags."
                    NfcHardwareStatus.UNSUPPORTED ->
                        "This device does not report built-in NFC hardware."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = WorkbenchColors.InkSecondary
            )
            Text(
                text = "Foreground-only scanning • Standard 13.56 MHz NFC Forum tags • Raw UID masked by default",
                style = MaterialTheme.typography.bodySmall,
                color = WorkbenchColors.InkSecondary
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagOverviewCard(
    snapshot: TagInspectionSnapshot,
    revealRawUid: Boolean,
    onToggleRevealUid: () -> Unit,
    onEditLabel: () -> Unit,
    onShareJson: () -> Unit,
    onShareText: () -> Unit
) {
    val report = snapshot.report
    val isWritable = report.ndef.isWritableFlag
    val displayedUid = if (revealRawUid && snapshot.sessionRawUid != null) {
        snapshot.sessionRawUid
    } else {
        report.card.uidMasked ?: "N/A"
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = WorkbenchColors.Surface),
        border = BorderStroke(1.dp, WorkbenchColors.Border),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = report.card.userCardLabel ?: "Inspected NFC Tag",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = report.authorizationContext.mode.replace('_', ' ').uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = WorkbenchColors.Accent
                    )
                }
                IconButton(onClick = onEditLabel) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Edit tag label")
                }
            }

            Surface(
                color = WorkbenchColors.SurfaceMuted,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = if (revealRawUid) "UID (Session Display Only)" else "UID (Masked)",
                            style = MaterialTheme.typography.bodySmall,
                            color = WorkbenchColors.InkSecondary
                        )
                        Text(
                            text = displayedUid,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    if (snapshot.sessionRawUid != null) {
                        IconButton(onClick = onToggleRevealUid) {
                            Icon(
                                imageVector = if (revealRawUid) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = "Toggle UID visibility"
                            )
                        }
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isWritable != null) {
                    AssistChip(
                        onClick = {},
                        label = { Text(if (isWritable) "Writable" else "Read-Only / Locked") },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isWritable) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
                report.ndef.maxSizeBytes?.let { maxBytes ->
                    AssistChip(
                        onClick = {},
                        label = { Text("${snapshot.usedNdefBytes} / $maxBytes B used") }
                    )
                }
                report.card.uidByteLength?.let { uidLen ->
                    AssistChip(onClick = {}, label = { Text("$uidLen-byte UID") })
                }
            }

            Text(
                text = report.compatibilityAssessment.summary,
                style = MaterialTheme.typography.bodySmall,
                color = WorkbenchColors.InkSecondary
            )

            HorizontalDivider(color = WorkbenchColors.Border)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onShareJson,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export JSON")
                }
                OutlinedButton(
                    onClick = onShareText,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export Text")
                }
            }
        }
    }
}

@Composable
private fun NdefRecordCard(
    record: DecodedRecordUi,
    onCopy: () -> Unit,
    onOpenUri: (String) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = WorkbenchColors.Surface),
        border = BorderStroke(1.dp, WorkbenchColors.Border),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = WorkbenchColors.AccentSoft,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "#${record.index} ${record.decoded.category}",
                        style = MaterialTheme.typography.labelMedium,
                        color = WorkbenchColors.Accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = "${record.tnfName} • ${record.payloadByteLength} B",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = WorkbenchColors.InkSecondary
                )
            }

            Text(
                text = record.decoded.primaryText.ifEmpty { "(empty payload)" },
                style = MaterialTheme.typography.bodyMedium,
                color = WorkbenchColors.InkPrimary
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onCopy) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy")
                }
                record.decoded.actionUri?.let { uri ->
                    TextButton(onClick = { onOpenUri(uri) }) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Open")
                    }
                }
            }
        }
    }
}

@Composable
private fun TechnicalMetadataCard(snapshot: TagInspectionSnapshot) {
    val card = snapshot.report.card
    val meta = card.publicMetadata

    Card(
        colors = CardDefaults.cardColors(containerColor = WorkbenchColors.Surface),
        border = BorderStroke(1.dp, WorkbenchColors.Border),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Public Technical Metadata", style = MaterialTheme.typography.titleSmall)
            MetadataRow("Protocol", meta.protocol ?: "Not exposed")
            meta.atqaHex?.let { MetadataRow("ATQA", it) }
            meta.sakHex?.let { MetadataRow("SAK", it) }
            meta.historicalBytesHex?.let { MetadataRow("Historical Bytes", it) }
            meta.reportedMemoryBytes?.let { MetadataRow("Reported Capacity", "$it bytes") }
            meta.reportedSectorCount?.let { MetadataRow("Reported Sectors", "$it") }
            MetadataRow("Can Lock Read-Only", if (snapshot.canMakeReadOnly) "Yes" else "No / Unknown")
            MetadataRow(
                "Android Techs",
                card.technologies.joinToString(", ") { it.substringAfterLast('.') }.ifEmpty { "None" }
            )
        }
    }
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = WorkbenchColors.InkSecondary)
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = WorkbenchColors.InkPrimary
        )
    }
}
