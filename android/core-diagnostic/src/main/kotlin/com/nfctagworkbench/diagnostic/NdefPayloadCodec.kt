package com.nfctagworkbench.diagnostic

import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

enum class WifiSecurityType(val label: String, val authTypeCode: Int, val encTypeCode: Int) {
    OPEN("Open (No Password)", 0x0001, 0x0001),
    WPA2_PSK("WPA2-Personal (AES)", 0x0020, 0x0008),
    WPA_WPA2_PSK("WPA/WPA2-Personal", 0x0022, 0x000C)
}

sealed interface WritableNdefDraft {
    val displayTitle: String
    val previewSummary: String
    val containsSensitiveSecret: Boolean

    data class Text(
        val text: String,
        val languageCode: String = "en"
    ) : WritableNdefDraft {
        override val displayTitle: String = "Text"
        override val previewSummary: String = text
        override val containsSensitiveSecret: Boolean = false
    }

    data class Url(
        val url: String
    ) : WritableNdefDraft {
        override val displayTitle: String = "URL"
        override val previewSummary: String = NdefPayloadCodec.normalizeUrl(url)
        override val containsSensitiveSecret: Boolean = false
    }

    data class Phone(
        val phoneNumber: String
    ) : WritableNdefDraft {
        override val displayTitle: String = "Phone"
        override val previewSummary: String = "tel:${phoneNumber.trim()}"
        override val containsSensitiveSecret: Boolean = false
    }

    data class Email(
        val address: String,
        val subject: String = "",
        val body: String = ""
    ) : WritableNdefDraft {
        override val displayTitle: String = "Email"
        override val previewSummary: String = buildString {
            append(address.trim())
            if (subject.isNotBlank()) append(" — ${subject.trim()}")
        }
        override val containsSensitiveSecret: Boolean = false
    }

    data class Wifi(
        val ssid: String,
        val security: WifiSecurityType,
        val password: String = ""
    ) : WritableNdefDraft {
        override val displayTitle: String = "Wi-Fi"
        override val previewSummary: String =
            "SSID: ${ssid.trim()} (${security.label}${if (password.isNotEmpty()) ", password redacted in logs" else ""})"
        override val containsSensitiveSecret: Boolean = password.isNotEmpty()
    }

    data class Contact(
        val fullName: String,
        val phone: String = "",
        val email: String = "",
        val organization: String = ""
    ) : WritableNdefDraft {
        override val displayTitle: String = "Contact (vCard)"
        override val previewSummary: String = listOfNotNull(
            fullName.trim().takeIf { it.isNotEmpty() },
            organization.trim().takeIf { it.isNotEmpty() },
            phone.trim().takeIf { it.isNotEmpty() },
            email.trim().takeIf { it.isNotEmpty() }
        ).joinToString(" • ")
        override val containsSensitiveSecret: Boolean = false
    }
}

data class EncodedNdefRecordData(
    val tnfCode: Short,
    val typeBytes: ByteArray,
    val idBytes: ByteArray,
    val payloadBytes: ByteArray
) {
    /** Approximate NDEF message framing overhead in bytes for capacity estimation. */
    fun estimatedMessageBytes(): Int {
        val shortRecord = payloadBytes.size < 256
        val hasId = idBytes.isNotEmpty()
        val header = 1 + 1 + (if (shortRecord) 1 else 4) + (if (hasId) 1 else 0)
        return header + typeBytes.size + idBytes.size + payloadBytes.size
    }
}

data class DecodedNdefContent(
    val category: String,
    val primaryText: String,
    val languageCode: String? = null,
    val actionUri: String? = null
)

object NdefPayloadCodec {
    const val TNF_EMPTY: Short = 0x00
    const val TNF_WELL_KNOWN: Short = 0x01
    const val TNF_MIME_MEDIA: Short = 0x02
    const val TNF_ABSOLUTE_URI: Short = 0x03
    const val TNF_EXTERNAL_TYPE: Short = 0x04

    const val MIME_WIFI_WSC = "application/vnd.wfa.wsc"
    const val MIME_VCARD = "text/vcard"

