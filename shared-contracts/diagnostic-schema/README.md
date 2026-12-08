# Shared Diagnostic Schema (`nfc_tag_diagnostic` v1.0.0)

Single source of truth for general-purpose NFC tag diagnostic and operation reports shared across Android (Kotlin) and Windows (C#).

## Files

- `diagnostic-report.schema.json` — JSON Schema (Draft 2020-12) for `nfc_tag_diagnostic` version `1.0.0`.
- `fixtures/android_iso14443a_readonly_tag.json` — Valid Android read-only inspection fixture for an ISO 14443-A tag without public NDEF records.
- `fixtures/windows_acr1552u_mock_pcsc_readonly.json` — Valid simulated Windows PC/SC diagnostic fixture.
- `fixtures/android_blank_test_tag_ndef_readable.json` — Valid NFC Forum Type 2 (NTAG) tag with a readable NDEF record.
- `fixtures/invalid_raw_uid_privacy_violation.json` — Negative fixture verifying rejection of leaked raw UIDs.
- `fixtures/invalid_unsupported_schema_version.json` — Negative fixture verifying rejection of unsupported schema versions (`2.0.0`).
- `fixtures/invalid_forbidden_metadata_keys.json` — Negative fixture verifying rejection of forbidden secret/PII metadata keys.

## Non-Negotiable Contract Rules

1. **Schema versioning:** `schemaVersion` must be `"1.0.0"` and `reportType` must be `"nfc_tag_diagnostic"`. Unknown JSON keys are rejected on both platforms.
2. **Privacy by default:** `card.rawUidIncluded` defaults to `false` and `card.rawUid` must be `null`. Observed UIDs are masked using trailing `••` octets (e.g., `C2:A6:••:••`).
3. **No secrets or PII:** Metadata keys containing forbidden tokens (`secret`, `password`, `credential`, `privateKey`, `keyA`, `keyB`, `pin`, `balance`, `owner`, `phone`, `address`, etc.) fail validation on both platforms.
4. **Safety invariants:** `protectedAccessAttempted` is always forbidden (`false`); write operations are forbidden when `authorizationContext.mode` is `read_only_inspection`.
