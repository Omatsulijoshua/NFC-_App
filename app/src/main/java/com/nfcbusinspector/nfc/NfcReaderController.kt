package com.nfcbusinspector.nfc

import android.app.Activity
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Bundle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages foreground-only NFC reader mode.
 *
 * Ensures reader mode is enabled only while the Scan screen is in the foreground (RESUMED)
 * and always disabled on PAUSE or disposal so the phone never scans continuously in the background.
 */
interface NfcReaderController {
    val isReaderModeActive: StateFlow<Boolean>
    fun enableForegroundReaderMode(activity: Activity, onTagDiscovered: (Tag) -> Unit): Boolean
    fun disableForegroundReaderMode(activity: Activity)
}

@Singleton
class AndroidNfcReaderController @Inject constructor(
    private val capabilityChecker: NfcCapabilityChecker
) : NfcReaderController {

    private val _isReaderModeActive = MutableStateFlow(false)
    override val isReaderModeActive: StateFlow<Boolean> = _isReaderModeActive.asStateFlow()

    override fun enableForegroundReaderMode(
        activity: Activity,
        onTagDiscovered: (Tag) -> Unit
    ): Boolean {
        val capability = capabilityChecker.inspectDeviceCapabilities()
        if (!capability.isHardwareSupported || !capability.isNfcEnabled) {
            _isReaderModeActive.value = false
            return false
        }

        val adapter = runCatching { NfcAdapter.getDefaultAdapter(activity) }.getOrNull()
        if (adapter == null || !adapter.isEnabled) {
            _isReaderModeActive.value = false
            return false
        }

        val extras = Bundle().apply {
            // Presence check delay prevents premature disconnect during read-only inspection
            putInt(NfcAdapter.EXTRA_READER_PRESENCE_CHECK_DELAY, 250)
        }

        val enabled = runCatching {
            adapter.enableReaderMode(
                activity,
                { tag -> if (tag != null) onTagDiscovered(tag) },
                READER_FLAGS,
                extras
            )
            true
        }.getOrDefault(false)

        _isReaderModeActive.value = enabled
        return enabled
    }

    override fun disableForegroundReaderMode(activity: Activity) {
        val adapter = runCatching { NfcAdapter.getDefaultAdapter(activity) }.getOrNull()
        if (adapter != null) {
            runCatching {
                adapter.disableReaderMode(activity)
            }
        }
        _isReaderModeActive.value = false
    }

    companion object {
        const val READER_FLAGS: Int =
            NfcAdapter.FLAG_READER_NFC_A or
                NfcAdapter.FLAG_READER_NFC_B or
                NfcAdapter.FLAG_READER_NFC_F or
                NfcAdapter.FLAG_READER_NFC_V
    }
}
