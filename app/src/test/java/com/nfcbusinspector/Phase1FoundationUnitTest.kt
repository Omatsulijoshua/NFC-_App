package com.nfcbusinspector

import android.app.Activity
import android.nfc.Tag
import com.google.common.truth.Truth.assertThat
import com.nfcbusinspector.data.local.preferences.InspectorUserPreferences
import com.nfcbusinspector.data.local.preferences.UserPreferencesRepository
import com.nfcbusinspector.data.repositories.ScanHistoryRepository
import com.nfcbusinspector.domain.models.ActiveScanPhase
import com.nfcbusinspector.domain.models.DeviceNfcCapabilityReport
import com.nfcbusinspector.domain.models.NfcAvailabilityState
import com.nfcbusinspector.features.history.HistoryViewModel
import com.nfcbusinspector.features.home.HomeViewModel
import com.nfcbusinspector.features.scan.ScanViewModel
import com.nfcbusinspector.features.settings.SettingsViewModel
import com.nfcbusinspector.nfc.CardScanResult
import com.nfcbusinspector.nfc.NdefReadOutcome
import com.nfcbusinspector.nfc.NdefReader
import com.nfcbusinspector.nfc.NfcCapabilityChecker
import com.nfcbusinspector.nfc.NfcReaderController
import com.nfcbusinspector.nfc.RawTagSnapshot
import com.nfcbusinspector.nfc.ScanOutcomeStatus
import com.nfcbusinspector.nfc.TagTechnologyInspector
import com.nfcbusinspector.nfc.TechnologyCatalog
import com.nfcbusinspector.security.IdentifierMasker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class Phase1FoundationUnitTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `IdentifierMasker masks 4-byte and 7-byte UIDs by default`() {
        val uid4 = byteArrayOf(0x04, 0xA2.toByte(), 0x7F, 0x19)
        assertThat(IdentifierMasker.maskUidBytes(uid4)).isEqualTo("04:A2:••:••")

        val uid7 = byteArrayOf(0x04, 0xA2.toByte(), 0x5C, 0x91.toByte(), 0x33, 0x80.toByte(), 0x12)
        assertThat(IdentifierMasker.maskUidBytes(uid7)).isEqualTo("04:A2:••:••:••:••:••")

        assertThat(IdentifierMasker.maskUidBytes(null)).isEqualTo("Unavailable")
        assertThat(IdentifierMasker.maskUidBytes(byteArrayOf())).isEqualTo("Unavailable")
    }

    @Test
    fun `TechnologyCatalog marks MifareClassic as optional device-specific`() {
        val isoDep = TechnologyCatalog.describe("android.nfc.tech.IsoDep")
        assertThat(isoDep.isOptionalDeviceSpecific).isFalse()
        assertThat(isoDep.shortName).contains("ISO-DEP")

        val mifare = TechnologyCatalog.describe("android.nfc.tech.MifareClassic")
        assertThat(mifare.isOptionalDeviceSpecific).isTrue()
        assertThat(mifare.shortName).contains("MIFARE Classic")
    }

    @Test
    fun `HomeViewModel surfaces NFC availability and empty recent scans`() = runTest {
        val checker = FakeNfcCapabilityChecker(NfcAvailabilityState.UNSUPPORTED_HARDWARE)
        val historyRepo = FakeScanHistoryRepository()
        val viewModel = HomeViewModel(checker, historyRepo)

        val collectJob = backgroundScope.launch(testDispatcher) { viewModel.uiState.collect {} }

        assertThat(viewModel.uiState.value.nfcAvailability)
            .isEqualTo(NfcAvailabilityState.UNSUPPORTED_HARDWARE)
        assertThat(viewModel.uiState.value.recentScans).isEmpty()

        checker.state = NfcAvailabilityState.SUPPORTED_AND_ENABLED
        viewModel.refreshNfcAvailability()
        assertThat(viewModel.uiState.value.nfcAvailability)
            .isEqualTo(NfcAvailabilityState.SUPPORTED_AND_ENABLED)

        collectJob.cancel()
    }

    @Test
    fun `ScanViewModel records read-only tag observation with masked UID and honest status`() = runTest {
        val checker = FakeNfcCapabilityChecker(NfcAvailabilityState.SUPPORTED_AND_ENABLED)
        val readerController = FakeNfcReaderController()
        val inspector = TagTechnologyInspector(NdefReader())
        val historyRepo = FakeScanHistoryRepository()
        val prefsRepo = FakeUserPreferencesRepository()
        val viewModel = ScanViewModel(checker, readerController, inspector, historyRepo, prefsRepo)

        assertThat(viewModel.uiState.value.phase).isEqualTo(ActiveScanPhase.WAITING_FOR_CARD)

        val snapshot = RawTagSnapshot(
            uidBytes = byteArrayOf(0x04, 0xA2.toByte(), 0x5C, 0x91.toByte(), 0x33, 0x80.toByte(), 0x12),
            techList = listOf("android.nfc.tech.NfcA", "android.nfc.tech.IsoDep"),
            nfcAAtqa = byteArrayOf(0x03, 0x44),
            nfcASak = 0x20,
            ndefOutcome = NdefReadOutcome(isNdefPresent = false)
        )
        viewModel.processTagSnapshot(snapshot)
        assertThat(viewModel.uiState.value.phase).isEqualTo(ActiveScanPhase.COMPLETE)
        val completedId = viewModel.uiState.value.completedScanId
        assertThat(completedId).isNotNull()

        val saved = historyRepo.getScanById(completedId!!)
        assertThat(saved).isNotNull()
        assertThat(saved!!.maskedUid).isEqualTo("04:A2:••:••:••:••:••")
        assertThat(saved.rawUidInMemoryOnly).isNull()
        assertThat(saved.outcomeStatus)
            .isEqualTo(ScanOutcomeStatus.TECHNOLOGY_IDENTIFIED_PROTECTED_NOT_INSPECTED)
    }

    @Test
    fun `HistoryViewModel supports deleting individual scan and clearing history`() = runTest {
        val historyRepo = FakeScanHistoryRepository()
        val checker = FakeNfcCapabilityChecker(NfcAvailabilityState.SUPPORTED_AND_ENABLED)
        val readerController = FakeNfcReaderController()
        val inspector = TagTechnologyInspector(NdefReader())
        val prefsRepo = FakeUserPreferencesRepository()
        val scanViewModel = ScanViewModel(checker, readerController, inspector, historyRepo, prefsRepo)
        val historyViewModel = HistoryViewModel(historyRepo)

        val collectJob = backgroundScope.launch(testDispatcher) { historyViewModel.uiState.collect {} }

        val snapshot = RawTagSnapshot(
            uidBytes = byteArrayOf(0x04, 0xA2.toByte(), 0x5C, 0x91.toByte(), 0x33, 0x80.toByte(), 0x12),
            techList = listOf("android.nfc.tech.NfcA", "android.nfc.tech.IsoDep")
        )
        scanViewModel.processTagSnapshot(snapshot)
        val firstId = scanViewModel.uiState.value.completedScanId!!
        scanViewModel.resetToWaiting()
        scanViewModel.processTagSnapshot(snapshot)

        assertThat(historyViewModel.uiState.value.scans).hasSize(2)

        historyViewModel.deleteScan(firstId)
        assertThat(historyViewModel.uiState.value.scans).hasSize(1)

        historyViewModel.clearAllHistory()
        assertThat(historyViewModel.uiState.value.scans).isEmpty()

        collectJob.cancel()
    }

    @Test
    fun `SettingsViewModel defaults raw test-card UID storage to disabled`() = runTest {
        val prefsRepo = FakeUserPreferencesRepository()
        val historyRepo = FakeScanHistoryRepository()
        val viewModel = SettingsViewModel(prefsRepo, historyRepo)

        val collectJob = backgroundScope.launch(testDispatcher) { viewModel.uiState.collect {} }

        assertThat(viewModel.uiState.value.allowRawTestTagUidStorage).isFalse()

        viewModel.setAllowRawTestTagUidStorage(true)
        assertThat(viewModel.uiState.value.allowRawTestTagUidStorage).isTrue()

        viewModel.clearAllLocalData()
        assertThat(viewModel.uiState.value.allowRawTestTagUidStorage).isFalse()
        assertThat(historyRepo.observeAllScans().first()).isEmpty()

        collectJob.cancel()
    }
}

