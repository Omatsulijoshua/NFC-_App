package com.nfctagworkbench.app.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Nfc
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nfctagworkbench.app.ui.ArmedNfcMode
import com.nfctagworkbench.app.ui.WorkbenchUiState
import com.nfctagworkbench.app.ui.theme.WorkbenchColors

@Composable
fun ToolsScreen(
    state: WorkbenchUiState,
    onArmClear: () -> Unit,
    onArmLock: () -> Unit,
    onCancelMode: () -> Unit
) {
    var showClearConfirm by remember { mutableStateOf(false) }
    var lockAcknowledged by remember { mutableStateOf(false) }
    var showLockConfirm by remember { mutableStateOf(false) }

    val isClearArmed = state.armedMode == ArmedNfcMode.CLEAR
    val isLockArmed = state.armedMode == ArmedNfcMode.LOCK

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            icon = { Icon(Icons.Outlined.CleaningServices, contentDescription = null, tint = WorkbenchColors.Caution) },
            title = { Text("Confirm Clear / Erase Tag") },
            text = {
                Text(
                    "Clearing a tag writes an empty NDEF message and erases all existing standard NDEF records on the next writable NFC tag you tap. Are you sure you want to continue?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        onArmClear()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WorkbenchColors.Caution)
                ) { Text("Arm Clear Mode") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showLockConfirm) {
        AlertDialog(
            onDismissRequest = { showLockConfirm = false },
            icon = { Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = WorkbenchColors.Danger) },
            title = { Text("Final Confirmation — Permanent Lock") },
            text = {
                Text(
                    "Locking an NFC tag sets hardware read-only bits via makeReadOnly(). Once locked, the tag can NEVER be written to, edited, or cleared again. Proceed only if you are sure."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLockConfirm = false
                        lockAcknowledged = false
                        onArmLock()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WorkbenchColors.Danger)
                ) { Text("Arm Permanent Lock") }
            },
            dismissButton = {
                TextButton(onClick = { showLockConfirm = false }) { Text("Cancel") }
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

        if (isClearArmed || isLockArmed) {
            val accentColor = if (isLockArmed) WorkbenchColors.Danger else WorkbenchColors.Caution
            val bgColor = if (isLockArmed) WorkbenchColors.DangerSoft else WorkbenchColors.CautionSoft
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = bgColor),
                    border = BorderStroke(1.5.dp, accentColor),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Nfc, contentDescription = null, tint = accentColor)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isLockArmed) "Permanent Lock Mode Armed — Tap Tag" else "Clear Mode Armed — Tap Tag",
                                style = MaterialTheme.typography.titleMedium,
                                color = accentColor
                            )
                        }
                        Text(
                            text = if (isLockArmed) {
                                "Hold a writable NDEF tag steady to permanently lock it as read-only. Mode automatically disarms after one tap."
                            } else {
                                "Hold a writable NDEF tag steady to clear all NDEF records. Mode automatically disarms after one tap."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = WorkbenchColors.InkPrimary
                        )
                        OutlinedButton(onClick = onCancelMode) {
                            Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Cancel")
                        }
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
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.CleaningServices,
                            contentDescription = null,
                            tint = WorkbenchColors.Caution
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Clear / Erase NFC Tag", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Erases all standard NDEF content from a writable NFC tag (such as NTAG213/215/216 or MIFARE Ultralight) by writing a standard empty NDEF message and verifying the tag is clear.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WorkbenchColors.InkSecondary
                    )
                    Text(
                        text = "Safety: Cannot erase permanently locked tags or encrypted/proprietary smart cards. Automatically disarms after one tag.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WorkbenchColors.InkSecondary
                    )
                    Button(
                        onClick = { showClearConfirm = true },
                        enabled = !isClearArmed && !isLockArmed,
                        colors = ButtonDefaults.buttonColors(containerColor = WorkbenchColors.Caution),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Clear NFC Tag")
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = WorkbenchColors.Surface),
                border = BorderStroke(1.dp, WorkbenchColors.Danger.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = WorkbenchColors.Danger
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Lock Tag (Permanent Read-Only)", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Makes a writable NDEF tag permanently read-only so its records cannot be altered or erased by anyone later (useful for public posters, signage, or business cards).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WorkbenchColors.InkSecondary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = lockAcknowledged,
                            onCheckedChange = { lockAcknowledged = it }
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "I understand that locking an NFC tag is permanent and irreversible.",
                            style = MaterialTheme.typography.bodySmall,
                            color = WorkbenchColors.Danger
                        )
                    }
                    Button(
                        onClick = { showLockConfirm = true },
                        enabled = lockAcknowledged && !isClearArmed && !isLockArmed,
                        colors = ButtonDefaults.buttonColors(containerColor = WorkbenchColors.Danger),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Lock Tag Permanently")
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
