package com.nfcbusinspector.domain.models

/**
 * High-level NFC hardware & adapter availability states shown on Home and Scan screens.
 */
enum class NfcAvailabilityState(
    val statusTitle: String,
    val statusDescription: String,
    val canStartScan: Boolean
) {
    SUPPORTED_AND_ENABLED(
        statusTitle = "NFC Ready",
        statusDescription = "Phone NFC hardware is enabled and ready for foreground card inspection.",
        canStartScan = true
    ),
    SUPPORTED_BUT_DISABLED(
        statusTitle = "NFC Disabled",
        statusDescription = "This phone has NFC hardware, but NFC is turned off in Android system settings.",
        canStartScan = false
    ),
    UNSUPPORTED_HARDWARE(
        statusTitle = "NFC Unsupported",
        statusDescription = "This device does not report NFC hardware capability. Use a physical NFC-capable Samsung or Android phone for card inspection.",
        canStartScan = false
    )
}

/**
 * Active scan screen workflow state.
 */
enum class ActiveScanPhase(
    val headline: String,
    val instruction: String
) {
    WAITING_FOR_CARD(
        headline = "Waiting for card…",
        instruction = "Hold the bus card or test tag flat against the back center/upper NFC antenna area of your Samsung phone."
    ),
    CARD_DETECTED(
        headline = "Card detected",
        instruction = "Keep the card steady against the phone while public protocol identifiers are inspected."
    ),
    READING_PUBLIC_DATA(
        headline = "Inspecting public metadata…",
        instruction = "Reading exposed TagTechnology descriptors without modifying the card."
    ),
    COMPLETE(
        headline = "Inspection complete",
        instruction = "Opening technical diagnostic summary."
    ),
    UNSUPPORTED_TECHNOLOGY(
        headline = "Unsupported technology",
        instruction = "The card was detected at the RF field, but this phone does not expose a compatible reader interface for its application layer."
    ),
    NFC_DISABLED(
        headline = "NFC is turned off",
        instruction = "Enable NFC in your phone's settings before scanning a physical card."
    ),
    NFC_UNSUPPORTED(
        headline = "NFC hardware unavailable",
        instruction = "This device does not expose an NFC adapter. Use a physical NFC-capable Samsung phone for live card inspection."
    ),
    SCAN_ERROR(
        headline = "Scan error — card lost",
        instruction = "The card moved out of the NFC field before inspection finished. Hold the card still for 1–2 seconds and try again."
    )
}
