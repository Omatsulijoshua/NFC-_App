package com.nfcbusinspector

import android.app.Activity
import com.google.common.truth.Truth.assertThat
import com.nfcbusinspector.domain.models.ActiveScanPhase
import com.nfcbusinspector.domain.models.NfcAvailabilityState
import com.nfcbusinspector.features.scan.ScanViewModel
import com.nfcbusinspector.nfc.AndroidNfcCapabilityChecker
import com.nfcbusinspector.nfc.NdefReader
import com.nfcbusinspector.nfc.NfcEnvironmentProbe
import com.nfcbusinspector.nfc.TagTechnologyInspector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class Phase2NfcCapabilityUnitTest {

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
    fun `capability checker maps missing FEATURE_NFC to UNSUPPORTED_HARDWARE`() {
        val probe = ConfigurableNfcEnvironmentProbe(
            hasNfcFeature = false,
            adapterPresent = false,
            adapterEnabled = false,
            hasNxpMifare = false
        )
        val checker = AndroidNfcCapabilityChecker(probe)

        val report = checker.inspectDeviceCapabilities()
        assertThat(report.availabilityState).isEqualTo(NfcAvailabilityState.UNSUPPORTED_HARDWARE)
        assertThat(report.isHardwareSupported).isFalse()
        assertThat(report.isNfcEnabled).isFalse()
        assertThat(report.hardwareStatusLabel).isEqualTo("Unsupported")
        assertThat(report.enabledStatusLabel).isEqualTo("No")
        assertThat(report.exposedTechnologyClasses).isEmpty()
    }

    @Test
    fun `capability checker handles null NfcAdapter safely even if FEATURE_NFC is true`() {
        val probe = ConfigurableNfcEnvironmentProbe(
            hasNfcFeature = true,
            adapterPresent = false,
            adapterEnabled = false,
            hasNxpMifare = true
        )
        val checker = AndroidNfcCapabilityChecker(probe)

        val report = checker.inspectDeviceCapabilities()
        assertThat(report.availabilityState).isEqualTo(NfcAvailabilityState.UNSUPPORTED_HARDWARE)
        assertThat(report.isHardwareSupported).isFalse()
        assertThat(report.isNfcEnabled).isFalse()
        assertThat(report.exposedTechnologyClasses).isEmpty()
    }

    @Test
    fun `capability checker maps disabled NFC adapter to SUPPORTED_BUT_DISABLED`() {
        val probe = ConfigurableNfcEnvironmentProbe(
            hasNfcFeature = true,
            adapterPresent = true,
            adapterEnabled = false,
            hasNxpMifare = false
        )
        val checker = AndroidNfcCapabilityChecker(probe)

        val report = checker.inspectDeviceCapabilities()
        assertThat(report.availabilityState).isEqualTo(NfcAvailabilityState.SUPPORTED_BUT_DISABLED)
        assertThat(report.isHardwareSupported).isTrue()
        assertThat(report.isNfcEnabled).isFalse()
        assertThat(report.hardwareStatusLabel).isEqualTo("Supported")
        assertThat(report.enabledStatusLabel).isEqualTo("No")
        assertThat(report.exposedTechnologyClasses).isNotEmpty()
    }

    @Test
    fun `capability checker distinguishes Samsung model with vs without optional MifareClassic`() {
        val nonNxpSamsungProbe = ConfigurableNfcEnvironmentProbe(
            hasNfcFeature = true,
            adapterPresent = true,
            adapterEnabled = true,
            hasNxpMifare = false,
            manufacturer = "Samsung",
            model = "SM-A546B"
        )
        val nonNxpReport = AndroidNfcCapabilityChecker(nonNxpSamsungProbe).inspectDeviceCapabilities()
        assertThat(nonNxpReport.availabilityState).isEqualTo(NfcAvailabilityState.SUPPORTED_AND_ENABLED)
        assertThat(nonNxpReport.supportsNxpMifareClassicFeature).isFalse()
        assertThat(nonNxpReport.exposedTechnologyClasses.map { it.qualifiedName })
            .doesNotContain("android.nfc.tech.MifareClassic")
        assertThat(nonNxpReport.exposedTechnologyClasses.map { it.qualifiedName })
            .containsAtLeast(
                "android.nfc.tech.NfcA",
                "android.nfc.tech.NfcB",
                "android.nfc.tech.NfcF",
                "android.nfc.tech.NfcV",
                "android.nfc.tech.IsoDep",
                "android.nfc.tech.Ndef"
            )

        val nxpSamsungProbe = ConfigurableNfcEnvironmentProbe(
            hasNfcFeature = true,
            adapterPresent = true,
            adapterEnabled = true,
            hasNxpMifare = true,
            manufacturer = "Samsung",
            model = "SM-S928B"
        )
        val nxpReport = AndroidNfcCapabilityChecker(nxpSamsungProbe).inspectDeviceCapabilities()
        assertThat(nxpReport.supportsNxpMifareClassicFeature).isTrue()
        assertThat(nxpReport.exposedTechnologyClasses.map { it.qualifiedName })
            .contains("android.nfc.tech.MifareClassic")
        assertThat(nxpReport.formattedDeviceSummary).isEqualTo("Samsung SM-S928B (Android 14, API 34)")
    }

    @Test
    fun `ScanViewModel starts reader mode on resume and stops reader mode on pause`() = runTest {
        val checker = FakeNfcCapabilityChecker(NfcAvailabilityState.SUPPORTED_AND_ENABLED)
        val readerController = FakeNfcReaderController()
        val inspector = TagTechnologyInspector(NdefReader())
        val historyRepo = FakeScanHistoryRepository()
        val prefsRepo = FakeUserPreferencesRepository()
        val viewModel = ScanViewModel(checker, readerController, inspector, historyRepo, prefsRepo)
        val dummyActivity = Activity()

        assertThat(viewModel.uiState.value.isForegroundReaderModeActive).isFalse()

        viewModel.onScreenResumed(dummyActivity)
        assertThat(viewModel.uiState.value.isForegroundReaderModeActive).isTrue()
        assertThat(readerController.enableCalls).isEqualTo(1)

        viewModel.onScreenPausedOrDisposed(dummyActivity)
        assertThat(viewModel.uiState.value.isForegroundReaderModeActive).isFalse()
        assertThat(readerController.disableCalls).isEqualTo(1)
    }

    @Test
    fun `ScanViewModel does not enable reader mode when NFC is disabled and transitions when enabled`() = runTest {
        val checker = FakeNfcCapabilityChecker(NfcAvailabilityState.SUPPORTED_BUT_DISABLED)
        val readerController = FakeNfcReaderController()
        val inspector = TagTechnologyInspector(NdefReader())
        val historyRepo = FakeScanHistoryRepository()
        val prefsRepo = FakeUserPreferencesRepository()
        val viewModel = ScanViewModel(checker, readerController, inspector, historyRepo, prefsRepo)
        val dummyActivity = Activity()

        viewModel.onScreenResumed(dummyActivity)
        assertThat(viewModel.uiState.value.phase).isEqualTo(ActiveScanPhase.NFC_DISABLED)
        assertThat(viewModel.uiState.value.isForegroundReaderModeActive).isFalse()
        assertThat(readerController.enableCalls).isEqualTo(0)

        // User turns on NFC in Android Settings and returns to the Scan screen
        checker.state = NfcAvailabilityState.SUPPORTED_AND_ENABLED
        viewModel.onScreenResumed(dummyActivity)
        assertThat(viewModel.uiState.value.phase).isEqualTo(ActiveScanPhase.WAITING_FOR_CARD)
        assertThat(viewModel.uiState.value.isForegroundReaderModeActive).isTrue()
        assertThat(readerController.enableCalls).isEqualTo(1)
    }
}

private class ConfigurableNfcEnvironmentProbe(
    val hasNfcFeature: Boolean,
    val adapterPresent: Boolean,
    val adapterEnabled: Boolean,
    val hasNxpMifare: Boolean,
    val manufacturer: String = "Samsung",
    val model: String = "SM-S921B",
    val release: String = "14",
    val sdkInt: Int = 34
) : NfcEnvironmentProbe {
    override fun hasNfcHardwareFeature(): Boolean = hasNfcFeature
    override fun hasNxpMifareFeature(): Boolean = hasNxpMifare
    override fun isAdapterPresent(): Boolean = adapterPresent
    override fun isAdapterEnabled(): Boolean = adapterEnabled
    override fun deviceManufacturer(): String = manufacturer
    override fun deviceModel(): String = model
    override fun androidReleaseVersion(): String = release
    override fun androidSdkInt(): Int = sdkInt
}
