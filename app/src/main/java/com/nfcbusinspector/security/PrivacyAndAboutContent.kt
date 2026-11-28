package com.nfcbusinspector.security

/**
 * Authoritative release metadata, privacy policy disclosures, and compatibility limitation
 * notices displayed in the Settings & About screen.
 */
object PrivacyAndAboutContent {

    const val APP_NAME = "NFC Bus Card Inspector"
    const val PACKAGE_ID = "com.nfcbusinspector"
    const val VERSION_NAME = "1.0.0"

    val PRIVACY_POLICY_SECTIONS: List<Pair<String, String>> = listOf(
        "1. Local-Only Scan Storage" to
            "All NFC scan observations, timestamps, and technical diagnostic reports are stored strictly locally " +
            "on your device inside an app-private Room SQLite database and Jetpack DataStore preferences. " +
            "Automatic Android cloud backup is disabled (android:allowBackup=\"false\").",
        "2. Default Identifier Masking" to
            "Card anti-collision identifiers (UIDs) are treated as sensitive data and are automatically masked " +
            "(for example, 04:A2:••:••) before being displayed in the UI, saved to local history, or included " +
            "in diagnostic exports.",
        "3. Controlled Test-Tag Raw UID Opt-In" to
            "Raw UID persistence and export are disabled by default. You may explicitly opt in to store or export " +
            "raw UIDs strictly for your own blank or developer-owned test tags. Never enable raw UID storage when " +
            "inspecting personal or third-party transport cards.",
        "4. Zero Network Uploads or Unrelated Data Collection" to
            "This application does not request the Android INTERNET permission and never uploads scan records, " +
            "analytics, or diagnostics to any server. It does not access contacts, location, SMS, call logs, " +
            "camera, microphone, or personal accounts.",
        "5. User Data Deletion Control" to
            "You can delete individual scan records from the History screen or permanently erase all local scan " +
            "records and reset privacy settings at any time from the Settings screen."
    )

    val COMPATIBILITY_LIMITATIONS_SECTIONS: List<Pair<String, String>> = listOf(
        "Read-Only Transit Card Inspection" to
            "All operations against third-party transport cards are strictly read-only. This app never guesses " +
            "application identifiers (AIDs), never sends undocumented APDU commands, never attempts MIFARE key " +
            "guessing or sector cracking, and never clones or emulates cards.",
        "Protected Transit Data & Fare Balances Require Issuer Authorization" to
            "Detecting a card's RF UID or ISO-DEP / NFC-A / NFC-B / NFC-F technology does not mean the card's " +
            "fare balance is readable. Modern transit systems store balances either on central operator servers " +
            "or inside cryptographically protected card applications that require official transport-operator " +
            "documentation, SDKs, and cryptographic authorization.",
        "Samsung & Android NFC Hardware Differences" to
            "While standard Android NFC APIs (NfcA, NfcB, NfcF, NfcV, IsoDep, Ndef) are supported across NFC-enabled " +
            "Android phones, MIFARE Classic (com.nxp.mifare) and MIFARE Ultralight support is optional on Android " +
            "and differs by Samsung Galaxy model depending on the physical NFC controller chip installed.",
        "Authorized Test Tag Lab Boundaries" to
            "The Test Tag Lab writes standard NFC Forum NDEF Text or URL records only to compatible blank or " +
            "developer-owned NDEF test tags after explicit user confirmation, and automatically blocks detected " +
            "ISO-DEP/proprietary transport cards."
    )
}
