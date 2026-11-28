package com.nfcbusinspector.nfc

import android.nfc.FormatException
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.Tag
import android.nfc.TagLostException
import android.nfc.tech.Ndef
import java.io.IOException
import java.nio.charset.Charset
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure snapshot of a single NDEF record so NDEF decoding can be unit-tested
 * without requiring Android framework parcelables.
 */
data class RawNdefRecordSnapshot(
    val tnf: Short,
    val type: ByteArray,
    val id: ByteArray = byteArrayOf(),
    val payload: ByteArray
)

/**
 * Result of attempting a read-only NDEF inspection on a tag.
 */
data class NdefReadOutcome(
    val isNdefPresent: Boolean,
    val tagForumType: String? = null,
    val maxCapacityBytes: Int? = null,
    val isWritable: Boolean? = null,
    val decodedRecords: List<String> = emptyList(),
    val errorDetail: String? = null,
    val wasTagLost: Boolean = false
)

@Singleton
class NdefReader @Inject constructor() {

    /**
     * Reads standard NDEF metadata and records from an Android [Tag] if `android.nfc.tech.Ndef`
     * is present. Always closes the [Ndef] connection in a `finally` block.
     */
    fun readFromTag(tag: Tag): NdefReadOutcome {
        val ndef = runCatching { Ndef.get(tag) }.getOrNull()
            ?: return NdefReadOutcome(isNdefPresent = false)

        val forumType = formatNdefForumType(runCatching { ndef.type }.getOrNull())
        val maxSize = runCatching { ndef.maxSize }.getOrNull()
        val writable = runCatching { ndef.isWritable }.getOrNull()
        val cachedMessage: NdefMessage? = runCatching { ndef.cachedNdefMessage }.getOrNull()

        var activeMessage: NdefMessage? = cachedMessage
        var errorDetail: String? = null
        var tagLost = false

        if (activeMessage == null) {
            try {
                ndef.connect()
                activeMessage = ndef.ndefMessage
            } catch (e: TagLostException) {
                tagLost = true
                errorDetail = "Card moved away from the NFC antenna before NDEF records finished reading."
            } catch (e: FormatException) {
                errorDetail = "Tag contains a malformed NDEF message structure."
            } catch (e: IOException) {
                errorDetail = "I/O error while reading NDEF message (${e.javaClass.simpleName})."
            } catch (e: SecurityException) {
                errorDetail = "Tag out of date or permission denied during NDEF read."
            } finally {
                runCatching { ndef.close() }
            }
        }

        val snapshots = activeMessage?.records?.map { record ->
            RawNdefRecordSnapshot(
                tnf = record.tnf,
                type = record.type ?: byteArrayOf(),
                id = record.id ?: byteArrayOf(),
                payload = record.payload ?: byteArrayOf()
            )
        }.orEmpty()

        return NdefReadOutcome(
            isNdefPresent = true,
            tagForumType = forumType,
            maxCapacityBytes = maxSize,
            isWritable = writable,
            decodedRecords = parseRawNdefRecords(snapshots),
            errorDetail = errorDetail,
            wasTagLost = tagLost
        )
    }

    /**
     * Decodes a list of raw NDEF record snapshots into human-readable descriptions.
     */
    fun parseRawNdefRecords(records: List<RawNdefRecordSnapshot>): List<String> {
        return records.mapIndexed { index, record ->
            val number = index + 1
            val decoded = decodeSingleRecord(record)
            "Record #$number: $decoded"
        }
    }

    private fun decodeSingleRecord(record: RawNdefRecordSnapshot): String {
        return when (record.tnf) {
            NdefRecord.TNF_EMPTY -> "Empty NDEF record (0 bytes)"
            NdefRecord.TNF_WELL_KNOWN -> decodeWellKnownRecord(record)
            NdefRecord.TNF_MIME_MEDIA -> {
                val mimeType = String(record.type, Charsets.US_ASCII)
                val preview = decodePrintablePreview(record.payload)
                "MIME ($mimeType, ${record.payload.size} bytes): $preview"
            }
            NdefRecord.TNF_ABSOLUTE_URI -> {
                val uri = String(record.type, Charsets.UTF_8)
                "Absolute URI: $uri"
            }
            NdefRecord.TNF_EXTERNAL_TYPE -> {
                val extType = String(record.type, Charsets.US_ASCII)
                "NFC Forum External Type ($extType, ${record.payload.size} bytes)"
            }
            NdefRecord.TNF_UNKNOWN -> "Unknown TNF record (${record.payload.size} bytes)"
            else -> "TNF 0x%02X record (${record.payload.size} bytes)".format(record.tnf.toInt() and 0xFF)
        }
    }

