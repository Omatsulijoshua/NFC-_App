# Google Play Store Release Guide — NFC Tag Workbench

## 1. App Configuration Summary

- **App Name:** NFC Tag Workbench
- **Application ID (`applicationId`):** `com.omatsulijoshua.nfctagworkbench` *(permanent once uploaded to Play Console)*
- **SDK Levels:** `minSdk = 26` (Android 8.0+), `compileSdk = 35`, `targetSdk = 35` (Android 15 — meets Play Store target API requirement)
- **Permissions:** `android.permission.NFC` (tag interaction) plus `INTERNET`, `ACCESS_NETWORK_STATE`, and `com.google.android.gms.permission.AD_ID` (used by Google AdMob banner ads and UMP consent)
- **Hardware Filter:** `<uses-feature android:name="android.hardware.nfc" android:required="true" />`

---

## 2. Enable Your Free Privacy Policy URL (GitHub Pages)

1. Open your GitHub repository: `https://github.com/Omatsulijoshua/NFC-_App`
2. Go to **Settings → Pages**.
3. Under **Build and deployment**, select **Deploy from a branch**, choose **`main`** and folder **`/docs`**, then click **Save**.
4. Within 1–2 minutes your live HTTPS Privacy Policy URL will be:
   `https://omatsulijoshua.github.io/NFC-_App/privacy-policy.html`

---

## 3. Generate Your Release Upload Keystore & Signed `.aab`

Never commit keystores or `keystore.properties` to Git (both are gitignored). Back up your `.jks` file and passwords in a secure password manager.

```powershell
# 1. Create a folder outside the repository and generate your upload keystore
New-Item -ItemType Directory -Force C:\keys | Out-Null
& "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -genkeypair `
  -v -keystore C:\keys\nfc-tag-workbench-upload.jks `
  -keyalg RSA -keysize 2048 -validity 10000 `
  -alias upload

# 2. Copy the template and enter your real keystore path & passwords
Copy-Item android\keystore.properties.example android\keystore.properties

# 3. Run tests and build the signed Play Store release bundle (.aab)
.\scripts\build-playstore-release.ps1
```

Output bundle: `android/app/build/outputs/bundle/release/app-release.aab`

---

## 4. Pre-Upload Physical Device Smoke Test

Install `android/app/build/outputs/apk/debug/app-debug.apk` on a physical NFC Android phone via USB/ADB and verify:
- [ ] **Read:** Tap a standard NFC tag / card and confirm public metadata + NDEF records decode cleanly.
- [ ] **Write:** Write Text, URL, Wi-Fi, Phone, Email, and vCard records to a writable NTAG tag and confirm automatic read-back verification passes.
- [ ] **Clear:** Clear the writable NTAG tag and confirm it reads back as empty.
- [ ] **Lock:** (Optional — sacrificial tag only!) Test the double confirmation flow and verify the locked tag cannot be overwritten afterward.
- [ ] **History & Export:** Confirm Export JSON and Export Text open the Android Share Sheet and omit raw UIDs and Wi-Fi passwords.

---

## 5. Upload to Google Play Console

- Store graphics ready in `play-store-assets/`:
  - `play-store-assets/app-icon-512x512.png` (512×512 PNG)
  - `play-store-assets/feature-graphic-1024x500.png` (1024×500 PNG)
- Copy-pasteable listing text & Data Safety form answers: `play-store-assets/STORE_LISTING_COPY.md`
- Capture **at least 2 phone screenshots** from your device while testing Read, Write, and Tools screens.
- Upload `android/app/build/outputs/bundle/release/app-release.aab` (note: personal Play Console accounts created after Nov 2023 require a 14-day closed test with 12 opted-in testers before Production access).
