# Physical Samsung Device & NFC Card/Tag Hardware Test Checklist

Because the standard Android Emulator cannot emulate physical 13.56 MHz RF anti-collision, `IsoDep` handshakes, or vendor-specific Samsung NFC controller behaviors, execute this manual verification checklist on at least one physical NFC-capable Samsung Galaxy smartphone before release.

---

## 1. Test Equipment & Target Matrix

### A. Recommended Samsung Test Devices
- **Primary Target:** NFC-capable Samsung Galaxy phone running Android 13 / 14 / 15 (One UI 5 / 6 / 7), such as:
  - **NXP NFC Controller Variant** (e.g., Galaxy S23 / S24 series in regions with `com.nxp.mifare` enabled)
  - **Non-NXP NFC Controller Variant** (e.g., select Galaxy A-series or regional variants where `com.nxp.mifare` is absent)

### B. Required Physical Cards & Test Tags
1. **Blank / Rewritable NFC Forum Type 2 Test Tag:** `NTAG213`, `NTAG215`, or `NTAG216` sticker/card (developer-owned).
2. **Read-Only Locked NDEF Tag:** An NDEF tag permanently locked to read-only mode (or a second test sticker configured as read-only).
3. **ISO-DEP (`IsoDep`) Transit Smart Card:** A regional bus/transit card using ISO/IEC 14443-4 (e.g., MIFARE DESFire EV1/EV2/EV3, Calypso, or CIPURSE).
4. **Legacy MIFARE Classic 1K Card (Optional Comparison):** Access/campus or legacy transit card using ISO 14443-3A + NXP Crypto1 (`SAK = 0x08`).

---

## 2. Step-by-Step Verification Checklist

### Test 1 — NFC Hardware & System Settings Detection (Phase 2)
- [ ] **1.1 NFC Enabled State:** Turn NFC **ON** in Samsung Quick Settings. Launch **NFC Bus Card Inspector**. Confirm the Home screen displays `NFC Ready`, `NFC hardware: Supported`, `NFC enabled: Yes`, and the exact Samsung model (`SM-XXXX`) and Android version.
- [ ] **1.2 MIFARE Controller Feature Flag:** Check the `MIFARE Classic hardware feature` row on the Home screen and record whether the phone reports `Exposed by this phone (com.nxp.mifare)` or `Not exposed by this phone's NFC controller`.
- [ ] **1.3 NFC Disabled Route:** Turn NFC **OFF** in Samsung Quick Settings and return to the app. Confirm the status card immediately updates to `NFC Disabled` (`ON_RESUME`) and displays the **"Open Android NFC Settings"** button.
- [ ] **1.4 Settings Intent Launch:** Tap **"Open Android NFC Settings"**, verify the Samsung system NFC settings screen opens, toggle NFC back **ON**, press Back to return to the app, and confirm the status returns to `NFC Ready`.

### Test 2 — Lifecycle-Bound Foreground Reader Mode (Phase 2 & Phase 7)
- [ ] **2.1 Foreground Activation:** Tap **"Scan a card"**. Confirm the badge reads `Foreground Reader Mode: Active`.
- [ ] **2.2 Background Deactivation:** While on the Scan screen, press the Android Home button (or lock the screen) and hold an NFC tag against the back of the phone. Confirm **NFC Bus Card Inspector** does **not** scan in the background.
- [ ] **2.3 Cancel Scan:** Return to the app, tap **"Cancel scan"** (or navigate back to Home), and verify reader mode is disabled immediately.

### Test 3 — Read-Only ISO-DEP Bus Card Inspection (Phase 3 & Phase 4)
- [ ] **3.1 Tap Transit Card:** Open **Scan a card** and hold the regional ISO-DEP bus card flat against the Samsung phone's rear NFC antenna for 1–2 seconds.
- [ ] **3.2 Honest Status Verification:** Confirm **Card Inspection Details** opens with the informational slate banner **"Technology identified; protected contents not inspected"** (and **never** a misleading green "card balance read" banner).
- [ ] **3.3 Default UID Masking:** Confirm the displayed UID is masked (`XX:XX:••:••` or `XX:XX:••:••:••:••:••`) and no raw UID appears on screen.
- [ ] **3.4 Public Metadata Accuracy:** Verify `1. Detected Technology` lists `NFC-A` and `ISO-DEP` (or `NFC-B`/`NFC-F` as applicable) and `2. Publicly Readable Data` displays `ATQA`, `SAK`, and `Historical Bytes` (if exposed).
- [ ] **3.5 No Fabricated Data:** Verify `3. Data Requiring Issuer Authorization` and `4. Unknown or Unsupported Data` explicitly state that no APDU commands or AIDs were guessed and that fare balance cannot be determined without operator authorization.

