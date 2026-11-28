# NFC Bus Card Inspector — v1.0.0 Release Notes & Deployment Guide

## 1. Release Identity
- **Application Name:** NFC Bus Card Inspector
- **Package ID (`applicationId`):** `com.nfcbusinspector`
- **Version:** `1.0.0` (`versionCode = 1`)
- **Minimum SDK:** API 26 (Android 8.0 Oreo)
- **Target / Compile SDK:** API 35 (Android 15)

---

## 2. Summary of Supported Functionality (v1.0.0)

1. **Samsung & Android NFC Capability Detection:**
   - Detects `PackageManager.FEATURE_NFC`, `NfcAdapter` presence/enabled state, and hardware `com.nxp.mifare` feature availability.
   - Displays device manufacturer, model, Android version, and device-exposed `TagTechnology` classes clearly labelled as device capability rather than universal card compatibility.
   - Provides a direct route to Android system NFC settings when NFC is disabled.
   - Manages foreground-only `NfcAdapter.enableReaderMode` strictly bound to the active scan screen lifecycle (`ON_RESUME` / `ON_PAUSE`).
2. **Read-Only Bus Smart-Card Inspection:**
   - Observes exposed RF technology classes (`NfcA`, `NfcB`, `NfcF`, `NfcV`, `IsoDep`, `Ndef`, `NdefFormatable`, and device-exposed `MifareClassic` / `MifareUltralight`).
   - Masks card UIDs by default (`04:A2:••:••`) across all screens, database records, and reports, and flags 4-byte random anti-collision UIDs (`0x08` prefix).
   - Captures public protocol metadata (`ATQA`, `SAK`, `Application Data`, `Protocol Info`, `System Code`, `PMm`, `DSFID`, `Historical Bytes`, `Hi-Layer Response`, and public NDEF records).
   - Distinguishes **Detected Technology**, **Publicly Readable Data**, **Data Requiring Issuer Authorization**, and **Unknown or Unsupported Data**, displaying *"Technology identified; protected contents not inspected"* for non-NDEF transit cards rather than a misleading green success state.
3. **Technical Diagnostic Report & Versioned JSON Export:**
   - Generates reproducible plain-text and versioned JSON (`schemaVersion = 1`) diagnostic reports with standardized compatibility assessments and a mandatory fare-balance disclaimer.
   - Validates exports via `DiagnosticReportValidator` and supports clipboard copying and sharing via the Android Sharesheet.
4. **Authorized Test Tag Lab (Blank & Developer-Owned NDEF Tags Only):**
   - Visually separated laboratory for reading and writing standard NFC Forum NDEF Text (`RTD_TEXT`) and URL (`RTD_URI`) records on compatible test tags (`NTAG213/215/216`).
   - Displays an exact pre-write NDEF record and hex payload preview, warns of NDEF overwrite, requires explicit user confirmation, verifies every write by reading the NDEF message back, and automatically blocks detected `IsoDep` / `NfcB` / `NfcF` / non-NDEF transport cards.
5. **Privacy & Local Storage Controls:**
   - Operates 100% locally with only `android.permission.NFC` (zero network, location, or contacts permissions; `android:allowBackup="false"`).
   - Includes individual scan deletion, full local history clearing, and complete local data reset in Settings.

---

## 3. Known Limitations & Important Boundaries

- **Device Hardware Variance:** Android and Samsung Galaxy models do not expose every 13.56 MHz smart-card protocol. Specifically, `MifareClassic` support is optional on Android and requires an NXP-compatible NFC controller in the phone (`com.nxp.mifare`).
- **Protected Transit Data Requires Issuer Authorization:** Detecting an RF UID or `IsoDep` interface does not allow reading a bus card's fare balance, trip history, or encrypted files. Transit balances may be stored server-side or protected by mutual cryptographic authentication.
- **No Unauthorized Writes or Top-Ups:** The app never guesses keys, never sends undocumented APDU commands, never clones cards, and leaves Phase 6 (`TransportOperatorIntegration`) unconfigured (`NotConfigured`) until a transport operator provides written authorization, official SDK/specifications, and sandbox credentials.

---

## 4. Secure Release Signing & Build Instructions

Signing keys are **never** committed to the repository (`.gitignore` excludes `*.jks`, `*.keystore`, and `keystore.properties`).

### A. Building Unsigned Release Artifacts (CI / Verification)
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat assembleRelease bundleRelease
```
- Release APK output: `app/build/outputs/apk/release/app-release-unsigned.apk`
- Release AAB output: `app/build/outputs/bundle/release/app-release.aab`

### B. Building Signed Release Artifacts
Provide signing credentials via environment variables (or an untracked root `keystore.properties` file):
```powershell
$env:NFC_INSPECTOR_KEYSTORE_PATH = "C:\secure\path\release-keystore.jks"
$env:NFC_INSPECTOR_KEYSTORE_PASSWORD = "<keystore-password>"
$env:NFC_INSPECTOR_KEY_ALIAS = "nfc_inspector_release"
$env:NFC_INSPECTOR_KEY_PASSWORD = "<key-password>"
.\gradlew.bat assembleRelease bundleRelease
```

---

## 5. Target Samsung Device Installation & Play Store Preparation Procedure

1. **Install on Target Samsung Phone via ADB:**
   - Connect the NFC-capable Samsung Galaxy phone with **USB Debugging** enabled.
   - Verify connection: `adb devices -l`
   - Install build: `adb install -r app/build/outputs/apk/debug/app-debug.apk` (or signed `app-release.apk`).
2. **Execute Physical Hardware Checklist:**
   - Complete all 7 verification suites in [docs/HARDWARE_TEST_CHECKLIST.md](file:///c:/Users/Joshua/Desktop/NFC%20app/docs/HARDWARE_TEST_CHECKLIST.md) using at least one transit card and several developer-owned NDEF test tags.
3. **Capture Play Store Screenshots (Only After Real Device Testing):**
   - Capture screenshots directly from the tested Samsung device showing:
     1. **Home Screen** with actual Samsung model capability summary (`NFC Ready`).
     2. **Scan Screen** with foreground reader mode active and card positioning guide.
     3. **Card Inspection Details** showing masked UID (`XX:XX:••:••`), `"Technology identified; protected contents not inspected"`, and the 4 observation categories.
     4. **Technical Diagnostic Report & Export** preview (`schemaVersion = 1`).
     5. **Authorized Test Tag Lab** showing NDEF pre-write preview and read-back verification.
