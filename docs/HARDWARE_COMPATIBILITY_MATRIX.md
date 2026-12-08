# Hardware Compatibility Matrix — NFC Tag Workbench

Verification labels:
- **Verified (Hardware Tested):** Physically tested end-to-end on the exact target hardware and OS.
- **Verified (Docs Only — Hardware Pending):** Confirmed in official manufacturer/OS documentation; physical test pending.
- **Unverified (Hardware Pending):** Supported in principle; requires testing on physical device/reader.
- **Unsupported:** Outside hardware capabilities (e.g., 125 kHz LF RFID or contact-only IC readers).

---

## 1. Host Platforms & Readers

| Target Device / Reader | Platform / OS | Connection & API | ISO 14443 / NFC Forum Support | NDEF Read / Write / Clear / Lock | Status |
| --- | --- | --- | --- | --- | --- |
| **Android NFC Smartphones** (e.g., Samsung Galaxy S8 `SM-G950F`, Pixel, modern Android devices) | Android 8.0+ (API 26–36) | Built-in Android `NfcAdapter` foreground reader mode | ISO 14443 Type A & B, ISO 15693 (`NfcV`), FeliCa (`NfcF`), ISO-DEP (`IsoDep`), MIFARE Ultralight/NTAG | Full NDEF Read, Write, Clear, and Lock (where supported by tag) | **Verified (Docs & Build — On-Device Test Pending)** |
| **ACS ACR1552U-M1** (USB-A) / **ACR1552U-MF** (USB-C) | Windows 10 / 11 (x64) | USB 2.0 Full Speed, CCID / Windows PC/SC (`winscard.dll`) | 13.56 MHz: ISO 14443 A/B, ISO 15693, ISO 18092 NFC, FeliCa, NFC Tags Types 1–4, MIFARE | Documented PC/SC contactless read/write on standard tags | **Verified (Docs Only — Hardware Pending)** |
| **ACS ACR1552U** (via USB OTG) | Android (USB Host) | Android USB OTG + Official ACS Android Library | Documented by ACS for Android 3.1+ | Conditional on exact SDK & OTG power testing | **Unverified (Hardware & SDK Pending)** |
| **Contact-Only Smart Card Readers** (e.g., Alcorlink USB Smart Card Reader) | Windows | USB ISO 7816 Contact Slot | None (no 13.56 MHz antenna) | None | **Unsupported** |
| **125 kHz LF RFID Readers / Tags** (e.g., EM4100, HID Prox) | Android / Windows | 125 kHz LF | None (incompatible with 13.56 MHz NFC) | None | **Unsupported** |

---

## 2. Supported NFC Tag Families (Android App)

| Tag Family | Read Public Metadata | Read NDEF | Write NDEF | Clear / Erase NDEF | Lock (Read-Only) | Notes |
| --- | --- | --- | --- | --- | --- | --- |
| **NXP NTAG213 / NTAG215 / NTAG216** (NFC Forum Type 2) | Yes | Yes | Yes | Yes | Yes (`canMakeReadOnly`) | Recommended tags for stickers, business cards, Wi-Fi sharing, and automation. |
| **MIFARE Ultralight / Ultralight C** (NFC Forum Type 2) | Yes | Yes | Yes (if unlocked) | Yes (if unlocked) | Tag-dependent | Memory varies by chip (48–144+ bytes). |
| **NFC Forum Type 4 Tags** (ISO-DEP / DESFire NDEF) | Yes | Yes | Yes (if NDEF writable) | Yes (if NDEF writable) | Tag-dependent | Must expose writable NDEF application. |
| **NFC Forum Type 5 Tags** (ISO 15693 / ICODE SLIX) | Yes | Yes | Yes (if NDEF formatted & writable) | Yes (if writable) | Tag-dependent | Long-range 13.56 MHz tags. |
| **Read-Only / Locked Tags** | Yes | Yes | Blocked (read-only) | Blocked (read-only) | Already locked | App detects read-only state and prevents write/clear attempts. |
| **Proprietary / Encrypted Smart Cards** (e.g., bank EMV, access badges, proprietary cards) | Basic detection & public metadata only | Only if public NDEF exists | Blocked unless standard writable NDEF | Blocked unless standard writable NDEF | Blocked | App never cracks keys, dumps protected sectors, or clones cards. |

---

## 3. Hardware Test Ledger

| Hardware Test | Status |
| --- | --- |
| Install & launch debug APK / release AAB on physical Android NFC device (API 26–36) | **Pending** |
| Read NDEF Text, URL, Wi-Fi, Phone, Email, vCard on physical NTAG215 tag | **Pending** |
| Write NDEF message & verify automatic read-back on physical NTAG215 tag | **Pending** |
| Clear / Erase writable NTAG tag & verify empty state | **Pending** |
| Permanent Lock test on sacrificial test tag (verify double confirmation & read-only enforcement) | **Pending** |
| Windows PC/SC enumeration with physical ACS ACR1552U | **Pending** |
