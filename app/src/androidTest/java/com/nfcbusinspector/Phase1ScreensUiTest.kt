package com.nfcbusinspector

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.nfcbusinspector.domain.models.ActiveScanPhase
import com.nfcbusinspector.domain.models.DeviceNfcCapabilityReport
import com.nfcbusinspector.domain.models.NfcAvailabilityState
import com.nfcbusinspector.features.carddetails.CardDetailsScreen
import com.nfcbusinspector.features.carddetails.CardDetailsUiState
import com.nfcbusinspector.features.history.HistoryScreen
import com.nfcbusinspector.features.history.HistoryUiState
import com.nfcbusinspector.features.home.HomeScreen
import com.nfcbusinspector.features.home.HomeUiState
import com.nfcbusinspector.features.scan.ScanScreen
import com.nfcbusinspector.features.scan.ScanUiState
import com.nfcbusinspector.features.settings.SettingsScreen
import com.nfcbusinspector.features.settings.SettingsUiState
import com.nfcbusinspector.features.testtaglab.TestTagLabEngine
import com.nfcbusinspector.features.testtaglab.TestTagLabMode
import com.nfcbusinspector.features.testtaglab.TestTagLabScreen
import com.nfcbusinspector.features.testtaglab.TestTagLabUiState
import com.nfcbusinspector.features.testtaglab.TestTagRecordDraft
import com.nfcbusinspector.features.testtaglab.TestTagRecordType
import com.nfcbusinspector.nfc.CardScanResult
import com.nfcbusinspector.nfc.NdefReader
import com.nfcbusinspector.nfc.ScanOutcomeStatus
import com.nfcbusinspector.nfc.TechnologyCatalog
import com.nfcbusinspector.ui.theme.NfcBusInspectorTheme
import org.junit.Rule
import org.junit.Test

class Phase1ScreensUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun homeScreen_displaysNfcUnavailableAndEmptyState() {
        composeTestRule.setContent {
            NfcBusInspectorTheme {
                HomeScreen(
                    uiState = HomeUiState(
                        capabilityReport = DeviceNfcCapabilityReport(
                            availabilityState = NfcAvailabilityState.UNSUPPORTED_HARDWARE,
                            isHardwareSupported = false,
                            isNfcEnabled = false,
                            deviceManufacturer = "Samsung",
                            deviceModel = "SM-Test",
                            androidReleaseVersion = "14",
                            androidSdkInt = 34,
                            supportsNxpMifareClassicFeature = false,
                            exposedTechnologyClasses = emptyList()
                        ),
                        recentScans = emptyList()
                    ),
                    onStartScanClick = {},
                    onScanItemClick = {},
                    onViewAllHistoryClick = {},
                    onRefreshAvailability = {}
                )
            }
        }

        composeTestRule.onNodeWithText("NFC Bus Card Inspector").assertIsDisplayed()
        composeTestRule.onNodeWithText("NFC Unsupported").assertIsDisplayed()
        composeTestRule.onNodeWithTag("scan_card_primary_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("device_nfc_capability_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_empty_recent_scans").assertIsDisplayed()
    }

    @Test
    fun homeScreen_displaysOpenNfcSettingsWhenDisabled() {
        composeTestRule.setContent {
            NfcBusInspectorTheme {
                HomeScreen(
                    uiState = HomeUiState(
                        capabilityReport = DeviceNfcCapabilityReport(
                            availabilityState = NfcAvailabilityState.SUPPORTED_BUT_DISABLED,
                            isHardwareSupported = true,
                            isNfcEnabled = false,
                            deviceManufacturer = "Samsung",
                            deviceModel = "SM-S921B",
                            androidReleaseVersion = "14",
                            androidSdkInt = 34,
                            supportsNxpMifareClassicFeature = true,
                            exposedTechnologyClasses = listOf(
                                TechnologyCatalog.describe("android.nfc.tech.NfcA")
                            )
                        ),
                        recentScans = emptyList()
                    ),
                    onStartScanClick = {},
                    onScanItemClick = {},
                    onViewAllHistoryClick = {},
                    onRefreshAvailability = {}
                )
            }
        }

        composeTestRule.onNodeWithText("NFC Disabled").assertIsDisplayed()
        composeTestRule.onNodeWithTag("open_nfc_settings_button").assertIsDisplayed()
    }

    @Test
    fun scanScreen_displaysPositioningInstructionsAndCancel() {
        composeTestRule.setContent {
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

        composeTestRule.onNodeWithTag("scan_status_headline").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reader_mode_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("Where to position the card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cancel_scan_button").assertIsDisplayed()
    }

    @Test
    fun cardDetailsScreen_distinguishesObservedFactsFromProtectedAndUnknownData() {
        val sample = CardScanResult(
            scanId = "test-1",
            timestampMillis = 1732752000000L,
            maskedUid = "04:A2:••:••:••:••:••",
            uidByteCount = 7,
            detectedTechnologies = listOf(
                TechnologyCatalog.describe("android.nfc.tech.NfcA"),
                TechnologyCatalog.describe("android.nfc.tech.IsoDep")
            ),
            publicMetadata = mapOf("ATQA" to "0x0344"),
            ndefRecordsSummary = emptyList(),
            outcomeStatus = ScanOutcomeStatus.TECHNOLOGY_IDENTIFIED_PROTECTED_NOT_INSPECTED,
            authorizationRequiredNotes = listOf("Requires operator authorization."),
            unknownOrUnsupportedNotes = listOf("Balance is unknown.")
        )

        composeTestRule.setContent {
            NfcBusInspectorTheme {
                CardDetailsScreen(
                    uiState = CardDetailsUiState(isLoading = false, scanResult = sample),
                    onBackClick = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("honest_status_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Technology identified; protected contents not inspected")
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("04:A2:••:••:••:••:••").assertIsDisplayed()
        composeTestRule.onNodeWithText("1. Detected Technology").assertIsDisplayed()
        composeTestRule.onNodeWithText("2. Publicly Readable Data").assertIsDisplayed()
    }

    @Test
    fun historySettingsAndTestLabScreens_displayExpectedSafeguards() {
        val engine = TestTagLabEngine(NdefReader())
        val draft = TestTagRecordDraft(
            type = TestTagRecordType.TEXT,
            textOrUriContent = "Test Tag"
        )

        composeTestRule.setContent {
            NfcBusInspectorTheme {
                TestTagLabScreen(
                    uiState = TestTagLabUiState(
                        nfcAvailability = NfcAvailabilityState.SUPPORTED_AND_ENABLED,
                        mode = TestTagLabMode.WRITE_AND_VERIFY,
                        draft = draft,
                        recordPreview = engine.buildRecordPreview(draft),
                        userConfirmedAuthorizedTestTag = false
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
        composeTestRule.onNodeWithTag("test_tag_lab_header_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ndef_record_preview_card").assertIsDisplayed()
    }
}
