package com.nfcbusinspector.nfc

import android.content.Context
import android.content.pm.PackageManager
import android.nfc.NfcAdapter
import android.os.Build
import com.nfcbusinspector.domain.models.DeviceNfcCapabilityReport
import com.nfcbusinspector.domain.models.NfcAvailabilityState
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Abstraction over Android system queries so capability mapping can be unit-tested
 * deterministically across Samsung and generic Android configurations.
 */
interface NfcEnvironmentProbe {
    fun hasNfcHardwareFeature(): Boolean
    fun hasNxpMifareFeature(): Boolean
    fun isAdapterPresent(): Boolean
    fun isAdapterEnabled(): Boolean
    fun deviceManufacturer(): String
    fun deviceModel(): String
    fun androidReleaseVersion(): String
    fun androidSdkInt(): Int
}

@Singleton
class AndroidNfcEnvironmentProbe @Inject constructor(
    @ApplicationContext private val context: Context
) : NfcEnvironmentProbe {

    override fun hasNfcHardwareFeature(): Boolean {
        return runCatching {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_NFC)
        }.getOrDefault(false)
    }

    override fun hasNxpMifareFeature(): Boolean {
        return runCatching {
            context.packageManager.hasSystemFeature("com.nxp.mifare")
        }.getOrDefault(false)
    }

    override fun isAdapterPresent(): Boolean {
        return obtainAdapterSafely() != null
    }

    override fun isAdapterEnabled(): Boolean {
        return obtainAdapterSafely()?.isEnabled == true
    }

    override fun deviceManufacturer(): String {
        val raw = Build.MANUFACTURER?.trim().orEmpty()
        return raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            .ifBlank { "Unknown Manufacturer" }
    }

    override fun deviceModel(): String {
        return Build.MODEL?.trim().orEmpty().ifBlank { "Unknown Model" }
    }

    override fun androidReleaseVersion(): String {
        return Build.VERSION.RELEASE?.trim().orEmpty().ifBlank { "Unknown" }
    }

    override fun androidSdkInt(): Int = Build.VERSION.SDK_INT

    private fun obtainAdapterSafely(): NfcAdapter? {
        return runCatching { NfcAdapter.getDefaultAdapter(context) }.getOrNull()
    }
}

interface NfcCapabilityChecker {
    fun checkAvailability(): NfcAvailabilityState
    fun inspectDeviceCapabilities(): DeviceNfcCapabilityReport
}

@Singleton
class AndroidNfcCapabilityChecker @Inject constructor(
    private val probe: NfcEnvironmentProbe
) : NfcCapabilityChecker {

    override fun checkAvailability(): NfcAvailabilityState {
        return inspectDeviceCapabilities().availabilityState
    }

    override fun inspectDeviceCapabilities(): DeviceNfcCapabilityReport {
        val hasFeature = probe.hasNfcHardwareFeature()
        val hasAdapter = probe.isAdapterPresent()
        val isHardwareSupported = hasFeature && hasAdapter
        val isEnabled = isHardwareSupported && probe.isAdapterEnabled()

        val availabilityState = when {
            !isHardwareSupported -> NfcAvailabilityState.UNSUPPORTED_HARDWARE
            isEnabled -> NfcAvailabilityState.SUPPORTED_AND_ENABLED
            else -> NfcAvailabilityState.SUPPORTED_BUT_DISABLED
        }

        val hasMifareClassic = isHardwareSupported && probe.hasNxpMifareFeature()

        val exposedTechnologies = if (!isHardwareSupported) {
            emptyList()
        } else {
            buildList {
                add(TechnologyCatalog.describe("android.nfc.tech.NfcA"))
                add(TechnologyCatalog.describe("android.nfc.tech.NfcB"))
                add(TechnologyCatalog.describe("android.nfc.tech.NfcF"))
                add(TechnologyCatalog.describe("android.nfc.tech.NfcV"))
                add(TechnologyCatalog.describe("android.nfc.tech.IsoDep"))
                add(TechnologyCatalog.describe("android.nfc.tech.Ndef"))
                add(TechnologyCatalog.describe("android.nfc.tech.NdefFormatable"))
                add(TechnologyCatalog.describe("android.nfc.tech.MifareUltralight"))
                if (hasMifareClassic) {
                    add(TechnologyCatalog.describe("android.nfc.tech.MifareClassic"))
                }
            }
        }

        return DeviceNfcCapabilityReport(
            availabilityState = availabilityState,
            isHardwareSupported = isHardwareSupported,
            isNfcEnabled = isEnabled,
            deviceManufacturer = probe.deviceManufacturer(),
            deviceModel = probe.deviceModel(),
            androidReleaseVersion = probe.androidReleaseVersion(),
            androidSdkInt = probe.androidSdkInt(),
            supportsNxpMifareClassicFeature = hasMifareClassic,
            exposedTechnologyClasses = exposedTechnologies
        )
    }
}
