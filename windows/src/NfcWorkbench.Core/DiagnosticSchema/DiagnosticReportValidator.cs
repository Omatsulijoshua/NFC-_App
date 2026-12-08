using System.Globalization;
using System.Text.RegularExpressions;

namespace NfcWorkbench.Core.DiagnosticSchema;

public sealed record ValidationIssue(string Field, string Code, string Message);

public sealed record ValidationResult(IReadOnlyList<ValidationIssue> Issues)
{
    public bool IsValid => Issues.Count == 0;
}

public sealed record ValidationOptions(bool AllowExplicitRawUid = false);

public static partial class DiagnosticReportValidator
{
    public static ValidationResult Validate(DiagnosticReport report, ValidationOptions? options = null)
    {
        ArgumentNullException.ThrowIfNull(report);
        options ??= new ValidationOptions();
        var issues = new List<ValidationIssue>();

        if (!string.Equals(report.SchemaVersion, DiagnosticSchemaConstants.CurrentSchemaVersion, StringComparison.Ordinal))
        {
            issues.Add(new ValidationIssue(
                "schemaVersion",
                "UNSUPPORTED_SCHEMA_VERSION",
                $"Expected schemaVersion '{DiagnosticSchemaConstants.CurrentSchemaVersion}', got '{report.SchemaVersion}'."));
        }

        if (!string.Equals(report.ReportType, DiagnosticSchemaConstants.ReportType, StringComparison.Ordinal))
        {
            issues.Add(new ValidationIssue(
                "reportType",
                "INVALID_REPORT_TYPE",
                $"Expected reportType '{DiagnosticSchemaConstants.ReportType}', got '{report.ReportType}'."));
        }

        if (string.IsNullOrWhiteSpace(report.ScanId))
        {
            issues.Add(new ValidationIssue("scanId", "MISSING_SCAN_ID", "scanId must be non-empty."));
        }

        if (!UtcIsoRegex().IsMatch(report.CapturedAtUtc) ||
            !DateTimeOffset.TryParse(
                report.CapturedAtUtc,
                CultureInfo.InvariantCulture,
                DateTimeStyles.AssumeUniversal | DateTimeStyles.AdjustToUniversal,
                out _))
        {
            issues.Add(new ValidationIssue(
                "capturedAtUtc",
                "INVALID_UTC_TIMESTAMP",
                "capturedAtUtc must be a valid ISO-8601 UTC timestamp ending with 'Z'."));
        }

        ValidateEnum(report.Platform, DiagnosticSchemaConstants.AllowedPlatforms, "platform", issues);
        if (string.IsNullOrWhiteSpace(report.AppVersion))
        {
            issues.Add(new ValidationIssue("appVersion", "MISSING_APP_VERSION", "appVersion must be non-empty."));
        }

        if (string.IsNullOrWhiteSpace(report.Host.OsName))
        {
            issues.Add(new ValidationIssue("host.osName", "MISSING_OS_NAME", "host.osName must be non-empty."));
        }

        if (string.IsNullOrWhiteSpace(report.Host.OsVersion))
        {
            issues.Add(new ValidationIssue("host.osVersion", "MISSING_OS_VERSION", "host.osVersion must be non-empty."));
        }

        ValidateEnum(report.Reader.Source, DiagnosticSchemaConstants.AllowedReaderSources, "reader.source", issues);
        ValidateEnum(report.Reader.ConnectionMode, DiagnosticSchemaConstants.AllowedConnectionModes, "reader.connectionMode", issues);
        ValidateEnum(report.NfcState.PcscServiceStatus, DiagnosticSchemaConstants.AllowedPcscStatuses, "nfcState.pcscServiceStatus", issues);
        ValidateEnum(report.NfcState.ScanMode, DiagnosticSchemaConstants.AllowedScanModes, "nfcState.scanMode", issues);
        ValidateEnum(report.Ndef.Status, DiagnosticSchemaConstants.AllowedNdefStatuses, "ndef.status", issues);
        ValidateEnum(report.CompatibilityAssessment.Status, DiagnosticSchemaConstants.AllowedCompatibilityStatuses, "compatibilityAssessment.status", issues);
        ValidateEnum(report.AuthorizationContext.Mode, DiagnosticSchemaConstants.AllowedAuthorizationModes, "authorizationContext.mode", issues);

        // Privacy defaults: raw UID must be excluded by default and never populated when rawUidIncluded is false.
        if (!report.Card.RawUidIncluded && !string.IsNullOrEmpty(report.Card.RawUid))
        {
            issues.Add(new ValidationIssue(
                "card.rawUid",
                "PRIVACY_RAW_UID_LEAK",
                "card.rawUid must be null when card.rawUidIncluded is false."));
        }

        if (!options.AllowExplicitRawUid && (report.Card.RawUidIncluded || !string.IsNullOrEmpty(report.Card.RawUid)))
        {
            issues.Add(new ValidationIssue(
                "card.rawUidIncluded",
                "PRIVACY_DEFAULT_VIOLATION",
                "Raw UID is prohibited under the default privacy policy."));
        }

        if (report.Card.UidByteLength is < 0 or > 32)
        {
            issues.Add(new ValidationIssue(
                "card.uidByteLength",
                "INVALID_UID_LENGTH",
                "card.uidByteLength must be between 0 and 32."));
        }

        if (report.Card.CardDetected && report.Card.UidByteLength is > 0)
        {
            if (!UidMasker.IsProperlyMasked(report.Card.UidMasked, report.Card.UidByteLength))
            {
                issues.Add(new ValidationIssue(
                    "card.uidMasked",
                    "INVALID_MASKED_UID",
                    "card.uidMasked must mask trailing UID bytes (e.g., C2:A6:••:••) and match uidByteLength."));
            }
        }

        // Check forbidden metadata keys (secrets, PII, fabricated balances/expiry).
        foreach (string key in report.Card.PublicMetadata.AdditionalObservedFields.Keys)
        {
            string normalized = NormalizeKey(key);
            foreach (string token in DiagnosticSchemaConstants.ForbiddenMetadataTokens)
            {
                if (normalized.Contains(token, StringComparison.Ordinal))
                {
                    issues.Add(new ValidationIssue(
                        $"card.publicMetadata.additionalObservedFields.{key}",
                        "FORBIDDEN_METADATA_KEY",
                        $"Metadata key '{key}' violates privacy/non-inference rules (matched forbidden token '{token}')."));
                    break;
                }
            }
        }

        // Security and read-only boundary checks.
        for (int i = 0; i < report.ReadOperationsPerformed.Count; i++)
        {
            DocumentedReadOperation op = report.ReadOperationsPerformed[i];
            if (op.ProtectedAccessAttempted)
            {
                issues.Add(new ValidationIssue(
                    $"readOperationsPerformed[{i}].protectedAccessAttempted",
                    "SECURITY_PROTECTED_ACCESS_FORBIDDEN",
                    "Protected memory access must never be attempted."));
            }

            if (report.AuthorizationContext.Mode == "read_only_inspection" && op.WriteAttempted)
            {
                issues.Add(new ValidationIssue(
                    $"readOperationsPerformed[{i}].writeAttempted",
                    "SECURITY_WRITE_FORBIDDEN",
                    "Writes must never be attempted in read_only_inspection mode."));
            }
        }

        if (report.CompatibilityAssessment.ProtectedContentAccessible)
        {
            issues.Add(new ValidationIssue(
                "compatibilityAssessment.protectedContentAccessible",
                "INVALID_PROTECTED_ACCESS_CLAIM",
                "protectedContentAccessible must remain false."));
        }

        foreach (DiagnosticNotice notice in report.ErrorsAndLimitations)
        {
            ValidateEnum(notice.Severity, DiagnosticSchemaConstants.AllowedNoticeSeverities, "errorsAndLimitations.severity", issues);
        }

        if (string.IsNullOrWhiteSpace(report.CompatibilityAssessment.Summary))
        {
            issues.Add(new ValidationIssue(
                "compatibilityAssessment.summary",
                "MISSING_SUMMARY",
                "compatibilityAssessment.summary must be non-empty."));
        }

        if (string.IsNullOrWhiteSpace(report.AuthorizationContext.Disclaimer))
        {
            issues.Add(new ValidationIssue(
                "authorizationContext.disclaimer",
                "MISSING_DISCLAIMER",
                "authorizationContext.disclaimer must be non-empty."));
        }

        return new ValidationResult(issues);
    }

    private static void ValidateEnum(string value, IReadOnlySet<string> allowed, string field, List<ValidationIssue> issues)
    {
        if (!allowed.Contains(value))
        {
            issues.Add(new ValidationIssue(field, "INVALID_ENUM_VALUE", $"Value '{value}' is not allowed for '{field}'."));
        }
    }

    private static string NormalizeKey(string key) =>
        new(key.Where(char.IsLetterOrDigit).Select(char.ToLowerInvariant).ToArray());

    [GeneratedRegex(@"^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d{1,9})?Z$", RegexOptions.CultureInvariant)]
    private static partial Regex UtcIsoRegex();
}
