# NFC Bus Card Inspector --- Phased Build Prompt

## Project goal

Build a polished Android application that turns an NFC-capable Samsung
phone into a **bus smart-card inspection and development tool**.

The app should help the developer: - Detect an NFC bus card when it is
tapped against the back of the phone. - Identify the NFC technologies
and standards the phone can observe. - Read and display only publicly
accessible or otherwise legitimately authorized card information. -
Record technical diagnostics so the card technology can be identified
and the correct reader/SDK can be selected. - Work with blank test tags
and developer-owned test cards for controlled read/write experiments. -
Support a legitimate transport-card top-up workflow only when the
transport operator supplies documented authorization, cryptographic
credentials, SDKs, or a sandbox API.

This is **not** an app for bypassing fares, forging balances, cloning
cards, defeating authentication, extracting secret keys, replaying
transactions, or modifying a real transport card without the issuer's
authorization. Do not implement those capabilities. Do not guess
proprietary commands or attempt undocumented write operations against
third-party cards.

## Important project assumptions

1.  The target is Android, initially tested on a Samsung phone with NFC.
2.  The exact Samsung model and the bus-card technology are not yet
    known.
3.  The app must detect hardware and card limitations instead of
    claiming universal compatibility.
4.  Android's NFC APIs expose technologies such as `NfcA`, `NfcB`,
    `NfcF`, `NfcV`, `IsoDep`, and `Ndef`. `MifareClassic` and
    `MifareUltralight` support is optional and depends on the device.
    See:
    -   Android NFC overview:
        https://developer.android.com/develop/connectivity/nfc/advanced-nfc
    -   Android `TagTechnology`:
        https://developer.android.com/reference/android/nfc/tech/TagTechnology
    -   Android `NfcAdapter`:
        https://developer.android.com/reference/android/nfc/NfcAdapter
5.  A detected UID or protocol is not proof that the app can read a
    card's protected applications or stored fare balance. A transport
    balance may be server-side, cryptographically protected, or
    represented by issuer-specific data.
6.  Never persist full card identifiers by default. Mask identifiers in
    the UI and reports. Make raw identifier storage an explicit opt-in
    for controlled test cards only.

## Required technology stack

-   Native Android application.
-   Kotlin.
-   Jetpack Compose and Material 3.
-   Android NFC APIs (`NfcAdapter`, `Tag`, `TagTechnology`, `NfcA`,
    `NfcB`, `NfcF`, `NfcV`, `IsoDep`, `Ndef`, and optional MIFARE
    classes when the device exposes them).
-   Coroutines for asynchronous work.
-   ViewModel + StateFlow for UI state.
-   Room for local scan history and diagnostic reports.
-   DataStore for preferences.
-   Hilt or a similarly maintainable dependency-injection approach.
-   Unit tests and instrumented Android tests.
-   Minimum SDK should be selected after checking current
    Android/Samsung support; target a modern supported Android version.
-   Do not add a backend in the first release. Keep interfaces ready for
    an optional backend later.

## Product principles

-   Clear, professional, practical interface. Avoid a generic AI-looking
    visual style.
-   Make the primary action obvious: **Scan a card**.
-   Show a clear status for NFC disabled, NFC unsupported, waiting for
    card, card detected, reading, complete, unsupported technology, and
    scan error.
-   Explain technical terms in plain language.
-   Never show a fabricated balance or imply that a UID is the card's
    account number.
-   Clearly distinguish:
    -   Detected technology
    -   Publicly readable data
    -   Data requiring issuer authorization
    -   Unknown or unsupported data
-   Do not display a green "successful read" state if only the UID was
    detected.
-   All operations against third-party transport cards must be read-only
    unless the operator has explicitly authorized the exact operation
    and provided the required integration material.

------------------------------------------------------------------------

# Phased implementation instructions

Work phase by phase. Before changing code, inspect the existing
repository and report the current project structure, language, Gradle
version, Android Gradle Plugin version, Kotlin version, minimum SDK,
target SDK, and existing architecture. Do not overwrite a working
project blindly.

