# Android & Samsung NFC Device Compatibility Guide

## 1. Overview

Android provides a standardized NFC hardware abstraction layer through `android.nfc.NfcAdapter`, `android.nfc.Tag`, and the `android.nfc.tech.TagTechnology` family. However, **not all NFC-capable Android or Samsung phones can communicate with every 13.56 MHz smart card**, and **detecting a card at the RF layer does not grant access to protected transit applications**.

This document explains how Android and Samsung devices interact with different smart-card standards and how **NFC Bus Card Inspector** accurately reports device versus card limitations.

---

## 2. Standard vs. Optional Android NFC Technologies

When an NFC tag or smart card enters the phone's RF field, the NFC controller performs anti-collision and activation according to the underlying air-interface standard, then populates `Tag.getTechList()`.

| Android Class | Underlying Standard | Support Level on Android / Samsung | Typical Transit & Tag Use Cases |
| :--- | :--- | :--- | :--- |
| `android.nfc.tech.NfcA` | ISO/IEC 14443-3 Type A | **Mandatory** on all NFC Android devices | Anti-collision foundation for MIFARE DESFire, MIFARE Plus, MIFARE Ultralight, NTAG, and many Calypso/EMV cards |
| `android.nfc.tech.NfcB` | ISO/IEC 14443-3 Type B | **Mandatory** on all NFC Android devices | Calypso transit cards, CEPAS, some national e-IDs and contactless bank cards |
| `android.nfc.tech.NfcF` | JIS X 6319-4 (FeliCa) | **Mandatory** on all NFC Android devices | Sony FeliCa transit systems (e.g., Suica, PASMO, ICOCA, Octopus) |
| `android.nfc.tech.NfcV` | ISO/IEC 15693 (Vicinity) | **Mandatory** on all NFC Android devices | Long-range library/access tags, industrial RFID, select ski/event passes |
| `android.nfc.tech.IsoDep` | ISO/IEC 14443-4 (ISO-DEP / APDU) | **Mandatory** on all NFC Android devices | Modern secure transit cards (MIFARE DESFire EV1/EV2/EV3, Calypso, CIPURSE, EMV open-loop transit) |
| `android.nfc.tech.Ndef` | NFC Forum NDEF | **Mandatory** (when tag is NDEF-formatted) | Smart posters, developer test tags (NTAG213/215/216), public URL/text records |
| `android.nfc.tech.MifareUltralight` | NXP MIFARE Ultralight | **Optional** (device-dependent) | Single-use or limited-trip paper transit tickets |
| `android.nfc.tech.MifareClassic` | NXP MIFARE Classic (Crypto1) | **Optional** (chipset-dependent) | Legacy closed-loop transit and campus cards |

---

## 3. Why `MifareClassic` Support Differs by Samsung Model

A common misconception is that any 13.56 MHz NFC phone can read or inspect a MIFARE Classic card. In reality:

1. **Proprietary Protocol & Hardware Licensing:**
   - Although MIFARE Classic uses ISO/IEC 14443-3 Type A (`NfcA`) for initial anti-collision (ATQA/SAK and UID discovery), its memory sector authentication uses NXP's proprietary **Crypto1** stream cipher rather than standard ISO/IEC 14443-4 (`IsoDep`) commands.
   - To expose `android.nfc.tech.MifareClassic` in Android's `Tag.getTechList()`, the phone's physical NFC controller chip must include licensed NXP MIFARE Classic hardware/firmware support.

2. **Samsung NFC Controller Multi-Sourcing:**
   - Across different regions, carriers, and Galaxy generations (Galaxy S, Galaxy A, Galaxy Z, and Galaxy Note series), Samsung has sourced NFC controllers from multiple semiconductor vendors, including **NXP**, **Broadcom**, **STMicroelectronics**, and **Samsung S.LSI**.
   - **Samsung models with NXP NFC controllers** typically expose `android.nfc.tech.MifareClassic` and report the system feature `com.nxp.mifare`.
   - **Samsung models with non-NXP NFC controllers** still detect a MIFARE Classic card at the `NfcA` anti-collision layer (observing its UID, ATQA, and SAK), but **cannot communicate with MIFARE Classic sectors** and will not include `android.nfc.tech.MifareClassic` in `Tag.getTechList()`.

