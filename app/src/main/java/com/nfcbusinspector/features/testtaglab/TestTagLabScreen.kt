package com.nfcbusinspector.features.testtaglab

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nfcbusinspector.domain.models.NfcAvailabilityState
import com.nfcbusinspector.nfc.NdefReader
import com.nfcbusinspector.ui.theme.AmberWarningBg
import com.nfcbusinspector.ui.theme.AmberWarningBorder
import com.nfcbusinspector.ui.theme.AmberWarningText
import com.nfcbusinspector.ui.theme.ErrorContainerBg
import com.nfcbusinspector.ui.theme.ErrorRed
import com.nfcbusinspector.ui.theme.InfoSlateBg
import com.nfcbusinspector.ui.theme.InfoSlateBorder
import com.nfcbusinspector.ui.theme.InfoSlateText
import com.nfcbusinspector.ui.theme.NfcBusInspectorTheme

@Composable
fun TestTagLabScreen(
    uiState: TestTagLabUiState,
    onSelectMode: (TestTagLabMode) -> Unit,
    onSelectRecordType: (TestTagRecordType) -> Unit,
    onUpdateContent: (String) -> Unit,
    onToggleAuthorizationConfirmation: (Boolean) -> Unit,
    onArmWriteClick: () -> Unit,
    onCancelArmedWriteClick: () -> Unit,
    onSimulateTestTagWriteAndVerify: () -> Unit,
    onSimulateTransitCardBlocked: () -> Unit,
    onScreenResumed: (Activity?) -> Unit = {},
    onScreenPausedOrDisposed: (Activity?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val lifecycleOwner = LocalLifecycleOwner.current
    var showConfirmWriteDialog by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, activity) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> onScreenResumed(activity)
                Lifecycle.Event.ON_PAUSE -> onScreenPausedOrDisposed(activity)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            onScreenPausedOrDisposed(activity)
        }
    }

    if (showConfirmWriteDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmWriteDialog = false },
            title = { Text("Confirm Authorized NDEF Test-Tag Write") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "You are about to arm an NDEF write that will overwrite existing NDEF records on the next tapped test tag."
                    )
                    Text(
                        "Record to write: ${uiState.recordPreview.expectedDecodedSummary} (${uiState.recordPreview.estimatedNdefMessageBytes} bytes)",
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Third-party transport cards (ISO-DEP / non-NDEF) are automatically blocked."
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmWriteDialog = false
                        onArmWriteClick()
                    },
                    modifier = Modifier.testTag("dialog_confirm_arm_write_button")
                ) {
                    Text("Arm Write & Tap Test Tag")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmWriteDialog = false }) {
                    Text("Cancel")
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
        // Visually separated Test Tag Lab header
        item {
            OutlinedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("test_tag_lab_header_card"),
                colors = CardDefaults.outlinedCardColors(containerColor = InfoSlateBg),
                border = BorderStroke(1.5.dp, InfoSlateBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Science,
                            contentDescription = null,
                            tint = InfoSlateText,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "AUTHORIZED TEST TAG LAB",
                                style = MaterialTheme.typography.labelLarge,
                                color = InfoSlateText
                            )
                            Text(
                                text = "Blank & Developer-Owned NDEF Tags Only",
                                style = MaterialTheme.typography.titleLarge,
                                color = InfoSlateText
                            )
                        }
                    }
                    Text(
                        text = "This laboratory is strictly separated from bus-card inspection. It reads and writes standard NFC Forum NDEF Text/URL records on developer-owned test tags (such as NTAG213/215/216) and automatically blocks detected transport cards.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InfoSlateText
                    )
                }
            }
        }

        // NDEF vs Proprietary Transport-Card Applications explanation
        item {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "NDEF Records vs. Proprietary Transit Applications",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "• NFC Forum NDEF: A public, unencrypted container format used on blank stickers, keyfobs, and test tags to store simple text or URLs.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "• Transport-Card Applications (ISO-DEP / DESFire / Calypso / MIFARE): Transit cards use mutually authenticated cryptographic file systems or server-side account tokens—not public NDEF records. No raw memory/block writes, cloning, or balance manipulation are permitted.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        // Mode switcher: Read NDEF vs Write & Verify NDEF
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TestTagLabMode.entries.forEach { labMode ->
                    FilterChip(
                        selected = uiState.mode == labMode,
                        onClick = { onSelectMode(labMode) },
                        label = { Text(labMode.title) },
                        modifier = Modifier.testTag("lab_mode_${labMode.name}")
                    )
                }
            }
        }

        if (uiState.mode == TestTagLabMode.READ_TEST_TAG) {
            item {
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Nfc,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Ready to Read Compatible Test Tag",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = "Tap an NDEF-formatted test tag against the back of your phone to inspect its NDEF Forum type, byte capacity, write-lock status, and records.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            // Write & Verify Mode Controls
            item {
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.EditNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Configure NDEF Record",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TestTagRecordType.entries.forEach { type ->
                                FilterChip(
                                    selected = uiState.draft.type == type,
                                    onClick = { onSelectRecordType(type) },
                                    label = { Text(type.label) },
                                    modifier = Modifier.testTag("record_type_${type.name}")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = uiState.draft.textOrUriContent,
                            onValueChange = onUpdateContent,
                            label = {
                                Text(
                                    if (uiState.draft.type == TestTagRecordType.TEXT) {
                                        "NDEF Text Payload (UTF-8)"
                                    } else {
                                        "NDEF URL Payload (https:// or http://)"
                                    }
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ndef_content_input"),
                            singleLine = true
                        )

                        // Exact pre-write record preview
                        RecordPreviewCard(preview = uiState.recordPreview)

                        // Overwrite warning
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
                                    text = "Overwrite Warning: Writing an NDEF message will overwrite any existing NDEF records currently stored on the target test tag.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AmberWarningText
                                )
                            }
                        }

                        HorizontalDivider()

                        // Explicit confirmation checkbox
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = uiState.userConfirmedAuthorizedTestTag,
                                onCheckedChange = onToggleAuthorizationConfirmation,
                                modifier = Modifier.testTag("confirm_authorized_test_tag_checkbox")
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "I confirm the target is my own blank or developer-owned test tag that I am authorized to write to (not a third-party bus card).",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        if (uiState.isWriteArmedWaitingForTap) {
                            OutlinedCard(
                                colors = CardDefaults.outlinedCardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Write Armed — Tap Authorized Test Tag Now",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "Hold your NDEF test tag flat against the phone until write and read-back verification complete.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    OutlinedButton(
                                        onClick = onCancelArmedWriteClick,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Cancel Armed Write")
                                    }
                                }
                            }
                        } else {
                            Button(
                                onClick = { showConfirmWriteDialog = true },
                                enabled = uiState.recordPreview.isValid && uiState.userConfirmedAuthorizedTestTag,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("arm_ndef_write_button")
                            ) {
                                Text("Write & Verify on Authorized Test Tag")
                            }
                        }
                    }
                }
            }
        }

        // Operation Result / Read-Back Verification Card
        val opResult = uiState.lastOperationResult
        if (opResult != null) {
            item {
                OperationResultCard(result = opResult)
            }
        }

        // Developer Lab Verification Simulator (Hardware-Free Verification)
        item {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.outlinedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Lab Verification Simulator (No Hardware Required)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Test the NDEF write + read-back verification flow on a simulated blank NTAG215 tag, or verify that a detected ISO-DEP transit card is automatically blocked.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(
                            onClick = onSimulateTestTagWriteAndVerify,
                            modifier = Modifier.testTag("simulate_test_tag_write_button")
                        ) {
                            Text("Simulate NTAG215 Write & Verify")
                        }
                        TextButton(
                            onClick = onSimulateTransitCardBlocked,
                            modifier = Modifier.testTag("simulate_transit_card_blocked_button")
                        ) {
                            Text("Simulate Transit Card Block")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordPreviewCard(preview: TestTagRecordPreview) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ndef_record_preview_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Exact Pre-Write NDEF Record Preview",
                style = MaterialTheme.typography.labelLarge
            )
            if (!preview.isValid) {
                Text(
                    text = preview.validationError ?: "Invalid record",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                Text(
                    text = "TNF / RTD: ${preview.tnfDescription} • ${preview.rtdTypeCode}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Expected Record: ${preview.expectedDecodedSummary}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = "Message Size: ${preview.estimatedNdefMessageBytes} bytes",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Payload Hex: ${preview.payloadHexPreview}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun OperationResultCard(result: TestTagLabOperationResult) {
    when (result) {
        is TestTagLabOperationResult.ReadSuccess -> {
            OutlinedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lab_operation_result_card"),
                colors = CardDefaults.outlinedCardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Test Tag NDEF Read Complete",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text("Masked UID: ${result.maskedUid}", fontFamily = FontFamily.Monospace)
                    Text("Tag Type: ${result.forumType}")
                    Text("Capacity: ${result.capacityBytes ?: 0} bytes • Writable: ${if (result.isWritable) "Yes" else "Read-Only"}")
                    if (result.records.isEmpty()) {
                        Text("Records: Empty NDEF message (0 records)")
                    } else {
                        result.records.forEach { rec -> Text("• $rec") }
                    }
                }
            }
        }

        is TestTagLabOperationResult.WriteAndVerifySuccess -> {
            OutlinedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lab_operation_result_card"),
                colors = CardDefaults.outlinedCardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Write & Read-Back Verification Succeeded",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text("Masked Test-Tag UID: ${result.maskedUid}", fontFamily = FontFamily.Monospace)
                    Text("Written (${result.bytesWritten} bytes): ${result.writtenSummary}")
                    Text(
                        text = "Read-Back Verified: ${result.verifiedReadBackRecords.joinToString()}",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        is TestTagLabOperationResult.OperationBlocked -> {
            OutlinedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lab_operation_result_card"),
                colors = CardDefaults.outlinedCardColors(containerColor = ErrorContainerBg),
                border = BorderStroke(1.dp, ErrorRed)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Block,
                            contentDescription = null,
                            tint = ErrorRed
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Operation Blocked by Safety Guard",
                            style = MaterialTheme.typography.titleMedium,
                            color = ErrorRed
                        )
                    }
                    Text("Masked UID: ${result.maskedUid}", fontFamily = FontFamily.Monospace)
                    Text(
                        text = result.reason,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        is TestTagLabOperationResult.OperationFailed -> {
            OutlinedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lab_operation_result_card"),
                colors = CardDefaults.outlinedCardColors(containerColor = AmberWarningBg),
                border = BorderStroke(1.dp, AmberWarningBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = AmberWarningText
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Test-Tag Operation Error",
                            style = MaterialTheme.typography.titleMedium,
                            color = AmberWarningText
                        )
                    }
                    Text("Masked UID: ${result.maskedUid}", fontFamily = FontFamily.Monospace)
                    Text(
                        text = result.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = AmberWarningText
                    )
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? {
    return when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}

@Preview(showBackground = true)
@Composable
private fun TestTagLabScreenPreview() {
    val engine = TestTagLabEngine(NdefReader())
    val draft = TestTagRecordDraft(
        type = TestTagRecordType.TEXT,
        textOrUriContent = "NFC Inspector Test Tag"
    )
    NfcBusInspectorTheme {
        TestTagLabScreen(
            uiState = TestTagLabUiState(
                nfcAvailability = NfcAvailabilityState.SUPPORTED_AND_ENABLED,
                mode = TestTagLabMode.WRITE_AND_VERIFY,
                draft = draft,
                recordPreview = engine.buildRecordPreview(draft),
                userConfirmedAuthorizedTestTag = true
            ),
            onSelectMode = {},
            onSelectRecordType = {},
            onUpdateContent = {},
            onToggleAuthorizationConfirmation = {},
            onArmWriteClick = {},
            onCancelArmedWriteClick = {},
            onSimulateTestTagWriteAndVerify = {},
            onSimulateTransitCardBlocked = {}
        )
    }
}