For every phase: 1. Inspect the current code and relevant files. 2.
State the implementation plan. 3. Implement only the phase's scope. 4.
Build the app. 5. Run relevant tests and static checks. 6. Fix errors
introduced by the changes. 7. Report changed files, build/test results,
known limitations, and the exact next step. 8. Do not claim success
unless the command or test actually passed. 9. Keep the app runnable at
the end of every phase. 10. Do not silently skip a requirement. If a
device or card capability cannot be verified without hardware, state
that and provide a manual test procedure.

## Phase 0 --- Repository inspection and technical feasibility

Inspect the repository before editing.

Tasks: - Identify whether this is a new project or an existing Android
project. - Inspect Gradle wrapper, plugins, dependencies, manifest,
package name, and current screens. - Check whether NFC is declared and
whether the device supports NFC at runtime. - Confirm the project can
build before modifications. - Create `docs/PROJECT_PLAN.md` with
architecture, phases, risks, and test strategy. - Create
`docs/DEVICE_COMPATIBILITY.md` explaining that MIFARE Classic support is
optional on Android and differs by Samsung model. - Do not implement
card writing or any proprietary transport-card commands.

Acceptance criteria: - Existing project builds, or baseline build
failures are documented. - A clear plan and compatibility note exist. -
No existing functionality has been removed.

## Phase 1 --- App foundation and user interface

Build the initial app shell using Kotlin and Jetpack Compose.

Screens: 1. **Home** - App name: NFC Bus Card Inspector. - NFC
availability status. - Main "Scan a card" action. - Short explanation:
"Tap a supported card against the NFC area on your phone." - Recent
scans list. 2. **Scan** - Animated but restrained scan indicator. -
Instructions showing where to position the card. - Cancel scan action. -
Status and error messages. 3. **Card details** - Card detected status. -
Masked identifier. - Detected technologies. - Scan timestamp. - Clear
distinction between observed facts and unknown information. 4. **Scan
history** - Local list of previous scans. - Delete individual scan and
clear history. 5. **Settings** - Privacy controls. - Raw test-card
identifier storage disabled by default. - About and limitations.

Design: - Use a clean light theme with a restrained
green/charcoal/neutral palette. - Provide accessible text sizes, touch
targets, loading states, and empty states. - Do not add fake balances,
recharge buttons, or claims of universal card support.

Acceptance criteria: - App launches and navigation works. - UI handles
empty history and NFC-unavailable states. - Compose previews or UI tests
are added where practical. - Project builds successfully.

## Phase 2 --- Samsung NFC capability detection

Implement a robust NFC capability layer.

Tasks: - Check `PackageManager.FEATURE_NFC`. - Obtain `NfcAdapter`
safely. - Detect whether NFC is enabled. - Provide a route to Android
NFC settings when disabled. - Handle devices without NFC. - Use
foreground reader mode while the scan screen is active. - Register
lifecycle-aware NFC scanning and always disable reader mode when leaving
the scan screen. - Avoid scanning continuously in the background. - Use
only Android-supported APIs; do not use hidden Samsung APIs.

Display: - NFC hardware: supported / unsupported. - NFC enabled: yes /
no. - Android version and device manufacturer/model (device information
only; no unnecessary personal data). - Supported technology classes
exposed by the Android device, clearly labelled as device capability
rather than proof of compatibility with every card.

Acceptance criteria: - Correctly handles NFC disabled and unavailable. -
Does not crash when `NfcAdapter` is null. - Reader mode starts and stops
with screen lifecycle. - Add tests for capability-state mapping.

## Phase 3 --- Read-only card detection and identification

Implement the safe read-only scan flow.

