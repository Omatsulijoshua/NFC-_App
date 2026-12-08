# Google Play Console Store Listing Copy — NFC Tag Workbench

Use the verified copy below when configuring Google Play Console.

---

## App Identity
- **App Name (<= 30 chars):** `NFC Tag Workbench` (17 chars)
- **Package ID (`applicationId`):** `com.omatsulijoshua.nfctagworkbench`
- **Category:** `Tools`
- **Default Language:** `English (United States)`
- **Free / Paid:** Free (contains banner ads via Google AdMob)

---

## Short Description (<= 80 chars)
```text
Read, write, clear, and lock NFC cards & tags with NDEF diagnostics.
```
*(68 characters)*

---

## Full Description (<= 4000 chars)
```text
NFC Tag Workbench is a clean utility for reading, writing, clearing, and permanently locking compatible 13.56 MHz NFC cards and tags.

KEY FEATURES
• Read Compatible NFC Cards & Tags: Inspect public metadata (masked UID, UID byte length, tech classes, ATQA, SAK, capacity, writable/read-only state) and decode NDEF records (Text, URL, Wi-Fi, Phone, Email, vCard, MIME, External) with quick Copy and Open actions.
• Write NDEF Records: Compose single or multi-record messages (Text, URL, Wi-Fi, Phone, Email, vCard) with live byte-size preview, capacity checks, overwrite confirmation, and automatic byte-for-byte read-back verification.
• Clear / Erase Tags: Safely erase standard NDEF records on writable NFC tags with confirmation safeguards.
• Lock Tags (Read-Only): Permanently lock writable NDEF tags with hardware protection and double confirmation.
• Local History & Export: Store operation history privately on-device and export JSON or readable text via Share Sheet.

PRIVACY & PERMISSIONS
• NFC tag contents, scan history, and Wi-Fi passphrases written to tags never leave your device unless you tap Export / Share.
• Tag UIDs are masked by default; Wi-Fi passphrases are redacted from history and exports.
• Banner ads are served via Google AdMob with regional consent support (UMP).

SUPPORTED MEDIA
• Supported: Standard 13.56 MHz NFC Forum NDEF tags/cards (NTAG213/215/216, MIFARE Ultralight, Type 1-5 NDEF) and public metadata on ISO 14443-A/B, ISO 15693, and FeliCa.
• Not supported: 125 kHz LF RFID, encrypted sector cracking, UID rewriting, or card cloning.
```

---

## Play Console Declaration Answers (With AdMob)

| Section | Recommended Value |
| --- | --- |
| **Privacy Policy URL** | `https://nfc-tag-workbench-privacy.netlify.app/privacy-policy.html` |
| **Ads** | **Yes, my app contains ads** |
| **Advertising ID** | **Yes** (`Advertising or marketing`, `Analytics`, `Fraud prevention, security, and compliance`) |
| **Data Safety** | **Yes** — Google Mobile Ads SDK collects/shares **Device or other IDs (Advertising ID)**, **Approximate location** (IP-derived), **App activity (App interactions)**, and **App info and performance (Diagnostics/Crash logs)** for Advertising/Marketing, Analytics, and Fraud prevention; encrypted in transit. |
| **App Access** | All functionality available without special access / login |
| **Content Rating (IARC)** | `All Other App Types` (`Everyone` / `3+`) |
| **Target Audience** | `13-15`, `16-17`, `18 and over` |
| **Trader Status** | `No, my trader status does not apply to this app` |

---

## Release Notes (`v1.0.0`)
```text
Initial release of NFC Tag Workbench:
• Read public NFC card/tag metadata and decode NDEF records (Text, URL, Wi-Fi, Phone, Email, vCard)
• Write single or multi-record NDEF messages with byte-size preview and read-back verification
• Clear / erase writable NDEF tags with confirmation safeguards
• Permanently lock writable NDEF tags (make read-only) with double confirmation
• Local scan history with JSON & plain-text export and AdMob banner integration
```