    private val URI_PREFIXES = listOf(
        "",
        "http://www.",
        "https://www.",
        "http://",
        "https://",
        "tel:",
        "mailto:",
        "ftp://anonymous:anonymous@",
        "ftp://ftp.",
        "ftps://",
        "sftp://",
        "smb://",
        "nfs://",
        "ftp://",
        "dav://",
        "news:",
        "telnet://",
        "imap:",
        "rtsp://",
        "urn:",
        "pop:",
        "sip:",
        "sips:",
        "tftp:",
        "btspp://",
        "btl2cap://",
        "btgoep://",
        "tcpobex://",
        "irdaobex://",
        "file://",
        "urn:epc:id:",
        "urn:epc:tag:",
        "urn:epc:pat:",
        "urn:epc:raw:",
        "urn:epc:",
        "urn:nfc:"
    )

    fun normalizeUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.contains("://") || trimmed.startsWith("mailto:") || trimmed.startsWith("tel:")) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    fun encode(draft: WritableNdefDraft): EncodedNdefRecordData = when (draft) {
        is WritableNdefDraft.Text -> encodeText(draft.text, draft.languageCode)
        is WritableNdefDraft.Url -> encodeUri(normalizeUrl(draft.url))
        is WritableNdefDraft.Phone -> encodeUri("tel:${draft.phoneNumber.trim()}")
        is WritableNdefDraft.Email -> encodeUri(buildMailtoUri(draft))
        is WritableNdefDraft.Wifi -> encodeWifiWsc(draft)
        is WritableNdefDraft.Contact -> encodeVCard(draft)
    }

    fun encodeEmptyEraseRecord(): EncodedNdefRecordData = EncodedNdefRecordData(
        tnfCode = TNF_EMPTY,
        typeBytes = ByteArray(0),
        idBytes = ByteArray(0),
        payloadBytes = ByteArray(0)
    )

    fun encodeText(text: String, languageCode: String = "en"): EncodedNdefRecordData {
        val lang = languageCode.trim().ifEmpty { "en" }.take(63)
        val langBytes = lang.toByteArray(StandardCharsets.US_ASCII)
        val textBytes = text.toByteArray(StandardCharsets.UTF_8)
        val payload = ByteArray(1 + langBytes.size + textBytes.size)
        payload[0] = (langBytes.size and 0x3F).toByte() // UTF-8 flag (bit 7 = 0)
        langBytes.copyInto(payload, destinationOffset = 1)
        textBytes.copyInto(payload, destinationOffset = 1 + langBytes.size)
        return EncodedNdefRecordData(
            tnfCode = TNF_WELL_KNOWN,
            typeBytes = byteArrayOf('T'.code.toByte()),
            idBytes = ByteArray(0),
            payloadBytes = payload
        )
    }

    fun encodeUri(uri: String): EncodedNdefRecordData {
        val trimmed = uri.trim()
        var prefixCode = 0
        var remainder = trimmed
        for (idx in 1 until URI_PREFIXES.size) {
            val prefix = URI_PREFIXES[idx]
            if (trimmed.startsWith(prefix)) {
                prefixCode = idx
                remainder = trimmed.removePrefix(prefix)
                break
            }
        }
        val bodyBytes = remainder.toByteArray(StandardCharsets.UTF_8)
        val payload = ByteArray(1 + bodyBytes.size)
        payload[0] = prefixCode.toByte()
        bodyBytes.copyInto(payload, destinationOffset = 1)
        return EncodedNdefRecordData(
            tnfCode = TNF_WELL_KNOWN,
            typeBytes = byteArrayOf('U'.code.toByte()),
            idBytes = ByteArray(0),
            payloadBytes = payload
        )
    }

    private fun buildMailtoUri(email: WritableNdefDraft.Email): String {
        val base = "mailto:${email.address.trim()}"
        val params = mutableListOf<String>()
        if (email.subject.isNotBlank()) params += "subject=${urlEncodeComponent(email.subject.trim())}"
        if (email.body.isNotBlank()) params += "body=${urlEncodeComponent(email.body.trim())}"
        return if (params.isEmpty()) base else "$base?${params.joinToString("&")}"
    }

    private fun urlEncodeComponent(value: String): String =
        java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    /** Encodes Wi-Fi Simple Configuration (WSC) credential TLV payload per NFC Forum / WFA spec. */
    fun encodeWifiWsc(wifi: WritableNdefDraft.Wifi): EncodedNdefRecordData {
        val ssidBytes = wifi.ssid.trim().toByteArray(StandardCharsets.UTF_8)
        val keyBytes = if (wifi.security == WifiSecurityType.OPEN) {
            ByteArray(0)
        } else {
            wifi.password.toByteArray(StandardCharsets.UTF_8)
        }

        val credentialInner = ByteArrayOutputStream().apply {
            writeTlv(0x1026, byteArrayOf(0x01)) // Network Index = 1
            writeTlv(0x1045, ssidBytes)         // SSID
            writeTlvShort(0x1003, wifi.security.authTypeCode) // Authentication Type
            writeTlvShort(0x100F, wifi.security.encTypeCode)  // Encryption Type
            writeTlv(0x1027, keyBytes)          // Network Key
            writeTlv(0x1020, byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte())) // Broadcast MAC
        }.toByteArray()

        val payload = ByteArrayOutputStream().apply {
            writeTlv(0x100E, credentialInner)   // Credential container
        }.toByteArray()

        return EncodedNdefRecordData(
            tnfCode = TNF_MIME_MEDIA,
            typeBytes = MIME_WIFI_WSC.toByteArray(StandardCharsets.US_ASCII),
            idBytes = ByteArray(0),
            payloadBytes = payload
        )
    }

    fun encodeVCard(contact: WritableNdefDraft.Contact): EncodedNdefRecordData {
        val vcard = buildString {
            appendLine("BEGIN:VCARD")
            appendLine("VERSION:3.0")
            appendLine("FN:${escapeVCard(contact.fullName.trim())}")
            if (contact.organization.isNotBlank()) {
                appendLine("ORG:${escapeVCard(contact.organization.trim())}")
            }
            if (contact.phone.isNotBlank()) {
                appendLine("TEL:${contact.phone.trim()}")
            }
            if (contact.email.isNotBlank()) {
                appendLine("EMAIL:${contact.email.trim()}")
            }
            append("END:VCARD")
        }
        return EncodedNdefRecordData(
            tnfCode = TNF_MIME_MEDIA,
            typeBytes = MIME_VCARD.toByteArray(StandardCharsets.US_ASCII),
            idBytes = ByteArray(0),
            payloadBytes = vcard.toByteArray(StandardCharsets.UTF_8)
        )
    }

    private fun escapeVCard(input: String): String =
        input.replace("\\", "\\\\").replace("\n", "\\n").replace(";", "\\;").replace(",", "\\,")

    fun decode(tnfCode: Short, typeBytes: ByteArray, payloadBytes: ByteArray): DecodedNdefContent {
        val typeString = String(typeBytes, StandardCharsets.US_ASCII)
        return when (tnfCode) {
            TNF_EMPTY -> DecodedNdefContent("Empty", "(Empty NDEF record)")
            TNF_WELL_KNOWN -> when (typeString) {
                "T" -> decodeTextPayload(payloadBytes)
                "U" -> decodeUriPayload(payloadBytes)
                else -> DecodedNdefContent("Well-Known ($typeString)", safePreview(payloadBytes))
            }
            TNF_MIME_MEDIA -> when (typeString.lowercase()) {
                MIME_WIFI_WSC -> decodeWifiWscPayload(payloadBytes)
                MIME_VCARD, "text/x-vcard" -> decodeVCardPayload(payloadBytes)
                else -> DecodedNdefContent("MIME ($typeString)", safePreview(payloadBytes))
            }
            TNF_ABSOLUTE_URI -> {
                val uri = String(typeBytes, StandardCharsets.UTF_8)
                DecodedNdefContent("Absolute URI", uri, actionUri = uri)
            }
            TNF_EXTERNAL_TYPE -> DecodedNdefContent("External ($typeString)", safePreview(payloadBytes))
            else -> DecodedNdefContent("Raw (TNF $tnfCode)", safePreview(payloadBytes))
        }
    }

    private fun decodeTextPayload(payload: ByteArray): DecodedNdefContent {
        if (payload.isEmpty()) return DecodedNdefContent("Text", "")
        val status = payload[0].toInt() and 0xFF
        val isUtf16 = (status and 0x80) != 0
        val langLen = status and 0x3F
        if (1 + langLen > payload.size) {
            return DecodedNdefContent("Text", safePreview(payload))
        }
        val lang = String(payload, 1, langLen, StandardCharsets.US_ASCII)
        val charset: Charset = if (isUtf16) StandardCharsets.UTF_16 else StandardCharsets.UTF_8
        val text = String(payload, 1 + langLen, payload.size - 1 - langLen, charset)
        return DecodedNdefContent("Text", text, languageCode = lang)
    }

    private fun decodeUriPayload(payload: ByteArray): DecodedNdefContent {
        if (payload.isEmpty()) return DecodedNdefContent("URI", "")
        val prefixCode = payload[0].toInt() and 0xFF
        val prefix = URI_PREFIXES.getOrElse(prefixCode) { "" }
        val rest = String(payload, 1, payload.size - 1, StandardCharsets.UTF_8)
        val fullUri = prefix + rest
        val category = when {
            fullUri.startsWith("tel:", ignoreCase = true) -> "Phone"
            fullUri.startsWith("mailto:", ignoreCase = true) -> "Email"
            else -> "URL"
        }
        return DecodedNdefContent(category, fullUri, actionUri = fullUri)
    }

    private fun decodeWifiWscPayload(payload: ByteArray): DecodedNdefContent {
        var ssid: String? = null
        var authCode: Int? = null
        var hasPassword = false

        fun parseTlvStream(bytes: ByteArray, offsetStart: Int, endExclusive: Int) {
            var idx = offsetStart
            while (idx + 4 <= endExclusive) {
                val type = ((bytes[idx].toInt() and 0xFF) shl 8) or (bytes[idx + 1].toInt() and 0xFF)
                val len = ((bytes[idx + 2].toInt() and 0xFF) shl 8) or (bytes[idx + 3].toInt() and 0xFF)
                idx += 4
                if (idx + len > endExclusive) break
                when (type) {
                    0x100E -> parseTlvStream(bytes, idx, idx + len)
                    0x1045 -> ssid = String(bytes, idx, len, StandardCharsets.UTF_8)
                    0x1003 -> if (len == 2) {
                        authCode = ((bytes[idx].toInt() and 0xFF) shl 8) or (bytes[idx + 1].toInt() and 0xFF)
                    }
                    0x1027 -> if (len > 0) hasPassword = true
                }
                idx += len
            }
        }

        parseTlvStream(payload, 0, payload.size)
        val securityLabel = when (authCode) {
            0x0001 -> "Open"
            0x0020 -> "WPA2-Personal"
            0x0022 -> "WPA/WPA2-Personal"
            null -> "Unknown security"
            else -> "Auth 0x%04X".format(authCode)
        }
        val summary = buildString {
            append("SSID: ${ssid ?: "(unknown)"}")
            append(" • $securityLabel")
            if (hasPassword) append(" • Key present (redacted)")
        }
        return DecodedNdefContent("Wi-Fi", summary)
    }

    private fun decodeVCardPayload(payload: ByteArray): DecodedNdefContent {
        val raw = String(payload, StandardCharsets.UTF_8)
        val lines = raw.lines().map { it.trim() }
        val fn = lines.firstOrNull { it.startsWith("FN:", ignoreCase = true) }?.substringAfter(":")?.trim()
        val org = lines.firstOrNull { it.startsWith("ORG:", ignoreCase = true) }?.substringAfter(":")?.trim()
        val tel = lines.firstOrNull { it.startsWith("TEL", ignoreCase = true) && it.contains(":") }?.substringAfter(":")?.trim()
        val email = lines.firstOrNull { it.startsWith("EMAIL", ignoreCase = true) && it.contains(":") }?.substringAfter(":")?.trim()
        val summary = listOfNotNull(fn, org, tel, email).filter { it.isNotEmpty() }.joinToString(" • ")
            .ifEmpty { raw.take(120) }
        return DecodedNdefContent("Contact (vCard)", summary)
    }

    private fun safePreview(bytes: ByteArray): String {
        if (bytes.isEmpty()) return "(empty)"
        val text = String(bytes, StandardCharsets.UTF_8)
        val printableRatio = text.count { !it.isISOControl() || it == '\n' || it == '\r' || it == '\t' }.toDouble() / text.length
        return if (printableRatio >= 0.85) {
            text.take(240)
        } else {
            bytes.take(32).joinToString(" ") { "%02X".format(it.toInt() and 0xFF) } +
                if (bytes.size > 32) " … (${bytes.size} bytes)" else ""
        }
    }

    private fun ByteArrayOutputStream.writeTlv(type: Int, value: ByteArray) {
        write((type shr 8) and 0xFF)
        write(type and 0xFF)
        write((value.size shr 8) and 0xFF)
        write(value.size and 0xFF)
        write(value)
    }

    private fun ByteArrayOutputStream.writeTlvShort(type: Int, value: Int) {
        writeTlv(type, byteArrayOf(((value shr 8) and 0xFF).toByte(), (value and 0xFF).toByte()))
    }
}
