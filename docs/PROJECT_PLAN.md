# NFC Tag Workbench — Project Plan

## 1. Product Overview

**Product Name:** NFC Tag Workbench  
**Platforms:**
- **Android (Primary — Google Play Store Release):** General-purpose NFC Tag Reader, Writer, Eraser (Clear), Permanent Locker, and Diagnostic Inspector built with Kotlin, Jetpack Compose, and Material 3 (`minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`).
- **Windows (Companion Desktop Suite):** C# / .NET diagnostic suite for external USB PC/SC NFC readers (such as ACS ACR1552U) sharing the exact same versioned JSON diagnostic contract (`nfc_tag_diagnostic` v`1.0.0`).

**Core Capabilities:**
1. **Read NFC Tags:** Foreground NFC detection displaying public metadata (tech classes, masked UID, UID byte length, ATQA/SAK, memory size, writable/locked state) and decoded NDEF records (Text, URL, Wi-Fi, Phone, Email, vCard, MIME, External).
2. **Write NDEF Records:** Compose single or multi-record NDEF messages (Text, URL, Wi-Fi, Phone, Email, Contact/vCard) with live byte-size preview, capacity check, overwrite confirmation, and automatic read-back verification.
3. **Clear / Erase Tags:** Safely clear NDEF content on writable or NDEF-formatable NFC tags by writing an empty NDEF message with explicit destructive confirmation and verification.
4. **Lock Tags (Permanent Read-Only):** Optional `makeReadOnly()` lock flow guarded by double confirmation warnings.
5. **Local History & Export:** Offline SQLite scan/operation history with JSON (`nfc_tag_diagnostic` v`1.0.0`) and plain-text export, local delete controls, and zero network permissions.

---

## 2. Environment Baseline

- **Windows Host:** Windows 11 (`10.0.26300.0` x64), `.NET SDK 9.0.319` (`Microsoft.WindowsDesktop.App 9.0.21`), WPF templates available.
- **Android Toolchain:** Android SDK at `%LOCALAPPDATA%\Android\Sdk` (`android-33` through `android-36.1`, build-tools `34.0.0`–`37.0.0`), Android Studio JBR OpenJDK `21.0.10`, Gradle Wrapper `8.14.3`, AGP `8.9.1`, Kotlin `2.1.10`.
- **Hardware Status:** No physical USB NFC reader or ADB Android device attached to the build machine during development; physical device and tag verification remain listed in the hardware test ledger.

---

## 3. Repository Layout

```text
NFC CARD READER 2.0/
├── docs/
│   ├── PROJECT_PLAN.md
│   ├── HARDWARE_COMPATIBILITY_MATRIX.md
│   ├── PROCUREMENT_CHECKLIST.md
│   ├── SECURITY_AND_AUTHORIZATION_BOUNDARIES.md
│   └── PLAY_STORE_RELEASE_GUIDE.md
├── shared-contracts/
│   └── diagnostic-schema/
│       ├── diagnostic-report.schema.json
│       ├── README.md
│       └── fixtures/
├── android/
│   ├── core-diagnostic/          (Shared schema, validator, UID masker + JUnit 5 tests)
│   └── app/                      (Play Store Jetpack Compose NFC Tag Workbench app)
└── windows/
    ├── NfcWorkbench.sln
    ├── src/NfcWorkbench.Core/    (Shared schema, validator, UID masker)
    └── tests/NfcWorkbench.Core.Tests/
```
