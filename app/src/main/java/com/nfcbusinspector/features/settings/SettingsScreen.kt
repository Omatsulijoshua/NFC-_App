package com.nfcbusinspector.features.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.nfcbusinspector.security.PrivacyAndAboutContent
import com.nfcbusinspector.security.SensitiveDataPolicy
import com.nfcbusinspector.ui.theme.AmberWarningBg
import com.nfcbusinspector.ui.theme.AmberWarningBorder
import com.nfcbusinspector.ui.theme.AmberWarningText
import com.nfcbusinspector.ui.theme.NfcBusInspectorTheme

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onToggleRawUidStorage: (Boolean) -> Unit,
    onClearAllLocalData: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text("Delete all local data?") },
            text = {
                Text(
                    "This permanently deletes all saved scan records from the local database and resets " +
                        "raw test-tag identifier storage to disabled."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmDialog = false
                        onClearAllLocalData()
                    },
                    modifier = Modifier.testTag("confirm_reset_local_data_button")
                ) {
                    Text("Delete Everything", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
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
        item {
            Column {
                Text(
                    text = "Settings, Privacy & About",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Privacy policy, identifier masking controls, and device compatibility limitations",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // App Release Identity Card
        item {
            OutlinedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_release_info_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = PrivacyAndAboutContent.APP_NAME,
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    Text(
                        text = "Version ${PrivacyAndAboutContent.VERSION_NAME} • Package: ${PrivacyAndAboutContent.PACKAGE_ID}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Read-only NFC bus smart-card diagnostic inspector and authorized NDEF test-tag laboratory for Android & Samsung devices.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        // Privacy Controls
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
                            imageVector = Icons.Default.PrivacyTip,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Privacy Controls",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Store raw UID for my own test tags",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Disabled by default. Card identifiers are masked (e.g. 04:A2:••:••) in all normal views and reports.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = uiState.allowRawTestTagUidStorage,
                            onCheckedChange = onToggleRawUidStorage,
                            modifier = Modifier.testTag("raw_uid_opt_in_switch")
                        )
                    }

                    OutlinedCard(
                        colors = CardDefaults.outlinedCardColors(containerColor = AmberWarningBg),
                        border = BorderStroke(1.dp, AmberWarningBorder)
                    ) {
                        Text(
                            text = SensitiveDataPolicy.RAW_UID_OPT_IN_WARNING,
                            style = MaterialTheme.typography.bodyMedium,
                            color = AmberWarningText,
                            modifier = Modifier.padding(12.dp)
                        )
                    }

                    HorizontalDivider()

                    OutlinedButton(
                        onClick = { showDeleteConfirmDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("reset_local_data_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteForever,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Delete all local scan records & reset privacy settings")
                    }

                    if (!uiState.statusMessage.isNullOrBlank()) {
                        Text(
                            text = uiState.statusMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("settings_status_message")
                        )
                    }
                }
            }
        }

        // Privacy Policy Card
        item {
            OutlinedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("privacy_policy_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Policy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Privacy Policy — Local Storage & Identifiers",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }

                    PrivacyAndAboutContent.PRIVACY_POLICY_SECTIONS.forEachIndexed { index, (heading, body) ->
                        if (index > 0) {
                            HorizontalDivider()
                        }
                        Text(
                            text = heading,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // About and Compatibility Limitations Card
        item {
            OutlinedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("about_compatibility_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "About & Compatibility Limitations",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }

                    PrivacyAndAboutContent.COMPATIBILITY_LIMITATIONS_SECTIONS.forEachIndexed { index, (heading, body) ->
                        if (index > 0) {
                            HorizontalDivider()
                        }
                        Text(
                            text = heading,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    NfcBusInspectorTheme {
        SettingsScreen(
            uiState = SettingsUiState(allowRawTestTagUidStorage = false),
            onToggleRawUidStorage = {},
            onClearAllLocalData = {}
        )
    }
}
