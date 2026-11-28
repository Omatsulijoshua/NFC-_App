package com.nfcbusinspector.security

/**
 * Central policy definitions ensuring truthful distinction between observed RF technologies,
 * publicly readable data, issuer-authorized data, and unsupported features, plus log/crash redaction.
 */
object SensitiveDataPolicy {

    const val PROTECTED_TRANSIT_DATA_NOTICE =
        "Fare balance, trip history, account identifiers, and protected application sectors require " +
            "official transport-operator cryptographic authorization and specification. " +
            "This app operates strictly read-only and does not inspect or guess protected contents."

    const val UID_NOT_ACCOUNT_NOTICE =
        "An anti-collision UID is an RF protocol identifier (and may be randomized on each tap). " +
            "It is not a transit account number or proof that card balance is readable."

    const val RAW_UID_OPT_IN_WARNING =
        "Only enable raw identifier storage for blank or developer-owned test tags in controlled " +
            "experiments. Never store or share raw identifiers from personal or third-party transport cards."

    // Matches colon-separated hex sequences of 4 or more bytes (e.g. 04:A2:5C:91 or 04:A2:5C:91:33:80:12)
    private val COLON_HEX_UID_REGEX = Regex("""\b([0-9A-Fa-f]{2}:){3,}[0-9A-Fa-f]{2}\b""")

    /**
     * Redacts any unmasked multi-byte colon-separated hex identifiers from diagnostic strings
     * so raw UIDs or byte payloads never appear in normal logs or crash reports.
     */
    fun sanitizeForLoggingOrCrashReport(message: String?): String {
        if (message.isNullOrBlank()) return ""
        return COLON_HEX_UID_REGEX.replace(message) { matchResult ->
            IdentifierMasker.maskUidHex(matchResult.value)
        }
    }
}
