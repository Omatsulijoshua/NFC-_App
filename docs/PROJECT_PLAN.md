# NFC Bus Card Inspector — Project Plan & Architecture

## 1. Phase 0 Baseline Repository & Environment Audit

| Attribute | Baseline Status | Notes |
| :--- | :--- | :--- |
| **Project State** | Greenfield (New Project) | Workspace initially contained only `prompt.md`. No existing Android source files, Gradle scripts, or manifest existed to overwrite. |
| **Host OS** | Windows | PowerShell environment. |
| **Java / JDK** | OpenJDK 21.0.10 (64-bit) | Located at `C:\Program Files\Android\Android Studio\jbr`. |
| **Android SDK** | Installed | Located at `C:\Users\Joshua\AppData\Local\Android\Sdk`. |
| **Installed SDK Platforms** | `android-33`, `android-34`, `android-35`, `android-36`, `android-36.1` | API 35 (Android 15) selected as `compileSdk` and `targetSdk`. |
| **Installed Build Tools** | `34.0.0`, `35.0.0`, `36.0.0`, `36.1.0`, `37.0.0` | Ready for AGP 8.7.x builds. |
| **Connected ADB Devices** | None currently attached | Hardware NFC tests will require attaching a physical NFC-capable Samsung phone. |

---

## 2. Target Technology Stack & Build Configuration (Phase 1+)

- **Application Name:** NFC Bus Card Inspector
- **Namespace / Application ID:** `com.nfcbusinspector`
- **Language:** Kotlin `2.0.21` (with KSP `2.0.21-1.0.28` for Room & Hilt code generation)
- **Gradle & AGP:** Gradle `8.11.1`, Android Gradle Plugin `8.7.3`
- **SDK Levels:**
  - `minSdk = 26` (Android 8.0 Oreo): Supports `NfcAdapter.enableReaderMode` (API 19+), `java.time` APIs (API 26+), modern Android Keystore hardware-backed features, and covers virtually all active Samsung Galaxy NFC devices in circulation.
  - `targetSdk = 35` / `compileSdk = 35` (Android 15): Meets modern Android security, foreground lifecycle, and Sharesheet behavior standards.
- **UI Framework:** Jetpack Compose (BOM `2024.10.01`) + Material 3 + Navigation Compose (`2.8.3`) + Lifecycle Runtime Compose (`2.8.7`).
- **Dependency Injection:** Hilt (`2.52`) for clean separation between UI, ViewModels, repositories, and Android NFC framework services.
- **Local Persistence:**
  - **Room (`2.6.1`):** Stores local scan history and structured diagnostic reports (with masked UIDs by default).
  - **Jetpack DataStore Preferences (`1.1.1`):** Stores user privacy preferences, including the explicit opt-in toggle for holding/exporting raw UIDs on developer-owned test tags.
- **Serialization:** `kotlinx-serialization-json` (`1.7.3`) for versioned, reproducible JSON diagnostic report exports.
- **Testing:**
  - **Unit Tests (`test`):** JUnit 4, `kotlinx-coroutines-test`, Turbine, Robolectric.
  - **Instrumented Tests (`androidTest`):** AndroidX Test (`junit`, `runner`), Compose UI Test (`ui-test-junit4`).

---

## 3. Clean Architecture & Module Structure

The application enforces strict separation between Android NFC hardware APIs, domain policies (such as identifier masking and transit card write protection), local persistence, and Jetpack Compose UI screens:

```text
app/src/main/java/com/nfcbusinspector/
  data/
    local/
      db/               # Room database, DAOs, and entity definitions
      preferences/      # DataStore preferences for privacy & raw UID opt-in
    models/             # Serializable DTOs and versioned JSON export models
    repositories/       # ScanHistoryRepository, PreferencesRepository
  domain/
    models/             # Domain models (DeviceNfcCapability, ScanHistoryItem, DiagnosticReport)
    usecases/           # FormatDiagnosticReportUseCase, ValidateTestTagWriteUseCase
  nfc/
    NfcCapabilityChecker.kt     # Checks PackageManager.FEATURE_NFC, NfcAdapter status, device info
    NfcReaderController.kt      # Lifecycle-aware foreground enableReaderMode / disableReaderMode
    TagTechnologyInspector.kt   # Safe read-only TagTechnology inspection with finally-block close()
    NdefReader.kt               # Standard NDEF record inspection and authorized Test Tag Lab writer
    CardScanResult.kt           # Typed scan state and observation model
    TransportOperatorIntegration.kt # Phase 6 stub interface for future authorized operator SDKs
  features/
    home/               # HomeScreen & HomeViewModel
    scan/               # ScanScreen & ScanViewModel (foreground reader mode host)
    carddetails/        # CardDetailsScreen & CardDetailsViewModel
    history/            # HistoryScreen & HistoryViewModel
    diagnostics/        # DiagnosticReportScreen, JSON/text formatter, Android Sharesheet export
    testtaglab/         # TestTagLabScreen & TestTagLabViewModel (authorized NDEF test tags only)
    settings/           # SettingsScreen & SettingsViewModel (privacy controls, data deletion, about)
  security/
    IdentifierMasker.kt     # Deterministic masking (e.g., 04:A2:••:••) and formatting
    SensitiveDataPolicy.kt  # Enforces read-only rules on transit cards and export sanitization
  ui/
    theme/              # Clean light Material 3 theme (green / charcoal / neutral palette)
    navigation/         # Compose NavHost and top-level destinations
docs/
  PROJECT_PLAN.md
  DEVICE_COMPATIBILITY.md
  HARDWARE_TEST_CHECKLIST.md
```

