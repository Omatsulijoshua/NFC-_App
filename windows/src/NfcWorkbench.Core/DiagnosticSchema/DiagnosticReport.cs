using System.Text.Json.Serialization;

namespace NfcWorkbench.Core.DiagnosticSchema;

public sealed record DiagnosticReport
{
    [JsonPropertyName("schemaVersion")]
    public required string SchemaVersion { get; init; }

    [JsonPropertyName("reportType")]
    public required string ReportType { get; init; }

    [JsonPropertyName("scanId")]
    public required string ScanId { get; init; }

    [JsonPropertyName("capturedAtUtc")]
    public required string CapturedAtUtc { get; init; }

    [JsonPropertyName("platform")]
    public required string Platform { get; init; }

    [JsonPropertyName("appVersion")]
    public required string AppVersion { get; init; }

    [JsonPropertyName("host")]
    public required HostDetails Host { get; init; }

    [JsonPropertyName("reader")]
    public required ReaderDetails Reader { get; init; }

    [JsonPropertyName("nfcState")]
    public required NfcAvailabilityState NfcState { get; init; }

    [JsonPropertyName("card")]
    public required ObservedCardDetails Card { get; init; }

    [JsonPropertyName("ndef")]
    public required NdefInspectionResult Ndef { get; init; }

    [JsonPropertyName("readOperationsPerformed")]
    public required IReadOnlyList<DocumentedReadOperation> ReadOperationsPerformed { get; init; }

    [JsonPropertyName("errorsAndLimitations")]
    public required IReadOnlyList<DiagnosticNotice> ErrorsAndLimitations { get; init; }

    [JsonPropertyName("compatibilityAssessment")]
    public required CompatibilityAssessment CompatibilityAssessment { get; init; }

    [JsonPropertyName("authorizationContext")]
    public required AuthorizationContext AuthorizationContext { get; init; }
}

public sealed record HostDetails
{
    [JsonPropertyName("osName")]
    public required string OsName { get; init; }

    [JsonPropertyName("osVersion")]
    public required string OsVersion { get; init; }

    [JsonPropertyName("apiLevel")]
    public int? ApiLevel { get; init; }

    [JsonPropertyName("deviceManufacturer")]
    public string? DeviceManufacturer { get; init; }

    [JsonPropertyName("deviceModel")]
    public string? DeviceModel { get; init; }

    [JsonPropertyName("architecture")]
    public string? Architecture { get; init; }
}

public sealed record ReaderDetails
{
    [JsonPropertyName("source")]
    public required string Source { get; init; }

    [JsonPropertyName("readerName")]
    public string? ReaderName { get; init; }

    [JsonPropertyName("readerModel")]
    public string? ReaderModel { get; init; }

    [JsonPropertyName("firmwareVersion")]
    public string? FirmwareVersion { get; init; }

    [JsonPropertyName("connectionMode")]
    public required string ConnectionMode { get; init; }

    [JsonPropertyName("isConnected")]
    public required bool IsConnected { get; init; }
}

public sealed record NfcAvailabilityState
{
    [JsonPropertyName("hardwareSupported")]
    public required bool HardwareSupported { get; init; }

    [JsonPropertyName("enabled")]
    public required bool Enabled { get; init; }

    [JsonPropertyName("pcscServiceStatus")]
    public required string PcscServiceStatus { get; init; }

    [JsonPropertyName("scanMode")]
    public required string ScanMode { get; init; }
}

public sealed record ObservedCardDetails
{
    [JsonPropertyName("cardDetected")]
    public required bool CardDetected { get; init; }

    [JsonPropertyName("uidMasked")]
    public string? UidMasked { get; init; }

    [JsonPropertyName("uidByteLength")]
    public int? UidByteLength { get; init; }

    [JsonPropertyName("rawUidIncluded")]
    public bool RawUidIncluded { get; init; } = false;

    [JsonPropertyName("rawUid")]
    public string? RawUid { get; init; }

    [JsonPropertyName("userCardLabel")]
    public string? UserCardLabel { get; init; }