### Test 4 — Diagnostic Report & Versioned JSON Export (Phase 4 & Phase 7)
- [ ] **4.1 On-Screen Previews:** On **Card Inspection Details**, scroll to **5. Technical Diagnostic Report & Export**. Tap **Preview Text Report** and **Preview JSON (v1)**.
- [ ] **4.2 Default Redaction Check:** Confirm `"rawUidIncluded": false` and `"rawUidForOwnedTestTag": null` in the JSON preview, and `Raw UID: Redacted by default privacy policy` in the text preview.
- [ ] **4.3 Compatibility Assessment Labels:** Confirm the report includes `"Basic NFC detection succeeded"` and `"ISO-DEP detected; application protocol not identified"`, plus the mandatory fare balance warning.
- [ ] **4.4 Clipboard & Sharesheet:** Tap **Copy Text**, **Copy JSON**, **Share Report**, and **Export JSON** and confirm the Android Sharesheet opens without error.

### Test 5 — Tag Removal (`TagLostException`) & Repeated Taps Resilience (Phase 3 & Phase 7)
- [ ] **5.1 Rapid Swipe (`TagLostException`):** On the **Scan** screen, brush a card quickly past the phone's NFC antenna so RF contact breaks mid-handshake. Confirm the app does **not** crash and shows a clear diagnostic interruption message.
- [ ] **5.2 Rapid Repeated Taps:** Tap a card repeatedly against the phone 3–4 times in quick succession. Confirm the app debounces the in-flight scan cleanly without crashing or creating duplicate corrupted entries.

### Test 6 — Authorized Test Tag Lab Read / Write / Verify & Transit Card Blocking (Phase 5)
- [ ] **6.1 Read Test Tag:** Open the **Test Lab** tab, select **Read NDEF Test Tag**, and tap your developer-owned `NTAG213/215/216` sticker. Confirm tag type, capacity, writability, and existing NDEF records are displayed.
- [ ] **6.2 Write & Read-Back Verification (Text):** Select **Write & Verify NDEF Record**, choose **Plain Text**, enter `"Samsung Lab Test 01"`, inspect the **Exact Pre-Write NDEF Record Preview**, check the authorization confirmation checkbox, tap **Write & Verify on Authorized Test Tag**, confirm the dialog, and tap the `NTAG` test sticker. Confirm the green **Write & Read-Back Verification Succeeded** card appears and the read-back string matches `"Record #1: Text [en]: \"Samsung Lab Test 01\""`.
- [ ] **6.3 Write & Read-Back Verification (URL):** Repeat with **Web URL / URI** set to `https://developer.android.com/nfc` and verify read-back matches.
- [ ] **6.4 Read-Only Tag Handling:** Arm a write and tap a permanently locked read-only NDEF tag. Confirm the app reports **Operation Blocked by Safety Guard** (`This NDEF tag is read-only`).
- [ ] **6.5 Mandatory Transit Card Block:** Arm a write in the **Test Lab** and tap a third-party `IsoDep` bus card. Confirm the safety guard **immediately blocks** the write (`Operation Blocked by Safety Guard: Detected smart-card transport technology... The Test Tag Lab never writes to third-party bus or smart cards`) and leaves the transit card untouched.

### Test 7 — Privacy Controls & Local Data Deletion (Phase 1 & Phase 7)
- [ ] **7.1 Default Privacy Toggle:** Open **Settings** and confirm **Store raw UID for my own test tags** is **OFF** by default.
- [ ] **7.2 Local Data Deletion:** Tap **"Delete all local scan records & reset privacy settings"**, confirm the dialog, and navigate to **History** and **Home** to confirm all local scan records have been permanently deleted.