---

## 4. Security, Privacy, and Ethical Guardrails

1. **Strictly Read-Only for Third-Party Cards:** The app never sends undocumented APDUs, never guesses application identifiers (AIDs), never attempts MIFARE Classic key guessing or sector authentication, and never writes to any card suspected or detected to be a transport card.
2. **Privacy-by-Default Identifier Masking:** Card UIDs are masked at the boundary (e.g., `04:A2:••:••`) before reaching standard UI state, Room database storage, logs, or exported reports. Raw UID display/export is disabled by default and requires explicit user opt-in specifically scoped to developer-owned test tags.
3. **Truthful Classification of Observations:** Every scan distinguishes between:
   - **Detected Technology** (e.g., `android.nfc.tech.IsoDep`, `android.nfc.tech.NfcA`)
   - **Publicly Readable Data** (e.g., ATQA, SAK, Historical Bytes, standard NDEF records)
   - **Data Requiring Issuer Authorization** (e.g., encrypted transit application files, stored value/balance, trip logs)
   - **Unknown or Unsupported Data** (e.g., proprietary commands or optional hardware technologies not supported by the phone)
4. **No Misleading Success States:** Detecting only a UID or anti-collision parameters is presented as *"Technology identified; protected contents not inspected"* rather than a green "card read complete" banner, and never fabricates fare balances or account numbers.
5. **Foreground-Only NFC Scanning:** `NfcAdapter.enableReaderMode` is active strictly while the user is actively on the **Scan** or **Test Tag Lab** screen and is immediately disabled on `ON_PAUSE` / screen disposal.

---

## 5. Phased Implementation Roadmap

### Phase 0 — Repository Inspection & Technical Feasibility (Current)
- Audit workspace and local Android build toolchain.
- Author `docs/PROJECT_PLAN.md` and `docs/DEVICE_COMPATIBILITY.md`.
- Confirm zero destructive changes to existing files.

