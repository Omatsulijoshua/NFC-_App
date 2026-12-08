using System.Text.Encodings.Web;
using System.Text.Json;
using System.Text.Json.Serialization;

namespace NfcWorkbench.Core.DiagnosticSchema;

public static class DiagnosticReportSerializer
{
    public static readonly JsonSerializerOptions DefaultOptions = new()
    {
        WriteIndented = true,
        Encoder = JavaScriptEncoder.UnsafeRelaxedJsonEscaping,
        PropertyNameCaseInsensitive = false,
        UnmappedMemberHandling = JsonUnmappedMemberHandling.Disallow
    };

    public static string Serialize(DiagnosticReport report, ValidationOptions? validationOptions = null)
    {
        ValidationResult validation = DiagnosticReportValidator.Validate(report, validationOptions);
        if (!validation.IsValid)
        {
            string details = string.Join("; ", validation.Issues.Select(i => $"{i.Field}: {i.Code} ({i.Message})"));
            throw new InvalidOperationException($"Cannot serialize invalid diagnostic report: {details}");
        }

        return JsonSerializer.Serialize(report, DefaultOptions);
    }

    public static DiagnosticReport Deserialize(string json)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(json);
        return JsonSerializer.Deserialize<DiagnosticReport>(json, DefaultOptions)
               ?? throw new JsonException("Deserialized DiagnosticReport was null.");
    }

    public static (DiagnosticReport Report, ValidationResult Validation) DeserializeAndValidate(
        string json,
        ValidationOptions? options = null)
    {
        DiagnosticReport report = Deserialize(json);
        ValidationResult validation = DiagnosticReportValidator.Validate(report, options);
        return (report, validation);
    }
}
