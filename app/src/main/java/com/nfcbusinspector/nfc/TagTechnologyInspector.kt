package com.nfcbusinspector.nfc

import android.nfc.Tag
import android.nfc.TagLostException
import android.nfc.tech.IsoDep
import android.nfc.tech.MifareClassic
import android.nfc.tech.MifareUltralight
import android.nfc.tech.NfcA
import android.nfc.tech.NfcB
import android.nfc.tech.NfcF
import android.nfc.tech.NfcV
import android.nfc.tech.TagTechnology
import com.nfcbusinspector.security.IdentifierMasker
import com.nfcbusinspector.security.SensitiveDataPolicy
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure data snapshot of an observed NFC tag's public properties so inspection logic
 * can be unit-tested deterministically across every technology and error condition.
 */
data class RawTagSnapshot(
    val uidBytes: ByteArray?,
    val techList: List<String>,
    val nfcAAtqa: ByteArray? = null,
    val nfcASak: Short? = null,
    val nfcBAppData: ByteArray? = null,
    val nfcBProtocolInfo: ByteArray? = null,
    val nfcFSystemCode: ByteArray? = null,
    val nfcFManufacturer: ByteArray? = null,
    val nfcVDsfId: Byte? = null,
    val nfcVResponseFlags: Byte? = null,
    val isoDepHistoricalBytes: ByteArray? = null,
    val isoDepHiLayerResponse: ByteArray? = null,
    val mifareClassicTypeDescription: String? = null,
    val mifareClassicSizeBytes: Int? = null,
    val mifareClassicSectorCount: Int? = null,
    val mifareUltralightTypeDescription: String? = null,
    val ndefOutcome: NdefReadOutcome = NdefReadOutcome(isNdefPresent = false),
    val connectionError: String? = null,
    val wasTagLost: Boolean = false
)

/**
 * Safely inspects an Android [Tag] in read-only mode.
 *
 * Rules enforced:
 * - Never sends undocumented APDU commands or guesses application identifiers (AIDs).
 * - Never attempts MIFARE Classic key guessing, sector authentication, or protected memory reads.
 * - Never assumes a card is a MIFARE card merely because it operates at 13.56 MHz (`NfcA`).
 * - Always closes any opened [TagTechnology] connection inside a `finally` block.
 * - Masks the UID by default (`04:A2:••:••`) and holds raw UID in memory only.
 */