On discovery: - Read the tag's technology list with
`Tag.getTechList()`. - Capture the UID only as a sensitive identifier;
mask it in normal UI, for example `04:A2:••:••`. - Capture available
NFC-A metadata such as ATQA/SAK only when exposed by Android. - Capture
NFC-B, NFC-F, NFC-V, and ISO-DEP availability where exposed. - Detect
NDEF support and, if present, read NDEF records using Android's standard
API. - For `IsoDep`, record that ISO-DEP is available; do not guess
application identifiers or send undocumented commands. - For MIFARE
classes, report whether the Android device exposes the class. Do not
attempt key guessing, sector cracking, or protected-sector access. -
Handle tag loss, timeouts, unsupported technology, and I/O errors. -
Close technology connections in `finally` blocks. - Never assume the
card is a MIFARE card merely because it operates at 13.56 MHz.

Create a `CardScanResult` model with: - scan ID - timestamp - masked
UID - optional raw UID held in memory only by default - technology
list - available public metadata - NDEF records, if legitimately
readable - read status - error details safe for display - explicit
capability/authorization notes

Acceptance criteria: - A scan can identify the exposed technology
list. - A card with no readable NDEF data still produces a useful
diagnostic report. - The UI never invents card type, balance, owner, or
issuer. - The app clearly says "Technology identified; protected
contents not inspected" when appropriate. - Add unit tests for parsing
and display masking.

## Phase 4 --- Diagnostic report and export

Build a technical report for each scan.

Report sections: - Device model and Android version. - NFC enabled
state. - Scan date/time. - Masked UID. - Technology classes. - Public
metadata actually obtained. - NDEF information, if present. - Read
limitations. - Compatibility assessment: - "Basic NFC detection
succeeded" - "NDEF data readable" - "ISO-DEP detected; application
protocol not identified" - "MIFARE API exposed by this phone" -
"Unsupported or unknown" - Explicit warning that this report does not
establish the card's fare balance or ability to top up.

Features: - Copy report as text. - Share report through Android
Sharesheet. - Export JSON for technical debugging. - Do not include raw
UID in exported reports by default. - Provide a deliberate "include raw
UID for my own test tag" option with a warning.

Acceptance criteria: - Exported JSON is valid and versioned. - Reports
are reproducible and do not fabricate data. - Sensitive identifiers are
masked by default.

## Phase 5 --- Authorized test-tag read/write laboratory

This phase is for blank NFC tags, developer-owned tags, or tags for
which the developer has explicit permission to perform the exact write
operation.

Create a separate **Test Tag Lab** area, visually separated from
bus-card inspection.

Features: - Explain the difference between NDEF records and proprietary
transport-card applications. - Read NDEF records from compatible test
tags. - Write a simple NDEF text or URL record only after the user
confirms the target is their own/authorized test tag. - Show a preview
of the exact record before writing. - Warn that writing may overwrite
existing NDEF content. - Verify the result by reading it back. - Handle
read-only tags, unsupported tags, and write failures. - Never expose
generic raw memory/block write controls for unknown transit cards. -
Never write to a detected third-party bus card. - Do not implement card
cloning, UID rewriting, key recovery, balance manipulation, or
access-control bypass.

Acceptance criteria: - Read/write works on a known compatible blank test
tag. - The app verifies the written NDEF content. - A detected transport
card cannot be passed to the test writer by default. - All writes
require an explicit confirmation.

## Phase 6 --- Authorized transport-operator integration (optional, only with authorization)

Do not implement this phase until the transport operator has supplied
written authorization and the relevant official technical material.

Required inputs: - Operator name and written authorization. - Official
card specification or SDK. - Documented application protocol and
approved cryptographic flow. - Test cards and test environment. -
Sandbox API credentials or approved secure key provisioning mechanism. -
Documented top-up, balance inquiry, transaction, refund, and audit
rules.

Implementation: - Create a separate `TransportOperatorIntegration`
interface. - Implement only documented commands and APIs from the
operator. - Use sandbox credentials and test cards first. - Keep issuer
secrets out of source code, logs, analytics, and client-side
constants. - Use Android Keystore for appropriate device-held secrets
where the operator's design permits. - Use TLS for backend
communication. - Add transaction idempotency, server-side authorization,
audit logs, and clear failure handling. - Never derive or guess keys
from observed cards. - Never replay captured transactions. - Never
emulate or clone an operator card. - Never change a real fare balance
outside the operator's approved top-up process. - If the operator's
system is server-authoritative, integrate with its official backend
rather than attempting to modify card memory.

