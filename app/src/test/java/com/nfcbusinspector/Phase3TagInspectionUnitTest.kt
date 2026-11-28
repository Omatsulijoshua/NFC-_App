package com.nfcbusinspector

import android.nfc.NdefRecord
import com.google.common.truth.Truth.assertThat
import com.nfcbusinspector.nfc.NdefReadOutcome
import com.nfcbusinspector.nfc.NdefReader
import com.nfcbusinspector.nfc.RawNdefRecordSnapshot
import com.nfcbusinspector.nfc.RawTagSnapshot
import com.nfcbusinspector.nfc.ScanOutcomeStatus
import com.nfcbusinspector.nfc.TagTechnologyInspector
import org.junit.Test

class Phase3TagInspectionUnitTest {

    private val ndefReader = NdefReader()
    private val inspector = TagTechnologyInspector(ndefReader)

    @Test
    fun `NdefReader decodes Well-Known Text and URI records accurately`() {
        // Text record: status byte = 0x02 (UTF-8, 2-byte lang code "en"), text = "Bus Test Tag"
        val textPayload = byteArrayOf(0x02) +
            "en".toByteArray(Charsets.US_ASCII) +
            "Bus Test Tag".toByteArray(Charsets.UTF_8)

        // URI record: prefix byte = 0x04 ("https://"), suffix = "developer.android.com/nfc"
        val uriPayload = byteArrayOf(0x04) +
            "developer.android.com/nfc".toByteArray(Charsets.UTF_8)

        val records = listOf(
            RawNdefRecordSnapshot(
                tnf = NdefRecord.TNF_WELL_KNOWN,
                type = "T".toByteArray(Charsets.US_ASCII),
                payload = textPayload
            ),
            RawNdefRecordSnapshot(
                tnf = NdefRecord.TNF_WELL_KNOWN,
                type = "U".toByteArray(Charsets.US_ASCII),
                payload = uriPayload
            )
        )

        val parsed = ndefReader.parseRawNdefRecords(records)
        assertThat(parsed).hasSize(2)
        assertThat(parsed[0]).isEqualTo("Record #1: Text [en]: \"Bus Test Tag\"")
        assertThat(parsed[1]).isEqualTo("Record #2: URI: https://developer.android.com/nfc")
    }

    @Test
    fun `NdefReader handles malformed text payload without throwing`() {
        val malformedText = RawNdefRecordSnapshot(
            tnf = NdefRecord.TNF_WELL_KNOWN,
            type = "T".toByteArray(Charsets.US_ASCII),
            payload = byteArrayOf(0x10) // claims 16-byte lang code in 1-byte payload
        )
        val parsed = ndefReader.parseRawNdefRecords(listOf(malformedText))
        assertThat(parsed.single()).contains("Malformed Text record")
    }

    @Test
    fun `TagTechnologyInspector produces diagnostic report for non-NDEF ISO-DEP transit card`() {
        val snapshot = RawTagSnapshot(
            uidBytes = byteArrayOf(0x04, 0xA2.toByte(), 0x5C, 0x91.toByte(), 0x33, 0x80.toByte(), 0x12),
            techList = listOf("android.nfc.tech.NfcA", "android.nfc.tech.IsoDep"),
            nfcAAtqa = byteArrayOf(0x03, 0x44),
            nfcASak = 0x20,
            isoDepHistoricalBytes = byteArrayOf(0x80.toByte(), 0x31, 0x80.toByte(), 0x65),
            ndefOutcome = NdefReadOutcome(isNdefPresent = false)
        )

        val result = inspector.buildScanResult(
            snapshot = snapshot,
            scanId = "scan-isodep-1",
            timestampMillis = 1732752000000L
        )

        assertThat(result.maskedUid).isEqualTo("04:A2:••:••:••:••:••")
        assertThat(result.rawUidInMemoryOnly).isEqualTo("04:A2:5C:91:33:80:12")
        assertThat(result.outcomeStatus)
            .isEqualTo(ScanOutcomeStatus.TECHNOLOGY_IDENTIFIED_PROTECTED_NOT_INSPECTED)
        assertThat(result.outcomeStatus.title)
            .isEqualTo("Technology identified; protected contents not inspected")

        assertThat(result.publicMetadata["NFC-A ATQA"]).isEqualTo("0x0344")
        assertThat(result.publicMetadata["NFC-A SAK"])
            .isEqualTo("0x20 (ISO/IEC 14443-4 (ISO-DEP) compliant transport)")
        assertThat(result.publicMetadata["ISO-DEP Historical Bytes"]).isEqualTo("0x80318065")
        assertThat(result.publicMetadata["NDEF Support"]).contains("Not present")

        // Never assumes 13.56 MHz NFC-A card is a MIFARE card
        assertThat(result.unknownOrUnsupportedNotes.joinToString(" "))
            .contains("does not imply the card is a MIFARE card")
        // Never sends APDUs or guesses AIDs
        assertThat(result.authorizationRequiredNotes.joinToString(" "))
            .contains("No APDU commands or application identifiers (AIDs) were guessed or sent")
    }

