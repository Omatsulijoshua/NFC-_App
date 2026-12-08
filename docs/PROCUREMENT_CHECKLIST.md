# External NFC Reader & Test-Tag Procurement Checklist

Use this checklist when purchasing blank NFC test tags for Android testing or an external USB NFC reader (such as **ACS ACR1552U**) for the Windows desktop companion.

---

## 1. Recommended Blank NFC Tags (For Android Read / Write / Clear / Lock Testing)

- [ ] **NTAG215 or NTAG216 Tags (NFC Forum Type 2):** 504 bytes (NTAG215) or 888 bytes (NTAG216) usable memory — plenty of capacity for Wi-Fi credentials, vCard contacts, URLs, and multi-record messages.
- [ ] **NTAG213 Tags (Optional):** 144 bytes usable memory — good for testing tag capacity limits and short URLs/text.
- [ ] **Sacrificial Test Tags for Lock Testing:** Keep 1–2 extra inexpensive NTAG213/215 stickers if you plan to test the permanent **Lock Tag** (`makeReadOnly`) feature, since locking cannot be undone.

---

## 2. External Windows USB Reader Verification (ACS ACR1552U)

- [ ] **Exact Model Confirmed:** Genuine **ACS ACR1552U-M1** (USB-A) or **ACR1552U-MF** (USB-C) verified against official ACS documentation (`https://www.acs.com.hk/en/products/575/acr1552u-usb-nfc-reader-iv/`).
- [ ] **Operating Mode:** Ships in or configurable to **PC/SC Smart Card Reader/Writer mode** (not locked to HID keyboard emulation).
- [ ] **Genuine Hardware Verification:** Verify USB Vendor ID `VID_072F` (Advanced Card Systems Ltd.) and official ACS PC/SC drivers from `https://www.acs.com.hk/en/drivers/`. Avoid unverified counterfeit clones.
- [ ] **Android OTG Support (Optional):** If evaluating USB OTG on Android, verify official ACS Android Smart Card Library compatibility and OTG power draw on the exact phone model before relying on it.
