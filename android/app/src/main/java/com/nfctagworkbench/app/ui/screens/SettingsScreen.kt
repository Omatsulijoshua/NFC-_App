package com.nfctagworkbench.app.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import com.nfctagworkbench.app.BuildConfig
import com.nfctagworkbench.app.ui.WorkbenchUiState
import com.nfctagworkbench.app.ui.theme.WorkbenchColors
import com.nfctagworkbench.diagnostic.DiagnosticSchemaConstants

@Composable
fun SettingsScreen(
    state: WorkbenchUiState,
    privacyOptionsRequired: Boolean,
    onToggleMaskUid: (Boolean) -> Unit,
    onToggleAutoSave: (Boolean) -> Unit,
    onClearAllHistory: () -> Unit,
    onOpenNfcSettings: () -> Unit,
    onOpenAdPrivacyOptions: () -> Unit
) {
    var showWipeConfirm by remember { mutableStateOf(false) }

    if (showWipeConfirm) {
        AlertDialog(
            onDismissRequest = { showWipeConfirm = false },
            title = { Text("Delete All Local History?") },
            text = { Text("This permanently deletes all saved scan and operation records from this device.") },
            confirmButton = {
                Button(
                    onClick = {
                        showWipeConfirm = false
                        onClearAllHistory()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WorkbenchColors.Danger)
                ) { Text("Delete All") }
            },
            dismissButton = {
                TextButton(onClick = { showWipeConfirm = false }) { Text("Cancel") }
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

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = WorkbenchColors.Surface),
                border = BorderStroke(1.dp, WorkbenchColors.Border),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Privacy & Local Storage", style = MaterialTheme.typography.titleMedium)

                    SettingToggleRow(
                        title = "Mask Tag UIDs by Default",
                        description = "Displays masked UIDs (e.g., C2:A6:••:••). Exported JSON reports always omit raw UIDs by default.",
                        checked = state.settings.maskUidByDefault,
                        onCheckedChange = onToggleMaskUid
                    )

                    HorizontalDivider(color = WorkbenchColors.Border)

                    SettingToggleRow(
                        title = "Save Operations to Local History",
                        description = "Stores read, write, clear, and lock reports in private on-device SQLite storage.",
                        checked = state.settings.autoSaveHistory,
                        onCheckedChange = onToggleAutoSave
                    )

                    HorizontalDivider(color = WorkbenchColors.Border)

                    OutlinedButton(
                        onClick = { showWipeConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = WorkbenchColors.Danger),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Clear All Local History (${state.history.size})")
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = WorkbenchColors.Surface),
                border = BorderStroke(1.dp, WorkbenchColors.Border),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Device & Supported Standards", style = MaterialTheme.typography.titleMedium)
                    InfoLine("App Version", BuildConfig.VERSION_NAME)
                    InfoLine("Diagnostic Schema", "${DiagnosticSchemaConstants.REPORT_TYPE} v${DiagnosticSchemaConstants.CURRENT_SCHEMA_VERSION}")
                    InfoLine("Device", "${Build.MANUFACTURER} ${Build.MODEL}")
                    InfoLine("Android Version", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                    InfoLine("NFC Hardware", state.nfcStatus.name)

                    HorizontalDivider(color = WorkbenchColors.Border)

                    Text(
                        text = "Supported: 13.56 MHz NFC Forum NDEF tags (NTAG213/215/216, MIFARE Ultralight, Type 1–5 NDEF), ISO 14443-A/B, ISO 15693, FeliCa public metadata.\n\nNot Supported: 125 kHz LF RFID tags, encrypted/protected smart card sector cracking, UID rewriting, or card cloning.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WorkbenchColors.InkSecondary
                    )

                    OutlinedButton(
                        onClick = onOpenNfcSettings,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Open Android NFC Settings")
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = WorkbenchColors.SurfaceMuted),
                border = BorderStroke(1.dp, WorkbenchColors.Border),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Privacy & Advertising Policy", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "All NFC tag scanning, writing, clearing, and scan history stay strictly on your device. NFC Tag Workbench never uploads your tag metadata, UIDs, or Wi-Fi passphrases to any server, and masks UIDs by default.\n\nNetwork access is used solely by Google AdMob to display banner ads and manage regional ad consent (UMP). AdMob may process your Google Advertising ID, IP-derived approximate location, and ad interaction diagnostics under Google's Privacy Policy.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WorkbenchColors.InkSecondary
                    )
                    if (privacyOptionsRequired) {
                        OutlinedButton(
                            onClick = onOpenAdPrivacyOptions,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Manage Ad Privacy Options")
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(description, style = MaterialTheme.typography.bodySmall, color = WorkbenchColors.InkSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = WorkbenchColors.InkSecondary)
        Text(value, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
    }
}
