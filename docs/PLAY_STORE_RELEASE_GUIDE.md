# Google Play Store Release Guide — NFC Tag Workbench

## 1. Pre-Upload Checklist

- **App Name:** NFC Tag Workbench
- **Application ID:** `com.nfctagworkbench.app` *(verify uniqueness in Google Play Console before first upload — permanent once published)*
- **SDK Levels:** `minSdk = 26` (Android 8.0+), `compileSdk = 35`, `targetSdk = 35` (Android 15 — meets Google Play API target requirement)
- **Permissions:** Only `android.permission.NFC` (zero Internet, Location, Contacts, Camera, or Storage permissions)
- **Hardware Feature:** `<uses-feature android:name="android.hardware.nfc" android:required="true" />` so Play Store targets NFC-capable phones and prevents non-NFC installs

---

## 2. Generating a Release Upload Keystore

Never commit keystores or passwords to Git (`.jks` and `.keystore` are ignored in `.gitignore`).

```powershell
& "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -genkeypair `
  -v -keystore nfc-tag-workbench-upload.jks `
  -keyalg RSA -keysize 2048 -validity 10000 `
  -alias upload
```

Configure `android/keystore.properties` (gitignored — do not commit):

```properties
storeFile=C:/path/to/nfc-tag-workbench-upload.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=upload
keyPassword=YOUR_KEY_PASSWORD
```

Then build the signed Android App Bundle (`.aab`) for Play Console:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
cd android
.\gradlew.bat :app:bundleRelease
```

Output path: `android/app/build/outputs/bundle/release/app-release.aab`

---

## 3. Google Play Data Safety Form Answers

Because **NFC Tag Workbench** has **no `INTERNET` permission**, no analytics SDKs, no ads, and stores scan history strictly on-device:
- **Does your app collect or share any of the required user data types?** → **No**
- **Offline local storage:** Local scan history stays strictly inside private app storage and can be cleared anytime from Settings.
- **Privacy Policy:** Provide a hosted webpage containing the exact offline-first privacy policy text shown inside the app's Settings screen.

---

## 4. Play Store Listing Summary (Draft)

- **Short description (<= 80 chars):**  
  `Read, write, clear, and lock standard NFC NDEF tags with full tag diagnostics.`
- **Key highlights:**
  - Read public NFC tag metadata (chip tech, ATQA/SAK, capacity, writable status) and decode NDEF records (Text, URL, Wi-Fi, Phone, Email, Contact/vCard).
  - Write single or multi-record NDEF messages with live byte-size preview and automatic read-back verification.
  - Clear / erase writable NFC tags with confirmation safeguards.
  - Permanently lock writable NDEF tags (make read-only) with double confirmation.
  - Offline scan history with JSON & plain-text export — no internet permission, no ads, no tracking.
- **Honest scope note for listing:** Supports standard 13.56 MHz NFC Forum NDEF tags (such as NTAG213/215/216 and MIFARE Ultralight). Does not read encrypted payment/access sectors, clone cards, or support 125 kHz LF RFID.
