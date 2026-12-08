using System.Text.Json;
using System.Text.Json.Nodes;
using NfcWorkbench.Core.DiagnosticSchema;
using Xunit;

namespace NfcWorkbench.Core.Tests;

public sealed class DiagnosticSchemaContractTests
{
    private static string ResolveFixturesDir()
    {
        DirectoryInfo? dir = new(AppContext.BaseDirectory);
        while (dir is not null)
        {
            string candidate = Path.Combine(dir.FullName, "shared-contracts", "diagnostic-schema", "fixtures");
            if (Directory.Exists(candidate))
            {
                return candidate;
            }

            dir = dir.Parent;
        }

        throw new DirectoryNotFoundException("Could not locate shared-contracts/diagnostic-schema/fixtures.");
    }

    private static string ReadFixture(string fileName) =>
        File.ReadAllText(Path.Combine(ResolveFixturesDir(), fileName));

    [Theory]
    [InlineData("android_iso14443a_readonly_tag.json")]
    [InlineData("windows_acr1552u_mock_pcsc_readonly.json")]
    [InlineData("android_blank_test_tag_ndef_readable.json")]
    public void ValidFixtures_Deserialize_Validate_And_RoundTrip_WithoutDataLoss(string fixtureName)
    {
        string rawJson = ReadFixture(fixtureName);

        (DiagnosticReport report, ValidationResult validation) =
            DiagnosticReportSerializer.DeserializeAndValidate(rawJson);

        Assert.True(validation.IsValid, string.Join("; ", validation.Issues.Select(i => $"{i.Field}:{i.Code}")));
        Assert.Equal(DiagnosticSchemaConstants.CurrentSchemaVersion, report.SchemaVersion);
        Assert.Equal(DiagnosticSchemaConstants.ReportType, report.ReportType);
        Assert.False(report.Card.RawUidIncluded);
        Assert.Null(report.Card.RawUid);

        string reserialized = DiagnosticReportSerializer.Serialize(report);
        JsonNode? originalNode = JsonNode.Parse(rawJson);
        JsonNode? roundTrippedNode = JsonNode.Parse(reserialized);
        Assert.True(JsonNode.DeepEquals(originalNode, roundTrippedNode));
    }

    [Fact]
    public void AndroidIso14443AFixture_PreservesObservedPublicMetadata()
    {
        string rawJson = ReadFixture("android_iso14443a_readonly_tag.json");
        DiagnosticReport report = DiagnosticReportSerializer.Deserialize(rawJson);

        Assert.Equal("android", report.Platform);
        Assert.Equal("SM-G950F", report.Host.DeviceModel);
        Assert.Equal(28, report.Host.ApiLevel);
        Assert.Equal("C2:A6:••:••", report.Card.UidMasked);
        Assert.Equal(4, report.Card.UidByteLength);
        Assert.Equal("0x0400", report.Card.PublicMetadata.AtqaHex);
        Assert.Equal("0x08", report.Card.PublicMetadata.SakHex);
        Assert.Equal(1024, report.Card.PublicMetadata.ReportedMemoryBytes);
        Assert.Equal(16, report.Card.PublicMetadata.ReportedSectorCount);
        Assert.Equal("ndef_formatable_no_public_ndef", report.Ndef.Status);
        Assert.False(report.CompatibilityAssessment.WriteEligibleInTestLab);
        Assert.False(report.CompatibilityAssessment.ProtectedContentAccessible);
        Assert.Equal("Reference ISO 14443-A Tag", report.Card.UserCardLabel);
    }

    [Fact]
    public void InvalidRawUidFixture_FailsPrivacyValidation()
    {
        string rawJson = ReadFixture("invalid_raw_uid_privacy_violation.json");
        (_, ValidationResult validation) = DiagnosticReportSerializer.DeserializeAndValidate(rawJson);

        Assert.False(validation.IsValid);
        Assert.Contains(validation.Issues, i => i.Code == "PRIVACY_RAW_UID_LEAK");
        Assert.Contains(validation.Issues, i => i.Code == "PRIVACY_DEFAULT_VIOLATION");
    }

