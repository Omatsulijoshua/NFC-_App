using System.Text.RegularExpressions;

namespace NfcWorkbench.Core.DiagnosticSchema;

public static partial class UidMasker
{
    public const string MaskToken = "••";

    public static string Mask(ReadOnlySpan<byte> uidBytes)
    {
        if (uidBytes.IsEmpty)
        {
            return string.Empty;
        }

        int visibleCount = uidBytes.Length switch
        {
            1 => 0,
            2 => 1,
            _ => 2
        };

        var parts = new string[uidBytes.Length];
        for (int i = 0; i < uidBytes.Length; i++)
        {
            parts[i] = i < visibleCount ? uidBytes[i].ToString("X2") : MaskToken;
        }

        return string.Join(':', parts);
    }

    public static string MaskHex(string rawHex)
    {
        ArgumentNullException.ThrowIfNull(rawHex);
        string cleaned = rawHex.Replace(":", "", StringComparison.Ordinal)
                               .Replace("-", "", StringComparison.Ordinal)
                               .Replace(" ", "", StringComparison.Ordinal)
                               .Trim();

        if (cleaned.Length == 0)
        {
            return string.Empty;
        }

        if (cleaned.Length % 2 != 0)
        {
            throw new FormatException("Hex UID string must contain an even number of hex digits.");
        }

        byte[] bytes = Convert.FromHexString(cleaned);
        return Mask(bytes);
    }

    public static bool IsProperlyMasked(string? maskedUid, int? expectedByteLength = null)
    {
        if (string.IsNullOrWhiteSpace(maskedUid))
        {
            return false;
        }

        string[] segments = maskedUid.Split(':');
        if (expectedByteLength.HasValue && expectedByteLength.Value > 0 && segments.Length != expectedByteLength.Value)
        {
            return false;
        }

        int maskedCount = 0;
        foreach (string segment in segments)
        {
            if (segment == MaskToken)
            {
                maskedCount++;
            }
            else if (!HexByteRegex().IsMatch(segment))
            {
                return false;
            }
        }

        return maskedCount >= 1;
    }

    [GeneratedRegex("^[0-9A-F]{2}$", RegexOptions.CultureInvariant)]
    private static partial Regex HexByteRegex();
}