internal class FakeNfcCapabilityChecker(
    var state: NfcAvailabilityState
) : NfcCapabilityChecker {
    override fun checkAvailability(): NfcAvailabilityState = state

    override fun inspectDeviceCapabilities(): DeviceNfcCapabilityReport {
        val isSupported = state != NfcAvailabilityState.UNSUPPORTED_HARDWARE
        val isEnabled = state == NfcAvailabilityState.SUPPORTED_AND_ENABLED
        return DeviceNfcCapabilityReport(
            availabilityState = state,
            isHardwareSupported = isSupported,
            isNfcEnabled = isEnabled,
            deviceManufacturer = "Samsung",
            deviceModel = "SM-S921B",
            androidReleaseVersion = "14",
            androidSdkInt = 34,
            supportsNxpMifareClassicFeature = isSupported,
            exposedTechnologyClasses = if (isSupported) {
                listOf(
                    TechnologyCatalog.describe("android.nfc.tech.NfcA"),
                    TechnologyCatalog.describe("android.nfc.tech.IsoDep")
                )
            } else {
                emptyList()
            }
        )
    }
}

internal class FakeNfcReaderController : NfcReaderController {
    private val _active = MutableStateFlow(false)
    override val isReaderModeActive: StateFlow<Boolean> = _active.asStateFlow()
    var enableCalls = 0
    var disableCalls = 0

    override fun enableForegroundReaderMode(
        activity: Activity,
        onTagDiscovered: (Tag) -> Unit
    ): Boolean {
        enableCalls++
        _active.value = true
        return true
    }

    override fun disableForegroundReaderMode(activity: Activity) {
        disableCalls++
        _active.value = false
    }
}

internal class FakeScanHistoryRepository : ScanHistoryRepository {
    private val items = MutableStateFlow<List<CardScanResult>>(emptyList())

    override fun observeAllScans(): Flow<List<CardScanResult>> = items

    override fun observeRecentScans(limit: Int): Flow<List<CardScanResult>> =
        items.map { it.take(limit) }

    override suspend fun getScanById(scanId: String): CardScanResult? =
        items.value.find { it.scanId == scanId }

    override suspend fun saveScan(result: CardScanResult, persistRawUidForTestTag: Boolean) {
        val sanitized = if (persistRawUidForTestTag) result else result.copy(rawUidInMemoryOnly = null)
        items.value = listOf(sanitized) + items.value.filterNot { it.scanId == result.scanId }
    }

    override suspend fun deleteScan(scanId: String) {
        items.value = items.value.filterNot { it.scanId == scanId }
    }

    override suspend fun clearAllScans() {
        items.value = emptyList()
    }
}

internal class FakeUserPreferencesRepository : UserPreferencesRepository {
    private val state = MutableStateFlow(InspectorUserPreferences(allowRawTestTagUidStorage = false))
    override val preferencesFlow: Flow<InspectorUserPreferences> = state

    override suspend fun setAllowRawTestTagUidStorage(enabled: Boolean) {
        state.value = state.value.copy(allowRawTestTagUidStorage = enabled)
    }
}