3. **How NFC Bus Card Inspector Handles This:**
   - At the device level, the app checks `PackageManager.hasSystemFeature("com.nxp.mifare")` to inform the developer whether the Samsung phone's NFC chipset advertises hardware MIFARE Classic support.
   - At scan time, if a card presents `NfcA` with a MIFARE Classic-associated SAK value (such as `0x08` or `0x18`) but `android.nfc.tech.MifareClassic` is absent from `Tag.getTechList()`, the diagnostic report explains that the card operates on ISO 14443-3A (`NfcA`) and may use a protocol not supported by the phone's NFC controller.
   - Even when `MifareClassic` **is** exposed by the phone, reading transit data sectors requires issuer-specific cryptographic keys. In accordance with project security rules, this app **never attempts key guessing, default-key dictionary attacks, or protected sector reads**.

---

## 4. Why Detecting a UID Does Not Mean a Transit Card's Balance Is Readable

When a bus card is tapped against a Samsung phone, Android almost always detects an anti-collision identifier (`Tag.getId()`, commonly called the UID). However, developers must distinguish RF detection from application-level readability:

1. **Account-Based (Server-Authoritative) Transit Systems:**
   - Many modern bus and transit networks do not store the rider's money balance on the card at all. Instead, the card holds a cryptographically signed token or credential, and the actual fare balance lives on the transit operator's central servers.
2. **Cryptographically Protected Card Applications (`IsoDep` / DESFire / Calypso / CIPURSE):**
   - Modern smart cards that store fare products or purse balances on-card protect their files behind mutual cryptographic authentication (AES, 3DES, or PKI) and diversified issuer keys held inside Hardware Security Modules (HSMs) or SAMs (Secure Access Modules).
   - Without official operator documentation, AIDs, and authorized session keys, an Android app can observe that `IsoDep` is present and inspect public handshake parameters (ATQA, SAK, Historical Bytes, Hi-Layer Response), but cannot—and must not attempt to—inspect protected files.
3. **Random UIDs (`0x08` Prefix):**
   - Privacy-preserving transit cards frequently generate a new random 4-byte UID (`08:xx:xx:xx`) on every RF tap during ISO 14443-3A anti-collision. The real card serial number is hidden inside an encrypted application file accessible only after mutual authentication with the transit operator's key.

---

## 5. Compatibility Classification Matrix in NFC Bus Card Inspector

To prevent false confidence, every scan produces an explicit compatibility classification:

| Assessment Code | Meaning | UI Presentation |
| :--- | :--- | :--- |
| `BASIC_NFC_DETECTION_SUCCEEDED` | RF anti-collision succeeded (`NfcA`/`NfcB`/`NfcF`/`NfcV`), technology list captured. | Neutral/Informational status ("Technology identified; protected contents not inspected") |
| `NDEF_DATA_READABLE` | Tag contains standard NFC Forum NDEF records that were read via Android's `Ndef` API. | Public NDEF records displayed clearly alongside raw record types |
| `ISODEP_DETECTED_PROTOCOL_UNIDENTIFIED` | Card supports ISO/IEC 14443-4 (`IsoDep`), typical of smart transit cards, but application layer requires issuer specification/authorization. | Informational notice explaining that APDU commands are not sent without an authorized operator integration |
| `MIFARE_API_EXPOSED_BY_PHONE` | Phone hardware exposes `MifareClassic` or `MifareUltralight` for this tag; protected memory remains uninspected. | Device capability noted; protected sectors explicitly marked as requiring issuer authorization |
| `UNSUPPORTED_OR_UNKNOWN` | Tag disconnected immediately or exposes no recognized public metadata. | Clear diagnostic warning with troubleshooting steps |
