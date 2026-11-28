package com.nfcbusinspector.features.scan

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.nfcbusinspector.domain.models.ActiveScanPhase
import com.nfcbusinspector.domain.models.DeviceNfcCapabilityReport
import com.nfcbusinspector.domain.models.NfcAvailabilityState
import com.nfcbusinspector.ui.theme.AmberWarningBg
import com.nfcbusinspector.ui.theme.AmberWarningBorder
import com.nfcbusinspector.ui.theme.AmberWarningText
import com.nfcbusinspector.ui.theme.InfoSlateBg
import com.nfcbusinspector.ui.theme.InfoSlateBorder
import com.nfcbusinspector.ui.theme.InfoSlateText
import com.nfcbusinspector.ui.theme.NfcBusInspectorTheme

@Composable
fun ScanScreen(
    uiState: ScanUiState,
    onCancelClick: () -> Unit,
    onScanCompleted: (String) -> Unit,
    onRecordDemoScan: () -> Unit,
    onSimulateError: () -> Unit,
    onRetryScan: () -> Unit,
    onScreenResumed: (Activity?) -> Unit = {},
    onScreenPausedOrDisposed: (Activity?) -> Unit = {},
    onOpenNfcSettingsClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val lifecycleOwner = LocalLifecycleOwner.current

    // Lifecycle-aware foreground reader mode registration:
    // Enables reader mode strictly while ScanScreen is RESUMED and disables on PAUSE or dispose.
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

    LaunchedEffect(uiState.completedScanId) {
        val completedId = uiState.completedScanId
        if (completedId != null) {
            onScanCompleted(completedId)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            text = "Scan NFC Card",
            style = MaterialTheme.typography.headlineMedium
        )

        Surface(
            color = if (uiState.isForegroundReaderModeActive) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                InfoSlateBg
            },
            border = BorderStroke(
                1.dp,
                if (uiState.isForegroundReaderModeActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    InfoSlateBorder
                }
            ),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.testTag("reader_mode_badge")
        ) {
            Text(
                text = if (uiState.isForegroundReaderModeActive) {
                    "Foreground Reader Mode: Active"
                } else {
                    "Foreground Reader Mode: Inactive"
                },
                style = MaterialTheme.typography.labelLarge,
                color = if (uiState.isForegroundReaderModeActive) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    InfoSlateText
                },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        RestrainedNfcPulseIndicator(
            isScanning = uiState.phase == ActiveScanPhase.WAITING_FOR_CARD ||
                uiState.phase == ActiveScanPhase.CARD_DETECTED ||
                uiState.phase == ActiveScanPhase.READING_PUBLIC_DATA,
            isError = uiState.phase == ActiveScanPhase.SCAN_ERROR ||
                uiState.phase == ActiveScanPhase.UNSUPPORTED_TECHNOLOGY
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = uiState.phase.headline,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("scan_status_headline")
            )
            Text(
                text = uiState.phase.instruction,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (!uiState.statusDetailMessage.isNullOrBlank()) {
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.outlinedCardColors(containerColor = AmberWarningBg),
                    border = BorderStroke(1.dp, AmberWarningBorder)
                ) {
                    Text(
                        text = uiState.statusDetailMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = AmberWarningText,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        if (uiState.phase == ActiveScanPhase.NFC_DISABLED) {
            OutlinedButton(
                onClick = onOpenNfcSettingsClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("scan_open_nfc_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open Android NFC Settings")
            }
        }

        CardPositioningGuideCard()

        if (uiState.phase == ActiveScanPhase.SCAN_ERROR ||
            uiState.phase == ActiveScanPhase.UNSUPPORTED_TECHNOLOGY
        ) {
            OutlinedButton(
                onClick = onRetryScan,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text("Try waiting for card again")
            }
        }

        OutlinedButton(
            onClick = onCancelClick,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("cancel_scan_button"),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.onSurface
            )
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text("Cancel scan")
        }

        // Diagnostic verification helper for inspecting UI flow when no physical card is tapped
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
                    text = "Developer Diagnostic Preview (No Hardware Required)",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Generate a sample read-only ISO-DEP bus card observation or test error handling.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = onRecordDemoScan,
                        modifier = Modifier.testTag("record_demo_scan_button")
                    ) {
                        Text("Inspect sample card")
                    }
                    TextButton(
                        onClick = onSimulateError,
                        modifier = Modifier.testTag("simulate_scan_error_button")
                    ) {
                        Text("Simulate tag loss")
                    }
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

@Composable
private fun RestrainedNfcPulseIndicator(
    isScanning: Boolean,
    isError: Boolean
) {
    val transition = rememberInfiniteTransition(label = "nfc_scan_pulse")
    val pulseScale by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = if (isScanning) 1.06f else 0.98f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val containerColor = if (isError) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val iconTint = if (isError) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(144.dp)
            .padding(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(124.dp)
                .scale(pulseScale)
                .background(
                    color = containerColor.copy(alpha = 0.55f),
                    shape = CircleShape
                )
                .border(
                    width = 1.5.dp,
                    color = iconTint.copy(alpha = 0.45f),
                    shape = CircleShape
                )
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(88.dp)
                .background(color = containerColor, shape = CircleShape)
        ) {
            Icon(
                imageVector = if (isError) Icons.Default.ErrorOutline else Icons.Default.Nfc,
                contentDescription = "NFC Scan Indicator",
                tint = iconTint,
                modifier = Modifier.size(44.dp)
            )
        }
    }
}

@Composable
private fun CardPositioningGuideCard() {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.PhoneAndroid,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = "Where to position the card",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Text(
                text = "1. Place the flat side of the bus card against the back center or upper-middle area of your Samsung phone.",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "2. Hold the card steady for 1–2 seconds. Removing it immediately after the vibration can cause a TagLostException.",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "3. Remove thick metal cases or other contactless cards stacked next to the target card.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ScanScreenPreview() {
    NfcBusInspectorTheme {
        ScanScreen(
            uiState = ScanUiState(
                capabilityReport = DeviceNfcCapabilityReport(
                    availabilityState = NfcAvailabilityState.SUPPORTED_AND_ENABLED,
                    isHardwareSupported = true,
                    isNfcEnabled = true,
                    deviceManufacturer = "Samsung",
                    deviceModel = "SM-S921B",
                    androidReleaseVersion = "14",
                    androidSdkInt = 34,
                    supportsNxpMifareClassicFeature = true,
                    exposedTechnologyClasses = emptyList()
                ),
                phase = ActiveScanPhase.WAITING_FOR_CARD,
                isForegroundReaderModeActive = true
            ),
            onCancelClick = {},
            onScanCompleted = {},
            onRecordDemoScan = {},
            onSimulateError = {},
            onRetryScan = {}
        )
    }
}
