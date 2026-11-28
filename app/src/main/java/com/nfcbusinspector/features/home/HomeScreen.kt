package com.nfcbusinspector.features.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.nfcbusinspector.domain.models.DeviceNfcCapabilityReport
import com.nfcbusinspector.domain.models.NfcAvailabilityState
import com.nfcbusinspector.nfc.CardScanResult
import com.nfcbusinspector.nfc.ScanOutcomeStatus
import com.nfcbusinspector.nfc.TechnologyCatalog
import com.nfcbusinspector.ui.theme.AmberWarningBg
import com.nfcbusinspector.ui.theme.AmberWarningBorder
import com.nfcbusinspector.ui.theme.AmberWarningText
import com.nfcbusinspector.ui.theme.InfoSlateBg
import com.nfcbusinspector.ui.theme.InfoSlateBorder
import com.nfcbusinspector.ui.theme.InfoSlateText
import com.nfcbusinspector.ui.theme.NfcBusInspectorTheme
import com.nfcbusinspector.ui.util.DateTimeFormatterUtil

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onStartScanClick: () -> Unit,
    onScanItemClick: (String) -> Unit,
    onViewAllHistoryClick: () -> Unit,
    onRefreshAvailability: () -> Unit,
    onOpenNfcSettingsClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshAvailability()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "NFC Bus Card Inspector",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Read-only smart-card technology & diagnostic tool",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            NfcAvailabilityStatusCard(
                availabilityState = uiState.nfcAvailability,
                onRefresh = onRefreshAvailability,
                onOpenNfcSettingsClick = onOpenNfcSettingsClick
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Nfc,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Inspect a Smart Card or Tag",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    Text(
                        text = "Tap a supported card against the NFC area on your phone.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Observes exposed RF standards (NFC-A/B/F/V, ISO-DEP, NDEF, and device-supported MIFARE classes) without modifying card memory or guessing protected keys.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onStartScanClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("scan_card_primary_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Nfc,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Scan a card",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }

        item {
            DeviceNfcCapabilityCard(report = uiState.capabilityReport)
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Scans",
                    style = MaterialTheme.typography.titleLarge
                )
                if (uiState.recentScans.isNotEmpty()) {
                    TextButton(onClick = onViewAllHistoryClick) {
                        Text("View all")
                    }
                }
            }
        }

        if (uiState.recentScans.isEmpty()) {
            item {
                OutlinedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_empty_recent_scans"),
                    colors = CardDefaults.outlinedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "No cards inspected yet",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Tap \"Scan a card\" to inspect a bus card or developer test tag. Identifiers are masked by default.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(uiState.recentScans, key = { it.scanId }) { scan ->
                RecentScanItemCard(
                    scan = scan,
                    onClick = { onScanItemClick(scan.scanId) }
                )
            }
        }
    }
}

