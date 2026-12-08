namespace NfcWorkbench.Core.DiagnosticSchema;

public static class DiagnosticSchemaConstants
{
    public const string CurrentSchemaVersion = "1.0.0";
    public const string ReportType = "nfc_tag_diagnostic";

    public static readonly IReadOnlySet<string> AllowedPlatforms = new HashSet<string>(StringComparer.Ordinal)
    {
        "android",
        "windows"
    };

    public static readonly IReadOnlySet<string> AllowedReaderSources = new HashSet<string>(StringComparer.Ordinal)
    {
        "android_builtin_nfc",
        "windows_pcsc",
        "android_external_usb",
        "mock"
    };

    public static readonly IReadOnlySet<string> AllowedConnectionModes = new HashSet<string>(StringComparer.Ordinal)
    {
        "builtin",
        "usb_pcsc",
        "usb_otg",
        "bluetooth",
        "simulated",
        "none"
    };

    public static readonly IReadOnlySet<string> AllowedPcscStatuses = new HashSet<string>(StringComparer.Ordinal)
    {
        "running",
        "stopped",
        "unavailable",
        "not_applicable"
    };

    public static readonly IReadOnlySet<string> AllowedScanModes = new HashSet<string>(StringComparer.Ordinal)
    {
        "foreground_reader_mode",
        "pcsc_session",
        "simulated",
        "unavailable"
    };

    public static readonly IReadOnlySet<string> AllowedNdefStatuses = new HashSet<string>(StringComparer.Ordinal)
    {
        "readable",
        "empty",
        "ndef_formatable_no_public_ndef",
        "not_supported",
        "not_attempted",
        "error"
    };

    public static readonly IReadOnlySet<string> AllowedNoticeSeverities = new HashSet<string>(StringComparer.Ordinal)
    {
        "info",
        "warning",
        "error"
    };

    public static readonly IReadOnlySet<string> AllowedCompatibilityStatuses = new HashSet<string>(StringComparer.Ordinal)
    {
        "detected_public_metadata_only",
        "ndef_readable",
        "blank_test_tag_candidate",
        "read_only_locked",
        "unsupported_or_no_card",
        "error"
    };

    public static readonly IReadOnlySet<string> AllowedAuthorizationModes = new HashSet<string>(StringComparer.Ordinal)
    {
        "read_only_inspection",
        "ndef_write_verified",
        "ndef_erase_verified",
        "ndef_lock_verified"
    };

    public static readonly IReadOnlyList<string> ForbiddenMetadataTokens =
    [
        "balance",
        "credit",
        "expiry",
        "owner",
        "cardholder",
        "phone",
        "address",
        "keya",
        "keyb",
        "sectorkey",
        "samkey",
        "privatekey",
        "secret",
        "password",
        "credential",
        "paystack",
        "pin"
    ];
}
