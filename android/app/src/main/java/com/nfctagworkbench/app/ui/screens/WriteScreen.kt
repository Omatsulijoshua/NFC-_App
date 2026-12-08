package com.nfctagworkbench.app.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Nfc
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.nfctagworkbench.app.ui.ArmedNfcMode
import com.nfctagworkbench.app.ui.WorkbenchUiState
import com.nfctagworkbench.app.ui.theme.WorkbenchColors
import com.nfctagworkbench.diagnostic.NdefPayloadCodec
import com.nfctagworkbench.diagnostic.WifiSecurityType
import com.nfctagworkbench.diagnostic.WritableNdefDraft

private enum class DraftTypeOption(val label: String) {
    TEXT("Text"),
    URL("URL"),
    WIFI("Wi-Fi"),
    PHONE("Phone"),
    EMAIL("Email"),
    CONTACT("Contact")
}

@Composable
fun WriteScreen(
    state: WorkbenchUiState,
    onAddDraft: (WritableNdefDraft) -> Unit,
    onRemoveDraft: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onArmWrite: () -> Unit,
    onCancelWrite: () -> Unit
) {
    var selectedType by remember { mutableStateOf(DraftTypeOption.TEXT) }
    var textInput by remember { mutableStateOf("") }
    var langInput by remember { mutableStateOf("en") }
    var urlInput by remember { mutableStateOf("") }
    var phoneInput by remember { mutableStateOf("") }
    var emailAddress by remember { mutableStateOf("") }
    var emailSubject by remember { mutableStateOf("") }
    var emailBody by remember { mutableStateOf("") }
    var wifiSsid by remember { mutableStateOf("") }
    var wifiPassword by remember { mutableStateOf("") }
    var wifiSecurity by remember { mutableStateOf(WifiSecurityType.WPA2_PSK) }
    var contactName by remember { mutableStateOf("") }
    var contactOrg by remember { mutableStateOf("") }
    var contactPhone by remember { mutableStateOf("") }
    var contactEmail by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showOverwriteConfirm by remember { mutableStateOf(false) }

    val isWriteArmed = state.armedMode == ArmedNfcMode.WRITE

    if (showOverwriteConfirm) {
        AlertDialog(
            onDismissRequest = { showOverwriteConfirm = false },
            title = { Text("Confirm Overwrite & Write") },
            text = {
                Text(
                    "Writing ${state.writeQueue.size} NDEF record(s) (~${state.estimatedWriteBytes} bytes) will overwrite any existing NDEF data on the tapped tag, followed by automatic read-back verification."
                )
            },
            confirmButton = {
                Button(onClick = {
                    showOverwriteConfirm = false
                    onArmWrite()
                }) { Text("Arm Write Mode") }
            },
            dismissButton = {
                TextButton(onClick = { showOverwriteConfirm = false }) { Text("Cancel") }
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

        if (isWriteArmed) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = WorkbenchColors.AccentSoft),
                    border = BorderStroke(1.5.dp, WorkbenchColors.Accent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Nfc, contentDescription = null, tint = WorkbenchColors.Accent)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Write Mode Armed — Tap NFC Tag Now",
                                style = MaterialTheme.typography.titleMedium,
                                color = WorkbenchColors.Accent
                            )
                        }
                        Text(
                            "Hold a writable NFC tag steady against the back of your device. Write Mode automatically disarms after one tag.",
                            style = MaterialTheme.typography.bodySmall,
                            color = WorkbenchColors.InkPrimary
                        )
                        OutlinedButton(onClick = onCancelWrite) {
                            Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Cancel Write Mode")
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
                    Text("Add NDEF Record", style = MaterialTheme.typography.titleMedium)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DraftTypeOption.entries.forEach { option ->
                            FilterChip(
                                selected = selectedType == option,
                                onClick = {
                                    selectedType = option
                                    validationError = null
                                },
                                label = { Text(option.label) }
                            )
                        }
                    }

                    when (selectedType) {
                        DraftTypeOption.TEXT -> {
                            OutlinedTextField(
                                value = textInput,
                                onValueChange = { textInput = it },
                                label = { Text("Text content") },
                                placeholder = { Text("Enter plain text to store on tag") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = langInput,
                                onValueChange = { langInput = it.take(10) },
                                label = { Text("Language code (ISO-639)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        DraftTypeOption.URL -> {
                            OutlinedTextField(
                                value = urlInput,
                                onValueChange = { urlInput = it },
                                label = { Text("Website URL") },
                                placeholder = { Text("https://example.com") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        DraftTypeOption.WIFI -> {
                            OutlinedTextField(
                                value = wifiSsid,
                                onValueChange = { wifiSsid = it },
                                label = { Text("Network SSID") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                WifiSecurityType.entries.forEach { sec ->
                                    FilterChip(
                                        selected = wifiSecurity == sec,
                                        onClick = { wifiSecurity = sec },
                                        label = { Text(sec.label) }
                                    )
                                }
                            }
                            if (wifiSecurity != WifiSecurityType.OPEN) {
                                OutlinedTextField(
                                    value = wifiPassword,
                                    onValueChange = { wifiPassword = it },
                                    label = { Text("Wi-Fi Password") },
                                    visualTransformation = PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Text(
                                "Privacy note: Wi-Fi passwords are written only to your NFC tag and are redacted in scan history and exports.",
                                style = MaterialTheme.typography.bodySmall,
                                color = WorkbenchColors.InkSecondary
                            )
                        }
                        DraftTypeOption.PHONE -> {
                            OutlinedTextField(
                                value = phoneInput,
                                onValueChange = { phoneInput = it },
                                label = { Text("Phone number") },
                                placeholder = { Text("+1 555 0100") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        DraftTypeOption.EMAIL -> {
                            OutlinedTextField(
                                value = emailAddress,
                                onValueChange = { emailAddress = it },
                                label = { Text("Recipient email") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = emailSubject,
                                onValueChange = { emailSubject = it },
                                label = { Text("Subject (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = emailBody,
                                onValueChange = { emailBody = it },
                                label = { Text("Body (optional)") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        DraftTypeOption.CONTACT -> {
                            OutlinedTextField(
                                value = contactName,
                                onValueChange = { contactName = it },
                                label = { Text("Full Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = contactOrg,
                                onValueChange = { contactOrg = it },
                                label = { Text("Organization (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = contactPhone,
                                onValueChange = { contactPhone = it },
                                label = { Text("Phone (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = contactEmail,
                                onValueChange = { contactEmail = it },
                                label = { Text("Email (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    validationError?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = WorkbenchColors.Danger)
                    }

                    Button(
                        onClick = {
                            validationError = null
                            val draft: WritableNdefDraft? = when (selectedType) {
                                DraftTypeOption.TEXT -> {
                                    if (textInput.isBlank()) {
                                        validationError = "Enter some text before adding."
                                        null
                                    } else {
                                        val d = WritableNdefDraft.Text(textInput.trim(), langInput.trim().ifEmpty { "en" })
                                        textInput = ""
                                        d
                                    }
                                }
                                DraftTypeOption.URL -> {
                                    if (urlInput.isBlank()) {
                                        validationError = "Enter a valid URL."
                                        null
                                    } else {
                                        val d = WritableNdefDraft.Url(urlInput.trim())
                                        urlInput = ""
                                        d
                                    }
                                }
                                DraftTypeOption.WIFI -> {
                                    if (wifiSsid.isBlank()) {
                                        validationError = "Enter a Wi-Fi network SSID."
                                        null
                                    } else if (wifiSecurity != WifiSecurityType.OPEN && wifiPassword.isBlank()) {
                                        validationError = "Enter a Wi-Fi password or select Open network."
                                        null
                                    } else {
                                        val d = WritableNdefDraft.Wifi(wifiSsid.trim(), wifiSecurity, wifiPassword)
                                        wifiSsid = ""
                                        wifiPassword = ""
                                        d
                                    }
                                }
                                DraftTypeOption.PHONE -> {
                                    if (phoneInput.isBlank()) {
                                        validationError = "Enter a phone number."
                                        null
                                    } else {
                                        val d = WritableNdefDraft.Phone(phoneInput.trim())
                                        phoneInput = ""
                                        d
                                    }
                                }
                                DraftTypeOption.EMAIL -> {
                                    if (emailAddress.isBlank() || !emailAddress.contains("@")) {
                                        validationError = "Enter a valid email address."
                                        null
                                    } else {
                                        val d = WritableNdefDraft.Email(emailAddress.trim(), emailSubject.trim(), emailBody.trim())
                                        emailAddress = ""
                                        emailSubject = ""
                                        emailBody = ""
                                        d
                                    }
                                }
                                DraftTypeOption.CONTACT -> {
                                    if (contactName.isBlank()) {
                                        validationError = "Enter a contact name."
                                        null
                                    } else {
                                        val d = WritableNdefDraft.Contact(
                                            fullName = contactName.trim(),
                                            phone = contactPhone.trim(),
                                            email = contactEmail.trim(),
                                            organization = contactOrg.trim()
                                        )
                                        contactName = ""
                                        contactOrg = ""
                                        contactPhone = ""
                                        contactEmail = ""
                                        d
                                    }
                                }
                            }
                            if (draft != null) onAddDraft(draft)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Record to Message")
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Write Message Queue (${state.writeQueue.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Estimated size: ${state.estimatedWriteBytes} bytes",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = WorkbenchColors.InkSecondary
                    )
                }
                if (state.writeQueue.isNotEmpty()) {
                    TextButton(onClick = onClearQueue) { Text("Clear List") }
                }
            }
        }

        if (state.writeQueue.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = WorkbenchColors.SurfaceMuted),
                    border = BorderStroke(1.dp, WorkbenchColors.Border),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No records queued yet. Add one or more records above to preview byte size and write to a writable NFC tag.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WorkbenchColors.InkSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            itemsIndexed(state.writeQueue) { index, draft ->
                val sizeBytes = NdefPayloadCodec.encode(draft).estimatedMessageBytes()
                Card(
                    colors = CardDefaults.cardColors(containerColor = WorkbenchColors.Surface),
                    border = BorderStroke(1.dp, WorkbenchColors.Border),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(color = WorkbenchColors.AccentSoft, shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        draft.displayTitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = WorkbenchColors.Accent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    "~$sizeBytes B",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = WorkbenchColors.InkSecondary
                                )
                            }
                            Text(
                                text = draft.previewSummary,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        IconButton(onClick = { onRemoveDraft(index) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove record")
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = { showOverwriteConfirm = true },
                    enabled = !isWriteArmed,
                    colors = ButtonDefaults.buttonColors(containerColor = WorkbenchColors.Accent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.Nfc, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Write to NFC Tag (~${state.estimatedWriteBytes} B)")
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