    private fun decodeWellKnownRecord(record: RawNdefRecordSnapshot): String {
        val typeAscii = String(record.type, Charsets.US_ASCII)
        return when (typeAscii) {
            "T" -> decodeWellKnownText(record.payload)
            "U" -> decodeWellKnownUri(record.payload)
            "Sp" -> "Smart Poster record (${record.payload.size} bytes)"
            else -> "Well-Known Type '$typeAscii' (${record.payload.size} bytes)"
        }
    }

    private fun decodeWellKnownText(payload: ByteArray): String {
        if (payload.isEmpty()) return "Malformed Text record (empty payload)"
        val statusByte = payload[0].toInt() and 0xFF
        val isUtf16 = (statusByte and 0x80) != 0
        val langCodeLength = statusByte and 0x3F
        if (payload.size < 1 + langCodeLength) {
            return "Malformed Text record (invalid language code length)"
        }
        val langCode = String(payload, 1, langCodeLength, Charsets.US_ASCII)
        val charset: Charset = if (isUtf16) Charsets.UTF_16 else Charsets.UTF_8
        val text = String(payload, 1 + langCodeLength, payload.size - 1 - langCodeLength, charset)
        return "Text [$langCode]: \"$text\""
    }

    private fun decodeWellKnownUri(payload: ByteArray): String {
        if (payload.isEmpty()) return "Malformed URI record (empty payload)"
        val prefixCode = payload[0].toInt() and 0xFF
        val prefix = URI_PREFIX_MAP[prefixCode] ?: ""
        val suffix = String(payload, 1, payload.size - 1, Charsets.UTF_8)
        return "URI: $prefix$suffix"
    }

    private fun decodePrintablePreview(payload: ByteArray): String {
        if (payload.isEmpty()) return "(empty)"
        val text = String(payload, Charsets.UTF_8)
        return if (text.all { it.code in 32..126 || it.isWhitespace() }) {
            "\"${text.take(80)}\""
        } else {
            payload.take(12).joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
        }
    }

    private fun formatNdefForumType(rawType: String?): String {
        return when (rawType) {
            Ndef.NFC_FORUM_TYPE_1 -> "NFC Forum Type 1 Tag"
            Ndef.NFC_FORUM_TYPE_2 -> "NFC Forum Type 2 Tag"
            Ndef.NFC_FORUM_TYPE_3 -> "NFC Forum Type 3 Tag"
            Ndef.NFC_FORUM_TYPE_4 -> "NFC Forum Type 4 Tag"
            Ndef.MIFARE_CLASSIC -> "NXP MIFARE Classic NDEF"
            null, "" -> "Unspecified NDEF Type"
            else -> rawType
        }
    }

    companion object {
        private val URI_PREFIX_MAP = mapOf(
            0x00 to "",
            0x01 to "http://www.",
            0x02 to "https://www.",
            0x03 to "http://",
            0x04 to "https://",
            0x05 to "tel:",
            0x06 to "mailto:",
            0x07 to "ftp://anonymous:anonymous@",
            0x08 to "ftp://ftp.",
            0x09 to "ftps://",
            0x0A to "sftp://",
            0x0B to "smb://",
            0x0C to "nfs://",
            0x0D to "ftp://",
            0x0E to "dav://",
            0x0F to "news:",
            0x10 to "telnet://",
            0x11 to "imap:",
            0x12 to "rtsp://",
            0x13 to "urn:",
            0x14 to "pop:",
            0x15 to "sip:",
            0x16 to "sips:",
            0x17 to "tftp:",
            0x18 to "btspp://",
            0x19 to "btl2cap://",
            0x1A to "btgoep://",
            0x1B to "tcpobex://",
            0x1C to "irdaobex://",
            0x1D to "file://",
            0x1E to "urn:epc:id:",
            0x1F to "urn:epc:tag:",
            0x20 to "urn:epc:pat:",
            0x21 to "urn:epc:raw:",
            0x22 to "urn:epc:",
            0x23 to "urn:nfc:"
        )
    }
}
