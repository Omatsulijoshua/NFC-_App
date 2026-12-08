# NFC Tag Workbench

A general-purpose **NFC Card & Tag Reader, Writer, Eraser (Clear), Permanent Locker, and Diagnostic Inspector** built for Android (Google Play Store ready) alongside a shared versioned diagnostic schema (`nfc_tag_diagnostic` v`1.0.0`) for Windows desktop companion tooling.

Designed for **all compatible 13.56 MHz NFC cards and tags** — including NFC stickers, key fobs, smart business cards, Wi-Fi sharing tags, NTAG213/215/216, MIFARE Ultralight, NFC Forum Type 1–5 tags, ISO 14443 Type A/B, ISO 15693, and FeliCa public metadata.

---

## Key Features (Android — `android/app`)

- **Read Any Compatible NFC Card or Tag:**
  - Foreground-only NFC detection displaying public tag metadata: masked UID (with optional session reveal), UID byte length, supported technologies (`NfcA`, `NfcB`, `NfcV`, `NfcF`, `IsoDep`, `Ndef`, `NdefFormatable`, etc.), ATQA, SAK, memory capacity, and writable/read-only status.
  - Decodes standard NDEF records: **Text, URL / Web Links, Wi-Fi Credentials, Phone Numbers, Email, Contact Cards (vCard), MIME, and External records** with quick Copy and Open actions.
- **Write to Writable NFC Cards & Tags:**
  - Build single or multi-record NDEF messages (**Text, URL, Wi-Fi, Phone, Email, Contact/vCard**) with live byte-size estimation, tag capacity validation, overwrite confirmation, and **automatic byte-for-byte read-back verification**.
- **Clear / Erase Writable NFC Cards & Tags:**
  - Safely erase standard NDEF records on writable NFC cards and tags by writing an empty NDEF message with confirmation safeguards and empty-state verification.
- **Lock Tag (Permanent Read-Only):**
  - Permanently lock writable NDEF tags (`makeReadOnly`) for public signage, posters, or business cards, protected by a **double confirmation warning**.
- **Offline Scan History & Export:**
  - Private on-device SQLite history with operation filters (`Read`, `Write`, `Clear`, `Lock`), optional user tag labels, and one-tap **JSON (`nfc_tag_diagnostic` v`1.0.0`)** or **Readable Text** export via the Android Share Sheet.
- **Privacy-First & Play Store Ready:**
  - **Zero `INTERNET` permission** — 100% offline, zero analytics, zero ads.
  - UIDs masked by default (`C2:A6:••:••`) in UI, history, and exports.
  - Wi-Fi passphrases written to tags are redacted from local logs and exported reports.

---

## Supported & Unsupported Media

- **Supported:** Standard 13.56 MHz NFC Forum NDEF tags & cards (NTAG213/215/216, MIFARE Ultralight, Type 1–5 NDEF), plus public metadata inspection on ISO 14443-A/B, ISO 15693, and FeliCa contactless cards.
- **Not Supported (By Design):** 125 kHz LF RFID tags, encrypted/protected smart card sector cracking, key recovery, UID rewriting, or card cloning.

---

## Repository Structure

```text
├── android/
│   ├── app/                  # Jetpack Compose + Material 3 Play Store Android app
│   └── core-diagnostic/      # Shared Kotlin diagnostic schema, validator, NDEF codec & tests
├── windows/
│   ├── NfcWorkbench.sln      # C# / .NET solution
│   ├── src/NfcWorkbench.Core # Shared C# diagnostic schema, validator & UID masker
│   └── tests/                # xUnit contract & privacy test suite
├── shared-contracts/
│   └── diagnostic-schema/    # Versioned JSON schema (1.0.0) & cross-platform test fixtures
├── play-store-assets/        # 512x512 icon, 1024x500 feature graphic & Play Console copy
├── scripts/                  # Signed Play Store AAB build helper
└── docs/                     # Architecture, compatibility matrix, Privacy Policy & Play Store guide
```

---

## Google Play Store Readiness

- **Application ID:** `com.omatsulijoshua.nfctagworkbench` (`minSdk 26`, `targetSdk 35`)
- **Privacy Policy (GitHub Pages):** Enable GitHub Pages (`main` → `/docs`) for `https://omatsulijoshua.github.io/NFC-_App/privacy-policy.html`
- **Store Graphics & Listing Copy:** Ready in [`play-store-assets/`](play-store-assets/STORE_LISTING_COPY.md)
- **Signed Release Helper:** Copy `android/keystore.properties.example` to `android/keystore.properties` (gitignored) and run `.\scripts\build-playstore-release.ps1`

---

## Build & Test Commands

### Android Unit Tests, Debug APK & Play Store Release AAB
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
Set-Location android
.\gradlew.bat :core-diagnostic:test :app:assembleDebug :app:bundleRelease
```

### Windows Shared Contract Tests
```powershell
dotnet test windows\NfcWorkbench.sln
```

See [docs/PLAY_STORE_RELEASE_GUIDE.md](docs/PLAY_STORE_RELEASE_GUIDE.md) for upload keystore configuration, Play Store Data Safety answers, and `.aab` publishing steps.
