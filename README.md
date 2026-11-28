# NFC Bus Card Inspector

**NFC Bus Card Inspector** is a native Android application built with **Kotlin**, **Jetpack Compose (Material 3)**, **Hilt**, **Room**, and **Jetpack DataStore** that turns an NFC-capable Samsung or Android smartphone into a **read-only bus smart-card inspection, diagnostic reporting, and authorized NDEF test-tag development tool**.

---

## Table of Contents

1. [Project Purpose & Ethical Scope](#1-project-purpose--ethical-scope)
2. [Key Features](#2-key-features)
3. [Why RF Detection Does Not Equal Readable Fare Balances](#3-why-rf-detection-does-not-equal-readable-fare-balances)
4. [Samsung & Android NFC Hardware Compatibility](#4-samsung--android-nfc-hardware-compatibility)
5. [Application Screens & User Flows](#5-application-screens--user-flows)
6. [Clean Architecture & Package Structure](#6-clean-architecture--package-structure)
7. [Versioned JSON Diagnostic Schema (`schemaVersion = 1`)](#7-versioned-json-diagnostic-schema-schemaversion--1)
8. [Security & Privacy Guardrails](#8-security--privacy-guardrails)
9. [Technology Stack](#9-technology-stack)
10. [Building, Testing, and Installing](#10-building-testing-and-installing)
11. [Documentation Index](#11-documentation-index)

---

## 1. Project Purpose & Ethical Scope

When building or integrating transit smart-card systems on Android, developers need a reliable way to inspect what a phone's physical NFC controller can observe when a bus card or test tag is tapped:
- Which RF framing and transport protocols are exposed (`NfcA`, `NfcB`, `NfcF`, `NfcV`, `IsoDep`, `Ndef`, `NdefFormatable`, or optional vendor classes like `MifareClassic` and `MifareUltralight`)?
- What public handshake parameters (`ATQA`, `SAK`, `Historical Bytes`, `Hi-Layer Response`, `System Code`, `DSFID`) are reported during anti-collision?
- Does the card use a fixed 4-byte/7-byte UID or a privacy-preserving 4-byte random anti-collision UID (`0x08` prefix)?
- Does the phone's physical NFC controller chip expose optional NXP MIFARE Classic support (`com.nxp.mifare`)?

### Strict Read-Only & Anti-Abuse Policy
This application is **strictly an inspection, diagnostic, and authorized test-tag development tool**:
- It **never** attempts to bypass fares, forge or alter balances, clone cards, rewrite UIDs, crack sectors, guess cryptographic keys, or replay transactions.
- It **never** sends undocumented APDU commands or guesses application identifiers (`AID`s) against third-party transit cards.
- It **never** fabricates a card balance or claims that an RF UID is a rider's transit account number.
- Its **Authorized Test Tag Lab** writes standard NFC Forum NDEF Text/URL records **only** to blank or developer-owned NDEF test tags (such as `NTAG213`, `NTAG215`, or `NTAG216`) after explicit user confirmation, and **automatically blocks** any card exposing `IsoDep` (ISO 14443-4), `NfcB`, `NfcF`, or non-NDEF MIFARE profiles.

---

## 2. Key Features

### A. Samsung & Android NFC Capability Detection
- Safely checks `PackageManager.FEATURE_NFC`, obtains `NfcAdapter.getDefaultAdapter(context)` with null-protection, and detects whether NFC is currently enabled.
- Inspects `PackageManager.hasSystemFeature("com.nxp.mifare")` to report whether the specific Samsung Galaxy model's NFC controller supports optional MIFARE Classic hardware commands.
- Displays device manufacturer, model, Android release, API level, and device-exposed `TagTechnology` classes clearly labelled as **device capability** rather than proof of compatibility with every card.
- Provides a one-tap shortcut to Android system NFC settings (`Settings.ACTION_NFC_SETTINGS`) whenever NFC is turned off, automatically refreshing state on `ON_RESUME`.

### B. Lifecycle-Bound Foreground Reader Mode
- Uses `NfcAdapter.enableReaderMode` (`FLAG_READER_NFC_A | FLAG_READER_NFC_B | FLAG_READER_NFC_F | FLAG_READER_NFC_V`) strictly while the **Scan** or **Test Lab** screen is in the foreground (`Lifecycle.Event.ON_RESUME`).
- Always calls `NfcAdapter.disableReaderMode` on `Lifecycle.Event.ON_PAUSE` and screen disposal (`onDispose`) so the phone never polls NFC continuously in the background.

### C. Read-Only Card Identification & Honest Status Classification
- Extracts public per-technology metadata on a background coroutine (`Dispatchers.IO`) while guaranteeing all `TagTechnology` connections are closed inside `finally` blocks:
  - **NFC-A (`ISO/IEC 14443-3A`):** `ATQA` (Answer To Request Type A) and `SAK` (Select Acknowledge) with ISO/IEC 14443-4 compliance bit decoding.
  - **NFC-B (`ISO/IEC 14443-3B`):** `Application Data` and `Protocol Info`.
  - **NFC-F (`JIS X 6319-4 / FeliCa`):** `System Code` and `Manufacturer (PMm)`.
  - **NFC-V (`ISO/IEC 15693`):** `DSFID` and `Response Flags`.
  - **ISO-DEP (`ISO/IEC 14443-4`):** `Historical Bytes` (Type A) and `Hi-Layer Response` (Type B) without sending APDUs.
  - **NDEF (`NFC Forum Data`):** Tag Forum type (`Type 1/2/3/4`), byte capacity, read/write access mode, and decoded NDEF records (`TNF_WELL_KNOWN` Text and URI with all 36 NFC Forum URI prefixes, `TNF_MIME_MEDIA`, `TNF_ABSOLUTE_URI`, `TNF_EXTERNAL_TYPE`, and `TNF_EMPTY`).
- Clearly separates every scan into 4 distinct sections:
  1. **Detected Technology**
  2. **Publicly Readable Data**
  3. **Data Requiring Issuer Authorization**
  4. **Unknown or Unsupported Data**
- Never shows a misleading green "successful read" banner when only a UID/RF technology was detected; instead displays an informational slate status: **`"Technology identified; protected contents not inspected"`**.

### D. Technical Diagnostic Reports & Versioned JSON Export
- Generates a deterministic, reproducible `DiagnosticReport` for every scan containing device info, NFC state, UTC timestamp, masked UID, detected technologies, public metadata, NDEF records, read limitations, compatibility assessments, and a mandatory fare-balance disclaimer.
- Evaluates standardized compatibility statements:
  - `"Basic NFC detection succeeded"`
  - `"NDEF data readable"`
  - `"ISO-DEP detected; application protocol not identified"`
  - `"MIFARE API exposed by this phone"`
  - `"Unsupported or unknown"`
- Supports **Copy Text**, **Share Report** (via Android Sharesheet), **Copy JSON**, **Export JSON**, and on-screen Text/JSON preview toggles.
- Validates every export via `DiagnosticReportValidator` to ensure schema validity (`schemaVersion = 1`) and confirm that raw UIDs are redacted by default.

### E. Authorized Test Tag Lab (NDEF Read / Write / Verify)
- Visually separated from bus-card inspection (`AUTHORIZED TEST TAG LAB — Blank & Developer-Owned NDEF Tags Only`).
- Explains the technical difference between public NFC Forum NDEF records and cryptographically protected transport-card applications.
- Generates an **Exact Pre-Write NDEF Record Preview** (TNF, RTD type code, formatted record string, message byte size, and raw payload hex preview) before writing.
- Requires an explicit user confirmation checkbox and confirmation dialog before arming a write.
- Immediately **reads back** the NDEF message from the tag after writing to verify that the stored payload matches the expected record (`Write & Read-Back Verification Succeeded`).

---

## 3. Why RF Detection Does Not Equal Readable Fare Balances

When a bus card is tapped against an Android phone, the NFC controller almost always detects an anti-collision identifier (`Tag.getId()`, commonly called the UID). However:

1. **Server-Authoritative (Account-Based) Transit Systems:** Many modern bus networks do not store money balances on the card at all. The card holds a signed cryptographic token, while the rider's actual fare balance resides on the transit operator's central backend servers.
2. **Cryptographically Protected On-Card Applications (`IsoDep` / DESFire / Calypso / CIPURSE):** Cards that store fare products on-card protect their files behind mutual AES/3DES/PKI authentication using keys stored inside Hardware Security Modules (HSMs) or Secure Access Modules (SAMs). Without official operator documentation and authorized keys, an Android app can observe that `IsoDep` is present, but cannot read protected files.
3. **Random Anti-Collision UIDs (`0x08` Prefix):** Privacy-preserving transit cards generate a new random 4-byte UID (`08:XX:XX:XX`) on every tap during ISO 14443-3A anti-collision. **NFC Bus Card Inspector** automatically detects and flags 4-byte `0x08`-prefixed UIDs so developers do not mistake them for fixed card serial numbers.

---

## 4. Samsung & Android NFC Hardware Compatibility

| Android Class | Underlying Standard | Support on Android / Samsung | Typical Use Cases |
| :--- | :--- | :--- | :--- |
| `android.nfc.tech.NfcA` | ISO/IEC 14443-3 Type A | **Mandatory** | Anti-collision layer for DESFire, Plus, Ultralight, NTAG, MIFARE |
| `android.nfc.tech.NfcB` | ISO/IEC 14443-3 Type B | **Mandatory** | Calypso transit cards, CEPAS, contactless bank/e-ID cards |
| `android.nfc.tech.NfcF` | JIS X 6319-4 (FeliCa) | **Mandatory** | Sony FeliCa transit cards (Suica, PASMO, ICOCA, Octopus) |
| `android.nfc.tech.NfcV` | ISO/IEC 15693 (Vicinity) | **Mandatory** | Long-range access, library, and event passes |
| `android.nfc.tech.IsoDep` | ISO/IEC 14443-4 (APDU) | **Mandatory** | Modern transit cards (DESFire EV1/EV2/EV3, Calypso, CIPURSE, EMV) |
| `android.nfc.tech.Ndef` | NFC Forum NDEF | **Mandatory** | Smart posters, developer test tags (`NTAG213/215/216`) |
| `android.nfc.tech.MifareUltralight` | NXP MIFARE Ultralight | **Optional** (device-dependent) | Limited-use paper transit tickets and NTAG family |
| `android.nfc.tech.MifareClassic` | NXP MIFARE Classic (Crypto1) | **Optional** (chipset-dependent) | Legacy closed-loop transit and campus cards |

> **Why `MifareClassic` differs across Samsung Galaxy models:** MIFARE Classic uses NXP's proprietary Crypto1 stream cipher rather than standard ISO/IEC 14443-4 (`IsoDep`) commands. Samsung sources NFC controllers from multiple vendors (NXP, Broadcom, STMicroelectronics, Samsung S.LSI) across different Galaxy generations and regions. Only phones with an NXP-compatible NFC controller report `com.nxp.mifare` and expose `android.nfc.tech.MifareClassic`.

---

## 5. Application Screens & User Flows

1. **Inspect (Home Screen):**
   - Live NFC availability banner (`NFC Ready`, `NFC Disabled` with one-tap Android NFC Settings launcher, or `NFC Unsupported`).
   - Primary **"Scan a card"** call to action.
   - **Device & NFC Capability Summary** card showing manufacturer/model, Android version, `com.nxp.mifare` hardware status, and device-exposed `TagTechnology` chips.
   - Recent scans list with masked UIDs and honest status badges.
2. **Scan Screen:**
   - Restrained pulsing NFC scan indicator and **Foreground Reader Mode: Active / Inactive** badge.
   - Card positioning guide for Samsung rear NFC antennas and **Cancel scan** button.
   - Built-in **Developer Diagnostic Preview** helper for verifying the full inspection and error-handling flow without physical hardware.
3. **Card Inspection Details Screen:**
   - Honest status banner (`"Technology identified; protected contents not inspected"` or `"Technology identified & public NDEF records read"`).
   - Masked UID (`04:A2:••:••`), UID byte length, random-UID indicator, and timestamp.
   - 4 structured observation cards (**1. Detected Technology**, **2. Publicly Readable Data**, **3. Data Requiring Issuer Authorization**, **4. Unknown or Unsupported Data**).
   - **5. Technical Diagnostic Report & Export** card with compatibility badges, guarded test-tag raw UID opt-in, Text/JSON preview toggles, clipboard copy, and Android Sharesheet export.
4. **Scan History Screen:**
   - Local Room-backed list of previous inspections with individual scan deletion and a confirmed **Clear all** action.
5. **Authorized Test Tag Lab Screen:**
   - Dedicated tab for reading NDEF test tags and writing/verifying simple NDEF Text or URL records on developer-owned test tags with automatic transit-card blocking.
6. **Settings, Privacy & About Screen:**
   - App version and package identity card (`v1.0.0 • com.nfcbusinspector`).
   - Raw test-tag UID storage toggle (**disabled by default** with warning) and full local data deletion button.
   - Complete **Privacy Policy** and **About & Compatibility Limitations** disclosures.

---

## 6. Clean Architecture & Package Structure

```text
app/src/main/java/com/nfcbusinspector/
├── MainActivity.kt
├── NfcBusInspectorApp.kt
├── data/
│   ├── local/
│   │   ├── db/
│   │   │   ├── AppDatabase.kt
│   │   │   ├── ScanRecordDao.kt
│   │   │   └── ScanRecordEntity.kt
│   │   └── preferences/
│   │       └── UserPreferencesRepository.kt
│   └── repositories/
│       └── ScanHistoryRepository.kt
├── di/
│   └── AppModule.kt
├── domain/
│   └── models/
│       ├── DeviceNfcCapabilityReport.kt
│       └── NfcScanStates.kt
├── features/
│   ├── carddetails/
│   │   ├── CardDetailsScreen.kt
│   │   └── CardDetailsViewModel.kt
│   ├── diagnostics/
│   │   ├── DiagnosticExportActions.kt
│   │   ├── DiagnosticReportGenerator.kt
│   │   └── DiagnosticReportValidator.kt
│   ├── history/
│   │   ├── HistoryScreen.kt
│   │   └── HistoryViewModel.kt
│   ├── home/
│   │   ├── HomeScreen.kt
│   │   └── HomeViewModel.kt
│   ├── scan/
│   │   ├── ScanScreen.kt
│   │   └── ScanViewModel.kt
│   ├── settings/
│   │   ├── SettingsScreen.kt
│   │   └── SettingsViewModel.kt
│   └── testtaglab/
│       ├── TestTagLabEngine.kt
│       ├── TestTagLabScreen.kt
│       └── TestTagLabViewModel.kt
├── nfc/
│   ├── CardScanResult.kt
│   ├── NdefReader.kt
│   ├── NfcCapabilityChecker.kt
│   ├── NfcReaderController.kt
│   ├── TagTechnologyInspector.kt
│   ├── TechnologyCatalog.kt
│   └── TransportOperatorIntegration.kt
├── security/
│   ├── IdentifierMasker.kt
│   ├── PrivacyAndAboutContent.kt
│   └── SensitiveDataPolicy.kt
└── ui/
    ├── navigation/
    │   └── AppNavigation.kt
    ├── theme/
    │   ├── Color.kt
    │   ├── Theme.kt
    │   └── Type.kt
    └── util/
        ├── DateTimeFormatterUtil.kt
        └── NfcSettingsLauncher.kt
```

---

## 7. Versioned JSON Diagnostic Schema (`schemaVersion = 1`)

Exported JSON reports follow a validated, deterministic schema where `rawUidForOwnedTestTag` is `null` by default:

```json
{
  "schemaVersion": 1,
  "reportType": "nfc_bus_card_inspector_diagnostic",
  "scanId": "scan-diag-001",
  "scanDateTimeUtc": "2026-11-28 00:00:00 UTC",
  "scanTimestampMillis": 1732752000000,
  "device": {
    "manufacturer": "Samsung",
    "model": "SM-S921B",
    "androidVersion": "14",
    "androidSdkInt": 34,
    "nfcHardwareSupported": true,
    "nfcEnabledState": "Enabled"
  },
  "identifier": {
    "maskedUid": "04:A2:••:••:••:••:••",
    "rawUidIncluded": false,
    "rawUidForOwnedTestTag": null,
    "uidByteCount": 7,
    "isLikelyRandomUid": false
  },
  "technologyClasses": [
    "android.nfc.tech.NfcA",
    "android.nfc.tech.IsoDep"
  ],
  "publicMetadata": {
    "NFC-A ATQA": "0x0344",
    "NFC-A SAK": "0x20 (ISO/IEC 14443-4 (ISO-DEP) compliant transport)",
    "ISO-DEP Historical Bytes": "0x80318065",
    "NDEF Support": "Not present (Card does not expose public NDEF records)"
  },
  "ndefRecords": [],
  "compatibilityAssessment": [
    "Basic NFC detection succeeded",
    "ISO-DEP detected; application protocol not identified"
  ],
  "readLimitations": [
    "ISO-DEP detected: No APDU commands or application identifiers (AIDs) were guessed or sent. Inspecting transit applications (such as DESFire, Calypso, CIPURSE, or EMV files) requires documented operator credentials.",
    "Fare balance, trip history, account identifiers, and protected application sectors require official transport-operator cryptographic authorization and specification. This app operates strictly read-only and does not inspect or guess protected contents."
  ],
  "warning": "WARNING: This report does not establish the card's fare balance, account status, authenticity, or ability to top up. Protected transit applications require official operator authorization."
}
```

---

## 8. Security & Privacy Guardrails

- **Minimal Permissions:** `AndroidManifest.xml` declares **only** `android.permission.NFC` (verified by unit test). It requests zero `INTERNET`, location, contacts, SMS, or call-log permissions.
- **No Cloud Backup Leakage:** `<application android:allowBackup="false">` prevents Android from backing up local SQLite or DataStore files to cloud storage.
- **Default Identifier Masking:** `IdentifierMasker` masks UIDs (`04:A2:••:••`) before they enter standard UI state, Room persistence, or exported reports.
- **Log & Crash Redaction:** `SensitiveDataPolicy.sanitizeForLoggingOrCrashReport` automatically masks any multi-byte colon-separated hex sequence (`XX:XX:••:••`) and no APDU payloads or secrets are logged.
- **Fail-Closed Operator Boundary (Phase 6):** `TransportOperatorIntegration` defaults to `UnconfiguredTransportOperatorIntegration`, blocking any balance inquiry or sandbox top-up call with `BlockedMissingOperatorAuthorization` until a transport operator provides written authorization, official SDK/specifications, and sandbox credentials.

---

## 9. Technology Stack

- **Language:** Kotlin `2.0.21` (with KSP `2.0.21-1.0.28`)
- **Build System:** Gradle `8.9`, Android Gradle Plugin `8.5.2`
- **SDK Levels:** `minSdk = 26` (Android 8.0), `targetSdk = 35`, `compileSdk = 35` (Android 15)
- **UI:** Jetpack Compose (`2024.09.00` BOM), Material 3, Navigation Compose (`2.8.0`), Lifecycle Runtime Compose (`2.8.6`)
- **Dependency Injection:** Dagger Hilt (`2.52`)
- **Persistence:** Room (`2.6.1`) + Jetpack DataStore Preferences (`1.1.3`)
- **Async & State:** Kotlin Coroutines (`1.8.1`), `ViewModel`, `StateFlow`
- **Testing:** JUnit 4, Google Truth (`1.4.4`), `kotlinx-coroutines-test`, Compose UI Test (`ui-test-junit4`)

---

## 10. Building, Testing, and Installing

### A. Prerequisites
- JDK 17 or 21 (e.g., Android Studio bundled JBR at `C:\Program Files\Android\Android Studio\jbr`)
- Android SDK with API 35 (`platforms;android-35`) installed

### B. Run Full Build & Test Suite
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"

.\gradlew.bat assembleDebug assembleRelease bundleRelease testDebugUnitTest compileDebugAndroidTestKotlin --console=plain
```

### C. Generated Artifacts
- **Debug APK:** `app/build/outputs/apk/debug/app-debug.apk`
- **Release APK (R8-minified & resource-shrunk):** `app/build/outputs/apk/release/app-release-unsigned.apk`
- **Release Android App Bundle (AAB):** `app/build/outputs/bundle/release/app-release.aab`

### D. Install on a Connected Samsung Phone
```powershell
adb devices -l
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## 11. Documentation Index

- [Project Plan & Architecture (`docs/PROJECT_PLAN.md`)](docs/PROJECT_PLAN.md)
- [Android & Samsung NFC Device Compatibility Guide (`docs/DEVICE_COMPATIBILITY.md`)](docs/DEVICE_COMPATIBILITY.md)
- [Phase 6 Transport-Operator Integration Boundary (`docs/TRANSPORT_OPERATOR_INTEGRATION.md`)](docs/TRANSPORT_OPERATOR_INTEGRATION.md)
- [Physical Samsung & NFC Hardware Test Checklist (`docs/HARDWARE_TEST_CHECKLIST.md`)](docs/HARDWARE_TEST_CHECKLIST.md)
- [v1.0.0 Release Notes & Signing Guide (`docs/RELEASE_NOTES.md`)](docs/RELEASE_NOTES.md)