    [Fact]
    public void InvalidSchemaVersionFixture_FailsVersionValidation()
    {
        string rawJson = ReadFixture("invalid_unsupported_schema_version.json");
        (_, ValidationResult validation) = DiagnosticReportSerializer.DeserializeAndValidate(rawJson);

        Assert.False(validation.IsValid);
        Assert.Contains(validation.Issues, i => i.Code == "UNSUPPORTED_SCHEMA_VERSION");
    }

    [Fact]
    public void InvalidForbiddenMetadataFixture_RejectsBalanceKeysAndPii()
    {
        string rawJson = ReadFixture("invalid_forbidden_metadata_keys.json");
        (_, ValidationResult validation) = DiagnosticReportSerializer.DeserializeAndValidate(rawJson);

        Assert.False(validation.IsValid);
        Assert.Equal(3, validation.Issues.Count(i => i.Code == "FORBIDDEN_METADATA_KEY"));
    }

    [Fact]
    public void Serializer_RefusesToSerialize_ReportWithRawUidUnderDefaultPrivacy()
    {
        string rawJson = ReadFixture("android_iso14443a_readonly_tag.json");
        DiagnosticReport baseReport = DiagnosticReportSerializer.Deserialize(rawJson);

        DiagnosticReport leakyReport = baseReport with
        {
            Card = baseReport.Card with
            {
                RawUidIncluded = true,
                RawUid = "C2:A6:1F:8B"
            }
        };

        Assert.Throws<InvalidOperationException>(() => DiagnosticReportSerializer.Serialize(leakyReport));
    }

    [Fact]
    public void Validator_RejectsProtectedAccessOrWriteInReadOnlyMode()
    {
        string rawJson = ReadFixture("android_iso14443a_readonly_tag.json");
        DiagnosticReport baseReport = DiagnosticReportSerializer.Deserialize(rawJson);

        DiagnosticReport unsafeReport = baseReport with
        {
            ReadOperationsPerformed =
            [
                new DocumentedReadOperation
                {
                    OperationId = "forbidden_op",
                    Description = "Unauthorized test",
                    StandardOrApi = "test",
                    Succeeded = false,
                    ProtectedAccessAttempted = true,
                    WriteAttempted = true
                }
            ]
        };

        ValidationResult validation = DiagnosticReportValidator.Validate(unsafeReport);
        Assert.False(validation.IsValid);
        Assert.Contains(validation.Issues, i => i.Code == "SECURITY_PROTECTED_ACCESS_FORBIDDEN");
        Assert.Contains(validation.Issues, i => i.Code == "SECURITY_WRITE_FORBIDDEN");
    }

    [Fact]
    public void Deserializer_RejectsUnknownProperties()
    {
        string rawJson = ReadFixture("android_iso14443a_readonly_tag.json");
        JsonObject root = JsonNode.Parse(rawJson)!.AsObject();
        root["unexpectedField"] = "drift";

        Assert.Throws<JsonException>(() => DiagnosticReportSerializer.Deserialize(root.ToJsonString()));
    }

    [Theory]
    [InlineData("C2A61F8B", "C2:A6:••:••")]
    [InlineData("04:A1:B2:C3:D4:E5:F6", "04:A1:••:••:••:••:••")]
    [InlineData("AA:BB", "AA:••")]
    [InlineData("AA", "••")]
    public void UidMasker_MasksTrailingBytesConsistently(string inputHex, string expectedMasked)
    {
        string masked = UidMasker.MaskHex(inputHex);
        Assert.Equal(expectedMasked, masked);
        Assert.True(UidMasker.IsProperlyMasked(masked));
    }

    [Fact]
    public void UidMasker_RejectsUnmaskedUid()
    {
        Assert.False(UidMasker.IsProperlyMasked("C2:A6:1F:8B", 4));
        Assert.True(UidMasker.IsProperlyMasked("C2:A6:••:••", 4));
    }
}