    @Test
    fun `TagTechnologyInspector detects 4-byte random UID prefix 0x08`() {
        val snapshot = RawTagSnapshot(
            uidBytes = byteArrayOf(0x08, 0x4F, 0x99.toByte(), 0x11),
            techList = listOf("android.nfc.tech.NfcA", "android.nfc.tech.IsoDep"),
            nfcAAtqa = byteArrayOf(0x00, 0x04),
            nfcASak = 0x20
        )

        val result = inspector.buildScanResult(snapshot)
        assertThat(result.maskedUid).isEqualTo("08:4F:••:••")
        assertThat(result.isLikelyRandomUid).isTrue()
        assertThat(result.publicMetadata["UID Type"])
            .isEqualTo("4-byte Random Anti-Collision ID (0x08 prefix)")
    }

    @Test
    fun `TagTechnologyInspector reports MifareClassic API availability without key guessing`() {
        val snapshot = RawTagSnapshot(
            uidBytes = byteArrayOf(0x12, 0x34, 0x56, 0x78),
            techList = listOf("android.nfc.tech.NfcA", "android.nfc.tech.MifareClassic"),
            nfcAAtqa = byteArrayOf(0x00, 0x04),
            nfcASak = 0x08,
            mifareClassicTypeDescription = "MIFARE Classic",
            mifareClassicSizeBytes = 1024,
            mifareClassicSectorCount = 16
        )

        val result = inspector.buildScanResult(snapshot)
        assertThat(result.publicMetadata["MIFARE Classic API"]).isEqualTo("Exposed by this Android device")
        assertThat(result.publicMetadata["MIFARE Classic Geometry"]).isEqualTo("1024 bytes (16 sectors)")
        assertThat(result.authorizationRequiredNotes.joinToString(" "))
            .contains("never performs key guessing")
        assertThat(result.outcomeStatus)
            .isEqualTo(ScanOutcomeStatus.TECHNOLOGY_IDENTIFIED_PROTECTED_NOT_INSPECTED)
    }

    @Test
    fun `TagTechnologyInspector reports PUBLIC_NDEF_READABLE when NDEF records are read`() {
        val snapshot = RawTagSnapshot(
            uidBytes = byteArrayOf(0x04, 0x11, 0x22, 0x33, 0x44, 0x55, 0x66),
            techList = listOf("android.nfc.tech.NfcA", "android.nfc.tech.Ndef"),
            ndefOutcome = NdefReadOutcome(
                isNdefPresent = true,
                tagForumType = "NFC Forum Type 2 Tag",
                maxCapacityBytes = 144,
                isWritable = true,
                decodedRecords = listOf("Record #1: Text [en]: \"Developer Test Tag\"")
            )
        )

        val result = inspector.buildScanResult(snapshot)
        assertThat(result.outcomeStatus).isEqualTo(ScanOutcomeStatus.PUBLIC_NDEF_READABLE)
        assertThat(result.ndefRecordsSummary).containsExactly("Record #1: Text [en]: \"Developer Test Tag\"")
        assertThat(result.publicMetadata["NDEF Capacity"]).isEqualTo("144 bytes")
    }

    @Test
    fun `TagTechnologyInspector surfaces TagLostException safely while preserving RF facts`() {
        val snapshot = RawTagSnapshot(
            uidBytes = byteArrayOf(0x04, 0xB1.toByte(), 0xC2.toByte(), 0xD3.toByte()),
            techList = listOf("android.nfc.tech.NfcA"),
            wasTagLost = true,
            connectionError = "Card removed from NFC field during NFC-A check (TagLostException)."
        )

        val result = inspector.buildScanResult(snapshot)
        assertThat(result.outcomeStatus).isEqualTo(ScanOutcomeStatus.SCAN_ERROR)
        assertThat(result.maskedUid).isEqualTo("04:B1:••:••")
        assertThat(result.errorDetails).contains("TagLostException")
    }
}