@Composable
fun NfcAvailabilityStatusCard(
    availabilityState: NfcAvailabilityState,
    onRefresh: () -> Unit,
    onOpenNfcSettingsClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val (bgColor, borderColor, contentColor, icon) = when (availabilityState) {
        NfcAvailabilityState.SUPPORTED_AND_ENABLED -> AvailabilityStyle(
            bg = MaterialTheme.colorScheme.primaryContainer,
            border = MaterialTheme.colorScheme.primary,
            text = MaterialTheme.colorScheme.onPrimaryContainer,
            icon = Icons.Default.CheckCircle
        )
        NfcAvailabilityState.SUPPORTED_BUT_DISABLED -> AvailabilityStyle(
            bg = AmberWarningBg,
            border = AmberWarningBorder,
            text = AmberWarningText,
            icon = Icons.Default.WarningAmber
        )
        NfcAvailabilityState.UNSUPPORTED_HARDWARE -> AvailabilityStyle(
            bg = InfoSlateBg,
            border = InfoSlateBorder,
            text = InfoSlateText,
            icon = Icons.Default.ErrorOutline
        )
    }

    OutlinedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("nfc_availability_card"),
        colors = CardDefaults.outlinedCardColors(containerColor = bgColor),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = availabilityState.statusTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = contentColor
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = availabilityState.statusDescription,
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh NFC status",
                        tint = contentColor
                    )
                }
            }

            if (availabilityState == NfcAvailabilityState.SUPPORTED_BUT_DISABLED) {
                OutlinedButton(
                    onClick = onOpenNfcSettingsClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("open_nfc_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open Android NFC Settings")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeviceNfcCapabilityCard(
    report: DeviceNfcCapabilityReport,
    modifier: Modifier = Modifier
) {
    OutlinedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("device_nfc_capability_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.PhoneAndroid,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Device & NFC Capability Summary",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            CapabilityKeyValueRow(
                label = "NFC hardware",
                value = report.hardwareStatusLabel,
                testTag = "capability_hardware_status"
            )
            CapabilityKeyValueRow(
                label = "NFC enabled",
                value = report.enabledStatusLabel,
                testTag = "capability_enabled_status"
            )
            CapabilityKeyValueRow(
                label = "Device & Android version",
                value = report.formattedDeviceSummary,
                testTag = "capability_device_model"
            )
            CapabilityKeyValueRow(
                label = "MIFARE Classic hardware feature",
                value = if (report.supportsNxpMifareClassicFeature) {
                    "Exposed by this phone (com.nxp.mifare)"
                } else {
                    "Not exposed by this phone's NFC controller"
                }
            )

            HorizontalDivider()

            Text(
                text = "Device-Exposed Android TagTechnology Classes (Device Capability Only):",
                style = MaterialTheme.typography.labelLarge
            )

            if (report.exposedTechnologyClasses.isEmpty()) {
                Text(
                    text = "None (NFC hardware unsupported on this device)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    report.exposedTechnologyClasses.forEach { tech ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.extraSmall,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text(
                                text = tech.shortName,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Text(
                text = report.capabilityDisclaimer,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CapabilityKeyValueRow(
    label: String,
    value: String,
    testTag: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.45f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            modifier = Modifier
                .weight(0.55f)
                .let { if (testTag != null) it.testTag(testTag) else it }
        )
    }
}

private data class AvailabilityStyle(
    val bg: androidx.compose.ui.graphics.Color,
    val border: androidx.compose.ui.graphics.Color,
    val text: androidx.compose.ui.graphics.Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

@Composable
fun RecentScanItemCard(
    scan: CardScanResult,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedCard(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Masked UID: ${scan.maskedUid}",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                Surface(
                    color = InfoSlateBg,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, InfoSlateBorder)
                ) {
                    Text(
                        text = scan.outcomeStatus.badgeLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = InfoSlateText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = scan.outcomeStatus.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val techSummary = scan.detectedTechnologies.joinToString(", ") { it.shortName }
                .ifBlank { "None observed" }
            Text(
                text = "Technologies: $techSummary",
                style = MaterialTheme.typography.bodyMedium
            )

            Text(
                text = "Scanned: ${DateTimeFormatterUtil.formatTimestamp(scan.timestampMillis)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    NfcBusInspectorTheme {
        HomeScreen(
            uiState = HomeUiState(
                capabilityReport = DeviceNfcCapabilityReport(
                    availabilityState = NfcAvailabilityState.SUPPORTED_AND_ENABLED,
                    isHardwareSupported = true,
                    isNfcEnabled = true,
                    deviceManufacturer = "Samsung",
                    deviceModel = "SM-S921B",
                    androidReleaseVersion = "14",
                    androidSdkInt = 34,
                    supportsNxpMifareClassicFeature = true,
                    exposedTechnologyClasses = listOf(
                        TechnologyCatalog.describe("android.nfc.tech.NfcA"),
                        TechnologyCatalog.describe("android.nfc.tech.IsoDep"),
                        TechnologyCatalog.describe("android.nfc.tech.Ndef"),
                        TechnologyCatalog.describe("android.nfc.tech.MifareClassic")
                    )
                ),
                recentScans = listOf(
                    CardScanResult(
                        scanId = "preview-1",
                        timestampMillis = 1732752000000L,
                        maskedUid = "04:A2:••:••:••:••:••",
                        uidByteCount = 7,
                        detectedTechnologies = listOf(
                            TechnologyCatalog.describe("android.nfc.tech.NfcA"),
                            TechnologyCatalog.describe("android.nfc.tech.IsoDep")
                        ),
                        publicMetadata = mapOf("ATQA" to "0x0344", "SAK" to "0x20"),
                        ndefRecordsSummary = emptyList(),
                        outcomeStatus = ScanOutcomeStatus.TECHNOLOGY_IDENTIFIED_PROTECTED_NOT_INSPECTED,
                        authorizationRequiredNotes = listOf("Transit application requires issuer authorization."),
                        unknownOrUnsupportedNotes = emptyList()
                    )
                )
            ),
            onStartScanClick = {},
            onScanItemClick = {},
            onViewAllHistoryClick = {},
            onRefreshAvailability = {}
        )
    }
}
