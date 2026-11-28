# NFC Bus Card Inspector

A native Android (Kotlin + Jetpack Compose + Material 3) smart-card inspection, diagnostic reporting, and authorized NDEF test-tag development tool designed for NFC-capable Samsung and Android phones.

---

## Core Capabilities

- **Samsung & Android NFC Capability Detection:**
  - Checks `PackageManager.FEATURE_NFC`, null-safe `NfcAdapter` availability, NFC enabled state, and hardware `com.nxp.mifare` feature support.
  - Reports device manufacturer/model, Android version, and device-exposed `TagTechnology` classes clearly labelled as device capability rather than universal card compatibility.
  - Lifecycle-aware foreground reader mode (`NfcAdapter.enableReaderMode` / `disableReaderMode`) active strictly while on the Scan or Test Tag Lab screen.
- **Read-Only Smart-Card Inspection:**
  - Inspects `Tag.getTechList()`, masks anti-collision UIDs by default (`04:A2:••:••`), flags 4-byte random UIDs (`0x08` prefix), and reads public metadata across `NfcA` (`ATQA`, `SAK`), `NfcB`, `NfcF`, `NfcV`, `IsoDep` (`Historical Bytes`, `Hi-Layer Response`), `MifareClassic` / `MifareUltralight` device API availability, and standard `Ndef` messages.
  - Explicitly distinguishes **Detected Technology**, **Publicly Readable Data**, **Data Requiring Issuer Authorization**, and **Unknown or Unsupported Data**.
  - Never fabricates fare balances, never guesses keys or application identifiers (AIDs), and never sends undocumented APDU or write commands to third-party cards.
- **Technical Diagnostic Reports & Export:**
  - Generates reproducible plain-text and versioned JSON (`schemaVersion = 1`) diagnostic reports validated by `DiagnosticReportValidator`.
  - Supports clipboard copy and Android Sharesheet export with default UID redaction and a guarded opt-in for developer-owned test tags.
- **Authorized Test Tag Lab:**
  - Visually separated laboratory for reading and writing standard NFC Forum NDEF Text (`RTD_TEXT`) and URL (`RTD_URI`) records on blank or developer-owned NDEF test tags (`NTAG213/215/216`).
  - Displays an exact pre-write NDEF record preview, requires explicit confirmation, verifies every write by reading the NDEF message back, and automatically blocks detected `IsoDep` / `NfcB` / `NfcF` / non-NDEF transport cards.

---

## Documentation Index

- [Project Plan & Architecture](docs/PROJECT_PLAN.md)
- [Android & Samsung Device Compatibility Guide](docs/DEVICE_COMPATIBILITY.md)
- [Phase 6 Transport-Operator Integration Boundary](docs/TRANSPORT_OPERATOR_INTEGRATION.md)
- [Physical Samsung & NFC Hardware Test Checklist](docs/HARDWARE_TEST_CHECKLIST.md)
- [v1.0.0 Release Notes & Deployment Guide](docs/RELEASE_NOTES.md)

---

## Build & Test Commands

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"

# Build Debug APK, Release APK, Release AAB, and run all unit & UI test compilations
.\gradlew.bat assembleDebug assembleRelease bundleRelease testDebugUnitTest compileDebugAndroidTestKotlin --console=plain
```

### Build Outputs
- **Debug APK:** `app/build/outputs/apk/debug/app-debug.apk`
- **Release APK (R8-minified):** `app/build/outputs/apk/release/app-release-unsigned.apk`
- **Release App Bundle (AAB):** `app/build/outputs/bundle/release/app-release.aab`
