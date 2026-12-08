package com.nfctagworkbench.diagnostic

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NdefPayloadCodecTest {

    @Test
    fun textRecordRoundTripsWithLanguageCode() {
        val encoded = NdefPayloadCodec.encode(WritableNdefDraft.Text("Hello NFC Workbench", "en"))
        val decoded = NdefPayloadCodec.decode(encoded.tnfCode, encoded.typeBytes, encoded.payloadBytes)

        assertEquals("Text", decoded.category)
        assertEquals("Hello NFC Workbench", decoded.primaryText)
        assertEquals("en", decoded.languageCode)
    }

    @Test
    fun urlRecordNormalizesAndRoundTripsWithPrefixCompression() {
        val encoded = NdefPayloadCodec.encode(WritableNdefDraft.Url("example.com/nfc"))
        // Prefix 0x04 = "https://"
        assertEquals(0x04.toByte(), encoded.payloadBytes[0])
        val decoded = NdefPayloadCodec.decode(encoded.tnfCode, encoded.typeBytes, encoded.payloadBytes)

        assertEquals("URL", decoded.category)
        assertEquals("https://example.com/nfc", decoded.primaryText)
        assertEquals("https://example.com/nfc", decoded.actionUri)
    }

    @Test
    fun phoneAndEmailRecordsRoundTrip() {
        val phone = NdefPayloadCodec.encode(WritableNdefDraft.Phone("+2348001234567"))
        val decodedPhone = NdefPayloadCodec.decode(phone.tnfCode, phone.typeBytes, phone.payloadBytes)
        assertEquals("Phone", decodedPhone.category)
        assertEquals("tel:+2348001234567", decodedPhone.primaryText)

        val email = NdefPayloadCodec.encode(WritableNdefDraft.Email("dev@example.com", "Hello", "Test body"))
        val decodedEmail = NdefPayloadCodec.decode(email.tnfCode, email.typeBytes, email.payloadBytes)
        assertEquals("Email", decodedEmail.category)
        assertTrue(decodedEmail.primaryText.startsWith("mailto:dev@example.com"))
    }

    @Test
    fun wifiWscRecordEncodesTlvAndRedactsPasswordOnDecode() {
        val secretPass = "SuperSecretPass99!"
        val encoded = NdefPayloadCodec.encode(
            WritableNdefDraft.Wifi(
                ssid = "Studio-5G",
                security = WifiSecurityType.WPA2_PSK,
                password = secretPass
            )
        )
        assertEquals(NdefPayloadCodec.TNF_MIME_MEDIA, encoded.tnfCode)
        assertEquals(NdefPayloadCodec.MIME_WIFI_WSC, String(encoded.typeBytes))

        val decoded = NdefPayloadCodec.decode(encoded.tnfCode, encoded.typeBytes, encoded.payloadBytes)
        assertEquals("Wi-Fi", decoded.category)
        assertTrue(decoded.primaryText.contains("Studio-5G"))
        assertTrue(decoded.primaryText.contains("WPA2-Personal"))
        assertTrue(decoded.primaryText.contains("redacted"))
        assertFalse(decoded.primaryText.contains(secretPass))
    }

    @Test
    fun vCardRecordRoundTripsContactSummary() {
        val encoded = NdefPayloadCodec.encode(
            WritableNdefDraft.Contact(
                fullName = "Ada Lovelace",
                phone = "+15550100",
                email = "ada@example.org",
                organization = "Analytical Lab"
            )
        )
        val decoded = NdefPayloadCodec.decode(encoded.tnfCode, encoded.typeBytes, encoded.payloadBytes)
        assertEquals("Contact (vCard)", decoded.category)
        assertTrue(decoded.primaryText.contains("Ada Lovelace"))
        assertTrue(decoded.primaryText.contains("Analytical Lab"))
    }

    @Test
    fun emptyEraseRecordDecodesAsEmpty() {
        val empty = NdefPayloadCodec.encodeEmptyEraseRecord()
        val decoded = NdefPayloadCodec.decode(empty.tnfCode, empty.typeBytes, empty.payloadBytes)
        assertEquals("Empty", decoded.category)
        assertEquals(0, empty.payloadBytes.size)
    }
}
