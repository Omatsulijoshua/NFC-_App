package com.nfctagworkbench.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.unit.dp
import com.nfctagworkbench.app.data.HistoryRecordEntry
import com.nfctagworkbench.app.ui.WorkbenchUiState
import com.nfctagworkbench.app.ui.theme.WorkbenchColors
import com.nfctagworkbench.diagnostic.DiagnosticReport

private val HISTORY_FILTERS = listOf(
    "all" to "All",
    "read_only_inspection" to "Read",
    "ndef_write_verified" to "Write",
    "ndef_erase_verified" to "Clear",
    "ndef_lock_verified" to "Lock"
)

@Composable
fun HistoryScreen(
    state: WorkbenchUiState,
    onSelectFilter: (String) -> Unit,
    onUpdateLabel: (String, String) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onShareJson: (DiagnosticReport) -> Unit,
    onShareText: (DiagnosticReport) -> Unit
) {
    var selectedEntry by remember { mutableStateOf<HistoryRecordEntry?>(null) }

    val filtered = remember(state.history, state.historyFilter) {
        if (state.historyFilter == "all") state.history
        else state.history.filter { it.operationMode == state.historyFilter }
    }

    selectedEntry?.let { entry ->
        var labelText by remember(entry.scanId) { mutableStateOf(entry.userLabel.orEmpty()) }
        AlertDialog(
            onDismissRequest = { selectedEntry = null },
            title = { Text(entry.userLabel ?: "Scan Details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "UID (Masked): ${entry.uidMasked}",
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Captured (UTC): ${entry.capturedAtUtc}",
                        style = MaterialTheme.typography.bodySmall,
                        color = WorkbenchColors.InkSecondary
                    )
                    Text(
                        text = entry.summary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = labelText,
                        onValueChange = { labelText = it.take(120) },
                        label = { Text("Tag Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    HorizontalDivider(color = WorkbenchColors.Border)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { onShareJson(entry.report) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("JSON")
                        }
                        OutlinedButton(
                            onClick = { onShareText(entry.report) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Text")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateLabel(entry.scanId, labelText)
                    selectedEntry = null
                }) { Text("Save Label") }
            },
            dismissButton = {
                TextButton(onClick = { selectedEntry = null }) { Text("Close") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HISTORY_FILTERS.forEach { (key, label) ->
                    FilterChip(
                        selected = state.historyFilter == key,
                        onClick = { onSelectFilter(key) },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = WorkbenchColors.Surface),
                    border = BorderStroke(1.dp, WorkbenchColors.Border),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("No Saved Scans Yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Every read, write, clear, or lock operation is stored locally on this device (offline only) with masked UIDs.",
                            style = MaterialTheme.typography.bodySmall,
                            color = WorkbenchColors.InkSecondary
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.scanId }) { entry ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = WorkbenchColors.Surface),
                    border = BorderStroke(1.dp, WorkbenchColors.Border),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedEntry = entry }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = modeBadgeBackground(entry.operationMode),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = modeBadgeLabel(entry.operationMode),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = modeBadgeColor(entry.operationMode),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = entry.uidMasked,
                                    fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Text(
                                text = entry.userLabel ?: entry.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2
                            )
                            Text(
                                text = "${entry.capturedAtUtc} • ${entry.ndefRecordCount} record(s)",
                                style = MaterialTheme.typography.bodySmall,
                                color = WorkbenchColors.InkSecondary
                            )
                        }
                        IconButton(onClick = { onDeleteEntry(entry.scanId) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete record")
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

private fun modeBadgeLabel(mode: String): String = when (mode) {
    "ndef_write_verified" -> "WRITE"
    "ndef_erase_verified" -> "CLEAR"
    "ndef_lock_verified" -> "LOCK"
    else -> "READ"
}

private fun modeBadgeBackground(mode: String) = when (mode) {
    "ndef_erase_verified" -> WorkbenchColors.CautionSoft
    "ndef_lock_verified" -> WorkbenchColors.DangerSoft
    else -> WorkbenchColors.AccentSoft
}

private fun modeBadgeColor(mode: String) = when (mode) {
    "ndef_erase_verified" -> WorkbenchColors.Caution
    "ndef_lock_verified" -> WorkbenchColors.Danger
    else -> WorkbenchColors.Accent
}
