package com.nfcbusinspector.domain.models

import com.nfcbusinspector.nfc.DetectedTechnologyInfo

/**
 * Detailed device-level NFC capability report.
 * Contains only non-personal device model/OS and NFC hardware capability facts.
 */
data class DeviceNfcCapabilityReport(
    val availabilityState: NfcAvailabilityState,
    val isHardwareSupported: Boolean,
    val isNfcEnabled: Boolean,
    val deviceManufacturer: String,
    val deviceModel: String,
    val androidReleaseVersion: String,
    val androidSdkInt: Int,
    val supportsNxpMifareClassicFeature: Boolean,
    val exposedTechnologyClasses: List<DetectedTechnologyInfo>,
    val capabilityDisclaimer: String =
        "Listed classes represent Android TagTechnology APIs exposed by this phone's hardware. " +
            "Device capability is not proof of compatibility with every transit card or encrypted application."
) {
    val hardwareStatusLabel: String
        get() = if (isHardwareSupported) "Supported" else "Unsupported"

    val enabledStatusLabel: String
        get() = if (isNfcEnabled) "Yes" else "No"

    val formattedDeviceSummary: String
        get() = "$deviceManufacturer $deviceModel (Android $androidReleaseVersion, API $androidSdkInt)"
}
