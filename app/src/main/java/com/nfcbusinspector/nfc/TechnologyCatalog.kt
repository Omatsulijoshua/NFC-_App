package com.nfcbusinspector.nfc

/**
 * Maps Android NFC TagTechnology class names to clear, plain-language developer descriptions.
 */
object TechnologyCatalog {

    private data class TechEntry(
        val shortName: String,
        val description: String,
        val isOptional: Boolean = false
    )

    private val entries = mapOf(
        "android.nfc.tech.NfcA" to TechEntry(
            shortName = "NFC-A (ISO 14443-3A)",
            description = "13.56 MHz Type A anti-collision and framing layer used by DESFire, Ultralight, NTAG, and MIFARE cards."
        ),
        "android.nfc.tech.NfcB" to TechEntry(
            shortName = "NFC-B (ISO 14443-3B)",
            description = "13.56 MHz Type B anti-collision and framing layer used by Calypso transit cards and some e-IDs."
        ),
        "android.nfc.tech.NfcF" to TechEntry(
            shortName = "NFC-F (JIS X 6319-4 / FeliCa)",
            description = "High-speed Sony FeliCa framing layer used by transit systems such as Suica, PASMO, and Octopus."
        ),
        "android.nfc.tech.NfcV" to TechEntry(
            shortName = "NFC-V (ISO 15693)",
            description = "Vicinity card standard used for longer-range access, library, and event passes."
        ),
        "android.nfc.tech.IsoDep" to TechEntry(
            shortName = "ISO-DEP (ISO 14443-4)",
            description = "Smart-card APDU command transport layer used by secure transit cards (MIFARE DESFire, Calypso, CIPURSE, EMV). Protected applications require issuer keys."
        ),
        "android.nfc.tech.Ndef" to TechEntry(
            shortName = "NDEF (NFC Forum Data)",
            description = "Standardized NFC Data Exchange Format containing publicly readable records (text, URLs, MIME data)."
        ),
        "android.nfc.tech.NdefFormatable" to TechEntry(
            shortName = "NDEF Formatable",
            description = "Blank or unformatted tag that can be formatted to store NFC Forum NDEF records."
        ),
        "android.nfc.tech.MifareClassic" to TechEntry(
            shortName = "MIFARE Classic (Optional API)",
            description = "Vendor-specific NXP Crypto1 sector protocol. Support depends on the phone's NFC chipset; reading transit sectors requires issuer keys.",
            isOptional = true
        ),
        "android.nfc.tech.MifareUltralight" to TechEntry(
            shortName = "MIFARE Ultralight (Optional API)",
            description = "Low-cost NXP ticket/tag family often used for limited-use paper transit tickets and NTAG test tags.",
            isOptional = true
        )
    )

    fun describe(qualifiedName: String): DetectedTechnologyInfo {
        val entry = entries[qualifiedName]
        return if (entry != null) {
            DetectedTechnologyInfo(
                qualifiedName = qualifiedName,
                shortName = entry.shortName,
                standardDescription = entry.description,
                isOptionalDeviceSpecific = entry.isOptional
            )
        } else {
            val fallbackShort = qualifiedName.substringAfterLast('.')
            DetectedTechnologyInfo(
                qualifiedName = qualifiedName,
                shortName = fallbackShort,
                standardDescription = "Unrecognized or vendor-specific Android TagTechnology ($qualifiedName).",
                isOptionalDeviceSpecific = true
            )
        }
    }
}