@Singleton
class TagTechnologyInspector @Inject constructor(
    private val ndefReader: NdefReader
) {

    fun inspectTag(
        tag: Tag,
        scanId: String = UUID.randomUUID().toString(),
        timestampMillis: Long = System.currentTimeMillis()
    ): CardScanResult {
        val snapshot = extractSnapshotFromAndroidTag(tag)
        return buildScanResult(
            snapshot = snapshot,
            scanId = scanId,
            timestampMillis = timestampMillis
        )
    }

    fun buildScanResult(
        snapshot: RawTagSnapshot,
        scanId: String = UUID.randomUUID().toString(),
        timestampMillis: Long = System.currentTimeMillis()
    ): CardScanResult {
        val uidBytes = snapshot.uidBytes
        val maskedUid = IdentifierMasker.maskUidBytes(uidBytes)
        val rawUidInMemory = IdentifierMasker.formatRawUidBytes(uidBytes)
        val uidLength = uidBytes?.size ?: 0
        val isRandomUid = uidBytes != null && uidBytes.size == 4 && (uidBytes[0].toInt() and 0xFF) == 0x08

        val techInfos = snapshot.techList.map(TechnologyCatalog::describe)
        val metadata = linkedMapOf<String, String>()
        val authNotes = mutableListOf<String>()
        val unknownNotes = mutableListOf<String>()

        if (techInfos.isNotEmpty()) {
            metadata["Exposed Technology List"] = techInfos.joinToString(", ") { it.shortName }
        }
        metadata["UID Length"] = if (uidLength > 0) "$uidLength bytes" else "Not reported"
        if (isRandomUid) {
            metadata["UID Type"] = "4-byte Random Anti-Collision ID (0x08 prefix)"
        }

        // NFC-A (ISO/IEC 14443-3A)
        if ("android.nfc.tech.NfcA" in snapshot.techList) {
            snapshot.nfcAAtqa?.takeIf { it.isNotEmpty() }?.let { atqa ->
                metadata["NFC-A ATQA"] = formatHexBytes(atqa)
            }
            snapshot.nfcASak?.let { sak ->
                val sakInt = sak.toInt() and 0xFF
                val sakCompliance = describeSakStandardCompliance(sakInt)
                metadata["NFC-A SAK"] = "0x%02X (%s)".format(sakInt, sakCompliance)
            }
            unknownNotes.add(
                "Operating at 13.56 MHz (NFC-A / ISO 14443-3A) does not imply the card is a MIFARE card; " +
                    "many non-MIFARE smart cards share the ISO 14443-3A anti-collision layer."
            )
        }

        // NFC-B (ISO/IEC 14443-3B)
        if ("android.nfc.tech.NfcB" in snapshot.techList) {
            snapshot.nfcBAppData?.takeIf { it.isNotEmpty() }?.let { appData ->
                metadata["NFC-B Application Data"] = formatHexBytes(appData)
            }
            snapshot.nfcBProtocolInfo?.takeIf { it.isNotEmpty() }?.let { protoInfo ->
                metadata["NFC-B Protocol Info"] = formatHexBytes(protoInfo)
            }
        }

        // NFC-F (JIS X 6319-4 / FeliCa)
        if ("android.nfc.tech.NfcF" in snapshot.techList) {
            snapshot.nfcFSystemCode?.takeIf { it.isNotEmpty() }?.let { sysCode ->
                metadata["NFC-F System Code"] = formatHexBytes(sysCode)
            }
            snapshot.nfcFManufacturer?.takeIf { it.isNotEmpty() }?.let { pmm ->
                metadata["NFC-F Manufacturer (PMm)"] = formatHexBytes(pmm)
            }
            authNotes.add(
                "NFC-F (JIS X 6319-4 / FeliCa) service codes and encrypted purse files require operator specification and mutual authentication."
            )
        }

        // NFC-V (ISO/IEC 15693)
        if ("android.nfc.tech.NfcV" in snapshot.techList) {
            snapshot.nfcVDsfId?.let { dsfId ->
                metadata["NFC-V DSFID"] = "0x%02X".format(dsfId.toInt() and 0xFF)
            }
            snapshot.nfcVResponseFlags?.let { flags ->
                metadata["NFC-V Response Flags"] = "0x%02X".format(flags.toInt() and 0xFF)
            }
        }

        // ISO-DEP (ISO/IEC 14443-4)
        if ("android.nfc.tech.IsoDep" in snapshot.techList) {
            metadata["ISO-DEP (ISO 14443-4)"] = "Available (APDU command transport supported)"
            snapshot.isoDepHistoricalBytes?.takeIf { it.isNotEmpty() }?.let { hist ->
                metadata["ISO-DEP Historical Bytes"] = formatHexBytes(hist)
            }
            snapshot.isoDepHiLayerResponse?.takeIf { it.isNotEmpty() }?.let { hiLayer ->
                metadata["ISO-DEP Hi-Layer Response"] = formatHexBytes(hiLayer)
            }
            authNotes.add(
                "ISO-DEP detected: No APDU commands or application identifiers (AIDs) were guessed or sent. " +
                    "Inspecting transit applications (such as DESFire, Calypso, CIPURSE, or EMV files) requires documented operator credentials."
            )
        }

        // Optional MIFARE Classic
        if ("android.nfc.tech.MifareClassic" in snapshot.techList) {
            metadata["MIFARE Classic API"] = "Exposed by this Android device"
            snapshot.mifareClassicTypeDescription?.let {
                metadata["MIFARE Classic Type"] = it
            }
            if (snapshot.mifareClassicSizeBytes != null && snapshot.mifareClassicSectorCount != null) {
                metadata["MIFARE Classic Geometry"] =
                    "${snapshot.mifareClassicSizeBytes} bytes (${snapshot.mifareClassicSectorCount} sectors)"
            }
            authNotes.add(
                "MIFARE Classic sectors require sector-specific cryptographic keys (Key A / Key B). " +
                    "This app never performs key guessing, default-key attacks, or protected sector reads."
            )
        }

        // Optional MIFARE Ultralight
        if ("android.nfc.tech.MifareUltralight" in snapshot.techList) {
            metadata["MIFARE Ultralight API"] =
                snapshot.mifareUltralightTypeDescription ?: "Exposed by this Android device"
        }

        // NDEF support
        val ndefOutcome = snapshot.ndefOutcome
        if (ndefOutcome.isNdefPresent) {
            metadata["NDEF Support"] = "Present (${ndefOutcome.tagForumType ?: "NFC Forum NDEF"})"
            ndefOutcome.maxCapacityBytes?.let { cap ->
                metadata["NDEF Capacity"] = "$cap bytes"
            }
            ndefOutcome.isWritable?.let { writable ->
                metadata["NDEF Access Mode"] = if (writable) "Read / Write" else "Read-Only"
            }
        } else if ("android.nfc.tech.NdefFormatable" in snapshot.techList) {
            metadata["NDEF Support"] = "Unformatted (NdefFormatable present)"
        } else {
            metadata["NDEF Support"] = "Not present (Card does not expose public NDEF records)"
        }

        authNotes.add(SensitiveDataPolicy.PROTECTED_TRANSIT_DATA_NOTICE)
        unknownNotes.add(
            "Stored fare balance, pass expiration, and account association cannot be determined from unauthenticated RF metadata (and may be stored server-side)."
        )

        val combinedError = listOfNotNull(snapshot.connectionError, ndefOutcome.errorDetail)
            .joinToString(" ")
            .takeIf { it.isNotBlank() }

        val outcomeStatus = when {
            snapshot.wasTagLost || ndefOutcome.wasTagLost || combinedError != null ->
                ScanOutcomeStatus.SCAN_ERROR
            snapshot.techList.isEmpty() ->
                ScanOutcomeStatus.UNSUPPORTED_TECHNOLOGY
            ndefOutcome.isNdefPresent && ndefOutcome.decodedRecords.isNotEmpty() ->
                ScanOutcomeStatus.PUBLIC_NDEF_READABLE
            else ->
                ScanOutcomeStatus.TECHNOLOGY_IDENTIFIED_PROTECTED_NOT_INSPECTED
        }

        return CardScanResult(
            scanId = scanId,
            timestampMillis = timestampMillis,
            maskedUid = maskedUid,
            rawUidInMemoryOnly = rawUidInMemory,
            uidByteCount = uidLength,
            isLikelyRandomUid = isRandomUid,
            detectedTechnologies = techInfos,
            publicMetadata = metadata,
            ndefRecordsSummary = ndefOutcome.decodedRecords,
            outcomeStatus = outcomeStatus,
            authorizationRequiredNotes = authNotes.distinct(),
            unknownOrUnsupportedNotes = unknownNotes.distinct(),
            errorDetails = combinedError
        )
    }

    private fun extractSnapshotFromAndroidTag(tag: Tag): RawTagSnapshot {
        val uidBytes = runCatching { tag.id }.getOrNull()
        val techList = runCatching { tag.techList?.toList().orEmpty() }.getOrDefault(emptyList())

        var nfcAAtqa: ByteArray? = null
        var nfcASak: Short? = null
        var nfcBAppData: ByteArray? = null
        var nfcBProtocolInfo: ByteArray? = null
        var nfcFSystemCode: ByteArray? = null
        var nfcFManufacturer: ByteArray? = null
        var nfcVDsfId: Byte? = null
        var nfcVResponseFlags: Byte? = null
        var isoDepHistoricalBytes: ByteArray? = null
        var isoDepHiLayerResponse: ByteArray? = null
        var mifareClassicType: String? = null
        var mifareClassicSize: Int? = null
        var mifareClassicSectors: Int? = null
        var mifareUltralightType: String? = null
        var connectionError: String? = null
        var wasTagLost = false

        if ("android.nfc.tech.NfcA" in techList) {
            val nfcA = runCatching { NfcA.get(tag) }.getOrNull()
            if (nfcA != null) {
                nfcAAtqa = runCatching { nfcA.atqa }.getOrNull()
                nfcASak = runCatching { nfcA.sak }.getOrNull()
                verifyConnectionSafely(nfcA, "NFC-A") { lost, err ->
                    if (lost) wasTagLost = true
                    if (err != null && connectionError == null) connectionError = err
                }
            }
        }

        if ("android.nfc.tech.NfcB" in techList) {
            val nfcB = runCatching { NfcB.get(tag) }.getOrNull()
            if (nfcB != null) {
                nfcBAppData = runCatching { nfcB.applicationData }.getOrNull()
                nfcBProtocolInfo = runCatching { nfcB.protocolInfo }.getOrNull()
            }
        }

        if ("android.nfc.tech.NfcF" in techList) {
            val nfcF = runCatching { NfcF.get(tag) }.getOrNull()
            if (nfcF != null) {
                nfcFSystemCode = runCatching { nfcF.systemCode }.getOrNull()
                nfcFManufacturer = runCatching { nfcF.manufacturer }.getOrNull()
            }
        }

        if ("android.nfc.tech.NfcV" in techList) {
            val nfcV = runCatching { NfcV.get(tag) }.getOrNull()
            if (nfcV != null) {
                nfcVDsfId = runCatching { nfcV.dsfId }.getOrNull()
                nfcVResponseFlags = runCatching { nfcV.responseFlags }.getOrNull()
            }
        }

        if ("android.nfc.tech.IsoDep" in techList) {
            val isoDep = runCatching { IsoDep.get(tag) }.getOrNull()
            if (isoDep != null) {
                isoDepHistoricalBytes = runCatching { isoDep.historicalBytes }.getOrNull()
                isoDepHiLayerResponse = runCatching { isoDep.hiLayerResponse }.getOrNull()
                // Note: We deliberately do NOT send any APDU commands or guess AIDs.
            }
        }

        if ("android.nfc.tech.MifareClassic" in techList) {
            val mc = runCatching { MifareClassic.get(tag) }.getOrNull()
            if (mc != null) {
                mifareClassicType = when (runCatching { mc.type }.getOrNull()) {
                    MifareClassic.TYPE_CLASSIC -> "MIFARE Classic"
                    MifareClassic.TYPE_PLUS -> "MIFARE Plus (Classic compatibility mode)"
                    MifareClassic.TYPE_PRO -> "MIFARE Pro"
                    else -> "Unknown MIFARE variant"
                }
                mifareClassicSize = runCatching { mc.size }.getOrNull()
                mifareClassicSectors = runCatching { mc.sectorCount }.getOrNull()
                // Note: We never authenticate sectors or guess keys.
            }
        }

        if ("android.nfc.tech.MifareUltralight" in techList) {
            val mu = runCatching { MifareUltralight.get(tag) }.getOrNull()
            if (mu != null) {
                mifareUltralightType = when (runCatching { mu.type }.getOrNull()) {
                    MifareUltralight.TYPE_ULTRALIGHT -> "MIFARE Ultralight"
                    MifareUltralight.TYPE_ULTRALIGHT_C -> "MIFARE Ultralight C"
                    else -> "MIFARE Ultralight family"
                }
            }
        }

        val ndefOutcome = if ("android.nfc.tech.Ndef" in techList) {
            ndefReader.readFromTag(tag)
        } else {
            NdefReadOutcome(isNdefPresent = false)
        }

        return RawTagSnapshot(
            uidBytes = uidBytes,
            techList = techList,
            nfcAAtqa = nfcAAtqa,
            nfcASak = nfcASak,
            nfcBAppData = nfcBAppData,
            nfcBProtocolInfo = nfcBProtocolInfo,
            nfcFSystemCode = nfcFSystemCode,
            nfcFManufacturer = nfcFManufacturer,
            nfcVDsfId = nfcVDsfId,
            nfcVResponseFlags = nfcVResponseFlags,
            isoDepHistoricalBytes = isoDepHistoricalBytes,
            isoDepHiLayerResponse = isoDepHiLayerResponse,
            mifareClassicTypeDescription = mifareClassicType,
            mifareClassicSizeBytes = mifareClassicSize,
            mifareClassicSectorCount = mifareClassicSectors,
            mifareUltralightTypeDescription = mifareUltralightType,
            ndefOutcome = ndefOutcome,
            connectionError = connectionError,
            wasTagLost = wasTagLost
        )
    }

    /**
     * Opens and immediately closes a [TagTechnology] inside a `try / finally` block
     * to verify physical presence without sending proprietary or write commands.
     */
    private inline fun verifyConnectionSafely(
        technology: TagTechnology,
        techLabel: String,
        onError: (wasTagLost: Boolean, message: String?) -> Unit
    ) {
        try {
            technology.connect()
        } catch (e: TagLostException) {
            onError(true, "Card removed from NFC field during $techLabel check (TagLostException).")
        } catch (e: IOException) {
            onError(false, "I/O error during $techLabel presence check (${e.javaClass.simpleName}).")
        } catch (e: SecurityException) {
            onError(false, "Tag reference expired during $techLabel check.")
        } finally {
            runCatching { technology.close() }
        }
    }

    private fun describeSakStandardCompliance(sak: Int): String {
        val isIsoDepCompliant = (sak and 0x20) != 0
        val isUidIncomplete = (sak and 0x04) != 0
        return when {
            isUidIncomplete -> "Cascade bit set"
            isIsoDepCompliant -> "ISO/IEC 14443-4 (ISO-DEP) compliant transport"
            sak == 0x00 -> "ISO/IEC 14443-3A framing (non-ISO-DEP)"
            else -> "ISO/IEC 14443-3A framing (non-ISO-DEP, vendor/protocol specific)"
        }
    }

    companion object {
        fun formatHexBytes(bytes: ByteArray): String {
            if (bytes.isEmpty()) return "Empty"
            return "0x" + bytes.joinToString("") { "%02X".format(it.toInt() and 0xFF) }
        }
    }
}
