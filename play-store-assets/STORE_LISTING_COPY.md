# Google Play Console Store Listing Copy — NFC Tag Workbench

Use the verified copy below when creating your app in Google Play Console.

---

## App Identity
- **App Name (<= 30 chars):** `NFC Tag Workbench` (17 chars)
- **Package ID (`applicationId`):** `com.omatsulijoshua.nfctagworkbench`
- **Category:** `Tools`
- **Default Language:** `English (United States)`
- **Free / Paid:** Free (no ads, no in-app purchases)

---

## Short Description (<= 80 chars)
```text
Read, write, clear, and lock NFC cards & tags with offline NDEF diagnostics.
```
*(76 characters)*

---

## Full Description (<= 4000 chars)
```text
NFC Tag Workbench is a clean, offline-first utility for reading, writing, clearing, and permanently locking compatible 13.56 MHz NFC cards and tags.

Built for everyday users, makers, IT teams, and developers working with NFC stickers, key fobs, smart business cards, Wi-Fi tags, and contactless cards.

KEY FEATURES

• READ ANY COMPATIBLE NFC CARD OR TAG
  Inspect public tag metadata including masked UID, UID byte length, NFC technologies (NfcA, NfcB, NfcV, NfcF, IsoDep, Ndef, NdefFormatable), ATQA, SAK, capacity, and writable/read-only state. Automatically decode standard NDEF records: Text, URLs, Wi-Fi credentials, Phone numbers, Email links, Contact cards (vCard), MIME, and External records with quick Copy and Open actions.

• WRITE NDEF RECORDS WITH VERIFICATION
  Build single or multi-record NDEF messages for Text, URLs, Wi-Fi networks, Phone numbers, Email, and vCard Contacts. Preview exact estimated byte size before tapping, confirm overwrites, and rely on automatic byte-for-byte read-back verification after writing.

• CLEAR / ERASE WRITABLE TAGS
  Safely erase all standard NDEF records on writable NFC tags by writing an empty NDEF message, protected by confirmation prompts and automatic disarm after each tag.

• LOCK TAGS (PERMANENT READ-ONLY)
  Lock writable NDEF tags for public signage, posters, or business cards using hardware read-only protection, guarded by a double confirmation warning to prevent accidental locking.

• OFFLINE HISTORY & DIAGNOSTIC EXPORT
  Review past Read, Write, Clear, and Lock operations in private on-device history. Add optional labels and export clean JSON or readable plain-text reports via the Android Share Sheet.

PRIVACY-FIRST & 100% OFFLINE
• Zero Internet permission — no telemetry, no analytics, no ads.
• Tag UIDs are masked by default in the UI, local history, and exports.
• Wi-Fi passwords written to your tags are redacted from history and exported reports.

SUPPORTED & UNSUPPORTED MEDIA
• Supported: Standard 13.56 MHz NFC Forum NDEF tags and cards (NTAG213, NTAG215, NTAG216, MIFARE Ultralight, Type 1–5 NDEF), plus public metadata inspection for ISO 14443-A/B, ISO 15693, and FeliCa contactless cards.
• Not supported: 125 kHz LF RFID tags, encrypted/protected smart card sector cracking, UID rewriting, or card cloning.
```

---

## Play Console Form Quick Answers

| Section | Recommended Value |
| --- | --- |
| **Privacy Policy URL** | `https://omatsulijoshua.github.io/NFC-_App/privacy-policy.html` *(after enabling GitHub Pages on `main` → `/docs`)* |
| **Data Safety — Collect or share user data?** | **No** (app requests zero `INTERNET` permission; all history is local on-device only) |
| **Ads** | No, my app does not contain ads |
| **App Access** | All functionality is available without special access / login |
| **Content Rating (IARC)** | Utility / Tool — Everyone (no violence, UGC, location sharing, or social features) |
| **Target Audience** | 13+ or 18+ (general utility — avoids Families Policy review overhead) |

---

## Release Notes (`v1.0.0`)
```text
Initial release of NFC Tag Workbench:
• Read public NFC card/tag metadata and decode NDEF records (Text, URL, Wi-Fi, Phone, Email, vCard)
• Write single or multi-record NDEF messages with byte-size preview and read-back verification
• Clear / erase writable NDEF tags with confirmation safeguards
• Permanently lock writable NDEF tags (make read-only) with double confirmation
• Offline scan history with JSON & plain-text export and zero Internet permission
```
