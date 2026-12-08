# Security, Safety, and Google Play Policy Boundaries

This document defines the mandatory technical, privacy, and Google Play Store compliance boundaries for **NFC Tag Workbench**.

---

## 1. Authorized General-Purpose NFC Capabilities

1. **Read NFC Tags:** Foreground-only NFC reading of public tag metadata (technology classes, masked UID, ATQA/SAK, memory capacity, writable/locked flags) and standard NDEF records (Text, URL, Wi-Fi, Phone, Email, vCard, MIME, External).
2. **Write Standard NDEF Records:** Writing standard NFC Forum NDEF messages to writable or blank NDEF-formatable tags with exact byte-size preview, capacity checks, overwrite confirmation, and automatic read-back verification.
3. **Clear / Erase Writable NDEF Tags:** Clearing standard NDEF records on writable tags by writing an empty NDEF message (or formatting a blank `NdefFormatable` tag as empty NDEF), gated behind an explicit confirmation warning.
4. **Lock Writable Tags (Make Read-Only):** Optional permanent read-only lock (`Ndef.makeReadOnly()`) gated behind a double confirmation warning (checkbox + confirmation dialog).

---

## 2. Prohibited Capabilities (Hard Security & Play Store Boundary)

The app **must never** implement:
- Card cloning, UID rewriting ("magic card" writes), or unauthorized card emulation.
- Key guessing, default-key dictionary sweeps, brute-force authentication, or cryptanalysis (Darkside/Nested/Hardnested).
- Unauthorized sector/block dumping or raw memory editing of protected/proprietary smart cards (banking, payment, ID, or access-control cards).
- Undocumented APDU fuzzing or authentication bypass.
- Covert background NFC scanning when the app is not in the foreground.

---

## 3. Privacy & Google Play Data Safety Posture

- **Local-Only NFC Processing:** All NFC tag scans, NDEF parsing, and SQLite history stay strictly on-device. NFC tag contents never leave the device unless the user explicitly exports/shares a report via the Android Share Sheet.
- **Advertising & Consent (Google AdMob + UMP):** Network permissions (`INTERNET`, `ACCESS_NETWORK_STATE`) and `com.google.android.gms.permission.AD_ID` are used strictly by Google AdMob to display banner ads and handle regional UMP consent. Debug builds use Google's official test ad unit ID.
- **UID Masking by Default:** Tag UIDs are masked by default (`C2:A6:••:••`) in UI, local history, logs, and exported JSON/text reports. Raw UIDs are excluded from exported diagnostic reports by default.
- **No Sensitive Credential Persistence:** When a user writes a Wi-Fi NDEF record to their own physical NFC tag, the Wi-Fi passphrase is encoded directly to the tag and **redacted/excluded** from local scan history and exported reports.
- **No PII or Secret Fields in Schema:** Both Android and Windows validators reject forbidden metadata keys (passwords, secrets, private keys, payment keys, cardholder PII, fabricated balances).
- **Full Local Deletion:** Users can delete individual history records or wipe all local history in Settings.