Acceptance criteria: - Operator confirms the sandbox integration
works. - All top-up transactions have server-side authorization and
audit trails. - No production top-up is enabled until operator approval
and security review. - If authorization/specification is unavailable,
leave this phase unimplemented and clearly document why.

## Phase 7 --- Security, privacy, reliability, and QA

Tasks: - Review permissions and remove unnecessary permissions. - Keep
NFC scanning foreground-only. - Mask identifiers in UI, logs, crash
reports, and exports. - Do not collect contacts, location, SMS, call
logs, or unrelated device data. - Do not upload scans to a server unless
the user explicitly enables a clearly explained feature. - Add a local
data deletion action. - Avoid logging APDU payloads or secrets. -
Validate all exported data. - Test NFC cancellation, tag removal during
read, repeated taps, malformed NDEF, unsupported tags, and app
background/foreground transitions. - Add unit tests and instrumentation
tests. - Add a manual hardware test checklist for at least one
NFC-capable Samsung device and several known test tags.

Acceptance criteria: - No secrets or raw identifiers appear in normal
logs. - No unexpected network requests. - App handles failures without
crashing. - Build and tests pass.

## Phase 8 --- Release preparation

Tasks: - Set app icon, name, version, and package ID. - Add privacy
policy text explaining local scan storage and identifier handling. - Add
About screen with compatibility limitations. - Configure release signing
securely; do not commit signing keys. - Build a release APK/AAB. - Test
installation and scanning on the target Samsung phone. - Prepare Play
Store screenshots and description only after real device testing. -
Document known limitations, especially that Android/Samsung devices do
not expose every card technology and protected transport-card data
requires issuer authorization.

Acceptance criteria: - Release build succeeds. - Installation test
succeeds. - No debug secrets or test credentials are included. - Release
notes accurately describe supported functionality.

------------------------------------------------------------------------

# Architecture guidance

Use a clean separation such as:

``` text
app/
  data/
    local/
    models/
    repositories/
  domain/
    models/
    usecases/
  nfc/
    NfcCapabilityChecker.kt
    NfcReaderController.kt
    TagTechnologyInspector.kt
    NdefReader.kt
    CardScanResult.kt
  features/
    home/
    scan/
    carddetails/
    history/
    diagnostics/
    testtaglab/
    settings/
  security/
    IdentifierMasker.kt
    SensitiveDataPolicy.kt
  ui/
    theme/
    navigation/
docs/
  PROJECT_PLAN.md
  DEVICE_COMPATIBILITY.md
  HARDWARE_TEST_CHECKLIST.md
```

Adapt this structure to the existing repository rather than forcing a
rewrite.

## Key engineering rules

-   Keep NFC operations out of Compose UI functions.
-   Use a repository/service layer for NFC access.
-   Use lifecycle-aware reader-mode management.
-   Do not block the main thread.
-   Use coroutines or appropriate background execution for I/O.
-   Handle `TagLostException`, `IOException`, unsupported technology,
    and adapter absence.
-   Always close `TagTechnology` connections.
-   Use typed result states instead of broad exception swallowing.
-   Keep raw bytes out of UI state unless strictly necessary.
-   Do not assume that the UID is stable, secret, or sufficient to
    identify a transport account.
-   Do not assume that a readable card has a locally stored balance.
-   Do not claim compatibility until tested on the actual phone and
    card.

## Final instruction to the coding agent

Start with **Phase 0 only**. Inspect the repository and report findings
before implementing. Do not jump ahead or implement all phases in one
unreviewed change.

After Phase 0 is verified, proceed one phase at a time only when
instructed. At the end of each phase, provide: 1. Summary of what was
implemented. 2. Files created or modified. 3. Build command and actual
result. 4. Tests run and actual result. 5. Hardware tests still
required. 6. Known limitations. 7. Recommended next phase.

The finished product should be a dependable Samsung Android NFC
inspection and authorized test-tag development tool---not a universal
reader claim and not a way to bypass a transport operator's fare system.