### Phase 1 — App Foundation & User Interface
- Bootstrap the Gradle Android project (`settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, Gradle wrapper).
- Implement the Material 3 theme (clean light green/charcoal/neutral palette) and Jetpack Compose navigation shell.
- Build the 5 core screens (**Home**, **Scan**, **Card Details**, **Scan History**, **Settings**) with accessible touch targets, empty states, and honest status indicators.
- Add unit tests and Compose UI / preview tests.

### Phase 2 — Samsung NFC Capability Detection
- Implement `NfcCapabilityChecker` and `NfcReaderController`.
- Check `PackageManager.FEATURE_NFC` and `NfcAdapter.getDefaultAdapter(context)` null-safety.
- Surface hardware support, NFC enabled/disabled status, shortcut intent to `Settings.ACTION_NFC_SETTINGS`, device manufacturer/model/Android version, and device-level MIFARE support notice.
- Tie foreground `enableReaderMode` / `disableReaderMode` to Compose lifecycle events (`Lifecycle.Event.ON_RESUME` / `ON_PAUSE`).
- Add unit tests for capability state mapping.

### Phase 3 — Read-Only Card Detection & Identification
- Implement `TagTechnologyInspector`, `NdefReader`, `IdentifierMasker`, and `CardScanResult`.
- Extract `Tag.getTechList()`, masked UID (`04:A2:••:••`), `NfcA` (ATQA, SAK), `NfcB` (Application Data, Protocol Info), `NfcF` (System Code, Manufacturer), `NfcV` (DSFID, Response Flags), `IsoDep` (Hi-Layer Response / Historical Bytes, without sending APDUs), and standard `Ndef` messages.
- Safely handle `TagLostException`, `IOException`, and malformed NDEF payloads, ensuring all `TagTechnology` connections close in `finally` blocks.
- Persist scans to Room database via `ScanHistoryRepository`.
- Add unit tests for UID masking, technology classification, and metadata parsing.

### Phase 4 — Diagnostic Report & Export
- Build `DiagnosticReport` generator and **Diagnostics** view on Card Details.
- Include device info, NFC state, timestamp, masked UID, detected technologies, public metadata, NDEF records, read limitations, compatibility assessment enum, and explicit disclaimer regarding fare balances.
- Implement Copy to Clipboard, Android Sharesheet text sharing, and versioned JSON export (`schemaVersion = 1`).
- Implement guarded per-export option to include raw UID only for user-confirmed test tags.
- Add unit tests verifying JSON schema validity and default UID redaction.

### Phase 5 — Authorized Test-Tag Read/Write Laboratory
- Add the visually distinct **Test Tag Lab** screen.
- Explain NDEF vs. proprietary transit applications.
- Implement NDEF Text and URI record creation with pre-write byte/record preview, overwrite warning, explicit user authorization checkbox, write execution, and immediate read-back verification.
- Block writing to tags that lack NDEF support or exhibit transit-card-only profiles (`IsoDep` without NDEF, non-NDEF MIFARE Classic, or read-only tags).

### Phase 6 — Authorized Transport-Operator Integration (Boundary Interface Only)
- Per project rules, because no written transport operator authorization, SDK, or sandbox credentials have been supplied, do **not** implement live transit operator commands.
- Provide the clean, documented `TransportOperatorIntegration` interface and architectural documentation showing how an authorized operator SDK/sandbox would plug in once legal and technical credentials are provided.

### Phase 7 — Security, Privacy, Reliability, and QA
- Audit `AndroidManifest.xml` permissions (only `android.permission.NFC`; no `INTERNET`, location, or contacts permissions).
- Audit logging and crash resilience across rapid taps, tag removal (`TagLostException`), malformed NDEF, and lifecycle transitions.
- Expand unit and instrumented tests.
- Create `docs/HARDWARE_TEST_CHECKLIST.md` for physical Samsung phone and NFC card/tag validation.

### Phase 8 — Release Preparation
- Finalize adaptive app icon, app metadata, privacy policy disclosure screen, and About/Limitations documentation.
- Configure release build type with R8/ProGuard rules and externalized signing configuration (no committed keys).
- Build and verify the release APK/AAB artifact.

---

## 6. Key Technical Risks & Mitigations

| Risk | Impact | Mitigation |
| :--- | :--- | :--- |
| **Samsung NFC Controller Variance** | Some Samsung phones use NXP NFC controllers (supporting `MifareClassic`), while others use Broadcom, ST, or Samsung S.LSI controllers (which do not support `MifareClassic`). | Detect MIFARE class support dynamically at runtime and document controller differences clearly in the UI and diagnostic report. |
| **Random / Single-Size vs. Double-Size UIDs** | Transit cards under ISO 14443-3 Type A often return 4-byte random UIDs (`0x08` prefix) or 7-byte UIDs. | Never treat UID as an account number or stable card serial; display byte length and random-UID indicator when first byte is `0x08`. |
| **Tag Moved Too Quickly (`TagLostException`)** | Users frequently lift the card before all technology descriptors and NDEF payloads finish reading. | Capture zero-I/O bundle metadata (`getTechList()`, `NfcA.getAtqa()`, `NfcA.getSak()`, `Ndef.getCachedNdefMessage()`) first before opening active I/O connections, and report partial observations gracefully if connection drops. |
| **Accidental Overwrite of Non-Test Cards** | A user might tap a transit card while in the Test Tag Lab. | Require explicit confirmation dialog, block non-NDEF `IsoDep`/proprietary cards from the Test Tag Lab writer, and restrict writes strictly to standard `Ndef` / `NdefFormatable` test tags. |

---

## 7. Test Strategy

1. **Automated Unit Tests (`./gradlew testDebugUnitTest`):**
   - `IdentifierMaskerTest`: Verifies 4-byte, 7-byte, 10-byte, empty, and single-byte UIDs mask accurately and never leak full bytes unless explicitly requested in test-tag mode.
   - `NfcCapabilityCheckerTest`: Verifies state mapping for missing NFC hardware, disabled NFC adapter, and enabled NFC adapter.
   - `TagTechnologyInspectorTest`: Verifies classification of `NfcA`, `IsoDep`, `MifareClassic`, `Ndef`, and error handling on `TagLostException` / `IOException`.
   - `DiagnosticReportExporterTest`: Verifies text and versioned JSON export formatting and strict UID redaction by default.
   - `TestTagLabValidatorTest`: Verifies transit-like or read-only tags are rejected by the NDEF writer guard.
2. **Automated Instrumented / Compose Tests (`./gradlew compileDebugAndroidTestKotlin` / connected tests):**
   - Screen rendering and navigation verification across Home, Scan, Card Details, History, Test Tag Lab, and Settings.
   - Empty state and NFC-unavailable banner verification.
3. **Manual Physical Hardware Testing (`docs/HARDWARE_TEST_CHECKLIST.md`):**
   - Step-by-step verification on a physical NFC-capable Samsung Galaxy device with transit cards (read-only inspection) and blank NTAG213/215/216 test tags (NDEF read/write/verify).
