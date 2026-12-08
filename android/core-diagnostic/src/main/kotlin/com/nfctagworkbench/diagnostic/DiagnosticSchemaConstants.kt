package com.nfctagworkbench.diagnostic

object DiagnosticSchemaConstants {
    const val CURRENT_SCHEMA_VERSION = "1.0.0"
    const val REPORT_TYPE = "nfc_tag_diagnostic"

    val ALLOWED_PLATFORMS = setOf("android", "windows")
    val ALLOWED_READER_SOURCES = setOf(
        "android_builtin_nfc",
        "windows_pcsc",
        "android_external_usb",
        "mock"
    )
    val ALLOWED_CONNECTION_MODES = setOf(
        "builtin",
        "usb_pcsc",
        "usb_otg",
        "bluetooth",
        "simulated",
        "none"
    )
    val ALLOWED_PCSC_STATUSES = setOf("running", "stopped", "unavailable", "not_applicable")
    val ALLOWED_SCAN_MODES = setOf("foreground_reader_mode", "pcsc_session", "simulated", "unavailable")
    val ALLOWED_NDEF_STATUSES = setOf(
        "readable",
        "empty",
        "ndef_formatable_no_public_ndef",
        "not_supported",
        "not_attempted",
        "error"
    )
    val ALLOWED_NOTICE_SEVERITIES = setOf("info", "warning", "error")
    val ALLOWED_COMPATIBILITY_STATUSES = setOf(
        "detected_public_metadata_only",
        "ndef_readable",
        "blank_test_tag_candidate",
        "read_only_locked",
        "unsupported_or_no_card",
        "error"
    )
    val ALLOWED_AUTHORIZATION_MODES = setOf(
        "read_only_inspection",
        "ndef_write_verified",
        "ndef_erase_verified",
        "ndef_lock_verified"
    )

    val FORBIDDEN_METADATA_TOKENS = listOf(
        "balance",
        "credit",
        "expiry",
        "owner",
        "cardholder",
        "phone",
        "address",
        "keya",
        "keyb",
        "sectorkey",
        "samkey",
        "privatekey",
        "secret",
        "password",
        "credential",
        "paystack",
        "pin"
    )
}
