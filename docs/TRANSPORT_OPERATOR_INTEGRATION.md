# Phase 6 — Transport-Operator Integration Status & Boundary Documentation

## 1. Current Implementation Status: Intentionally Unimplemented (Boundary Only)

Per the Phase 6 specification in `prompt.md`:
> *"Do not implement this phase until the transport operator has supplied written authorization and the relevant official technical material... If authorization/specification is unavailable, leave this phase unimplemented and clearly document why."*

Because **no transport operator has provided written authorization, an official card specification/SDK, documented application protocols, test cards, or sandbox API credentials** for this repository:
1. **No live transit balance inquiry or top-up commands are implemented.**
2. **No proprietary APDU commands, application identifiers (AIDs), or cryptographic keys are included, derived, or guessed.**
3. A clean architectural boundary interface (`com.nfcbusinspector.nfc.TransportOperatorIntegration`) and a fail-closed default implementation (`UnconfiguredTransportOperatorIntegration`) have been provided. Any attempt to invoke balance inquiry or sandbox top-up returns `OperatorIntegrationResult.BlockedMissingOperatorAuthorization` and records a redacted audit trail entry.

---

## 2. Mandatory Prerequisites Before Enabling Any Operator Module

Before a concrete `TransportOperatorIntegration` implementation may be developed or enabled in a future release, the following six inputs must be supplied by the transport operator:

1. **Written Operator Authorization:** Formal legal/technical authorization naming the operator and permitted operations.
2. **Official Card Specification or SDK:** Vendor-documented application protocol (e.g., MIFARE DESFire EV2/EV3 specification, Calypso SAM/SDK, CIPURSE, or FeliCa SDK).
3. **Approved Cryptographic Flow:** Documented mutual authentication and key management architecture (e.g., server-side HSM/SAM session generation).
4. **Dedicated Test Cards & Test Environment:** Non-production operator test cards provisioned for sandbox verification.
5. **Sandbox API Credentials / Secure Key Provisioning:** Ephemeral sandbox credentials provisioned out-of-band (never hardcoded in source control).
6. **Documented Transaction & Audit Rules:** Official rules for top-up, balance inquiry, transaction idempotency, refund handling, and audit logging.

---

## 3. Required Security Controls for Future Operator Implementations

When official operator materials are supplied, the implementation of `TransportOperatorIntegration` must enforce:
- **Zero Client-Side Secrets:** Never embed issuer master keys, diversified keys, or static credentials in Kotlin source code, resources, BuildConfig, logs, or analytics.
- **Android Keystore Protection:** Store any approved device-bound session tokens or asymmetric keys inside the hardware-backed Android Keystore (`KeyProperties.PURPOSE_SIGN` / `PURPOSE_ENCRYPT`).
- **TLS 1.3+ Backend Communication:** Perform all balance and top-up authority checks over mutually authenticated or certificate-pinned TLS connections to the operator's official sandbox/production backend.
- **Transaction Idempotency & Auditability:** Require a unique `idempotencyKey` and `serverAuthorizationToken` for every request (`AuthorizedOperatorRequest`), and log sanitized audit entries (`OperatorAuditLogEntry`) without ever logging raw UIDs, APDU payloads, or secrets.
- **Server-Authoritative Priority:** If the operator uses an account-based (server-authoritative) ticketing architecture, all top-ups must be executed against the operator's backend API rather than modifying card memory.