    [JsonPropertyName("technologies")]
    public required IReadOnlyList<string> Technologies { get; init; }

    [JsonPropertyName("publicMetadata")]
    public required ObservedPublicMetadata PublicMetadata { get; init; }
}

public sealed record ObservedPublicMetadata
{
    [JsonPropertyName("atqaHex")]
    public string? AtqaHex { get; init; }

    [JsonPropertyName("sakHex")]
    public string? SakHex { get; init; }

    [JsonPropertyName("atrHex")]
    public string? AtrHex { get; init; }

    [JsonPropertyName("protocol")]
    public string? Protocol { get; init; }

    [JsonPropertyName("reportedMemoryBytes")]
    public int? ReportedMemoryBytes { get; init; }

    [JsonPropertyName("reportedSectorCount")]
    public int? ReportedSectorCount { get; init; }

    [JsonPropertyName("historicalBytesHex")]
    public string? HistoricalBytesHex { get; init; }

    [JsonPropertyName("additionalObservedFields")]
    public IReadOnlyDictionary<string, string> AdditionalObservedFields { get; init; } =
        new Dictionary<string, string>(StringComparer.Ordinal);
}

public sealed record NdefInspectionResult
{
    [JsonPropertyName("status")]
    public required string Status { get; init; }

    [JsonPropertyName("isWritableFlag")]
    public bool? IsWritableFlag { get; init; }

    [JsonPropertyName("maxSizeBytes")]
    public int? MaxSizeBytes { get; init; }

    [JsonPropertyName("records")]
    public required IReadOnlyList<NdefRecordSummary> Records { get; init; }
}

public sealed record NdefRecordSummary
{
    [JsonPropertyName("tnf")]
    public required string Tnf { get; init; }

    [JsonPropertyName("type")]
    public required string Type { get; init; }

    [JsonPropertyName("id")]
    public string? Id { get; init; }

    [JsonPropertyName("payloadByteLength")]
    public required int PayloadByteLength { get; init; }

    [JsonPropertyName("decodedPreview")]
    public string? DecodedPreview { get; init; }

    [JsonPropertyName("languageCode")]
    public string? LanguageCode { get; init; }
}

public sealed record DocumentedReadOperation
{
    [JsonPropertyName("operationId")]
    public required string OperationId { get; init; }

    [JsonPropertyName("description")]
    public required string Description { get; init; }

    [JsonPropertyName("standardOrApi")]
    public required string StandardOrApi { get; init; }

    [JsonPropertyName("succeeded")]
    public required bool Succeeded { get; init; }

    [JsonPropertyName("protectedAccessAttempted")]
    public required bool ProtectedAccessAttempted { get; init; }

    [JsonPropertyName("writeAttempted")]
    public required bool WriteAttempted { get; init; }
}

public sealed record DiagnosticNotice
{
    [JsonPropertyName("code")]
    public required string Code { get; init; }

    [JsonPropertyName("severity")]
    public required string Severity { get; init; }

    [JsonPropertyName("message")]
    public required string Message { get; init; }
}

public sealed record CompatibilityAssessment
{
    [JsonPropertyName("status")]
    public required string Status { get; init; }

    [JsonPropertyName("cardDetectionSucceeded")]
    public required bool CardDetectionSucceeded { get; init; }

    [JsonPropertyName("publicContentReadable")]
    public required bool PublicContentReadable { get; init; }

    [JsonPropertyName("protectedContentAccessible")]
    public required bool ProtectedContentAccessible { get; init; }

    [JsonPropertyName("writeEligibleInTestLab")]
    public required bool WriteEligibleInTestLab { get; init; }

    [JsonPropertyName("summary")]
    public required string Summary { get; init; }

    [JsonPropertyName("observedBasis")]
    public required IReadOnlyList<string> ObservedBasis { get; init; }
}

public sealed record AuthorizationContext
{
    [JsonPropertyName("mode")]
    public required string Mode { get; init; }

    [JsonPropertyName("operatorAuthorized")]
    public required bool OperatorAuthorized { get; init; }

    [JsonPropertyName("disclaimer")]
    public required string Disclaimer { get; init; }
}
