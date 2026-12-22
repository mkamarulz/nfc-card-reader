package com.example

import com.example.domain.model.DecodedNdefRecord
import com.example.domain.parser.NdefPayloadParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

class NdefPayloadParserTest {

    @Test
    fun parseTextPayload_utf8RoundTrip() {
        val encoded = NdefPayloadParser.encodeTextPayload("Hello NFC Reader!", "en")
        val decoded = NdefPayloadParser.parseRecord(
            NdefPayloadParser.TNF_WELL_KNOWN,
            "T".toByteArray(StandardCharsets.US_ASCII),
            encoded
        )
        assertTrue(decoded is DecodedNdefRecord.Text)
        val text = decoded as DecodedNdefRecord.Text
        assertEquals("Hello NFC Reader!", text.text)
        assertEquals("en", text.languageCode)
        assertEquals("UTF-8", text.encoding)
    }

    @Test
    fun parseTextPayload_utf16() {
        val lang = "fr".toByteArray(StandardCharsets.US_ASCII)
        val body = "Bonjour".toByteArray(StandardCharsets.UTF_16)
        val payload = byteArrayOf((0x80 or lang.size).toByte()) + lang + body
        val decoded = NdefPayloadParser.parseTextPayload(payload)
        assertEquals("fr", decoded.languageCode)
        assertEquals("UTF-16", decoded.encoding)
        assertEquals("Bonjour", decoded.text)
    }

    @Test
    fun parseUriPayload_httpsRoundTripAndPrefixes() {
        val encoded = NdefPayloadParser.encodeUriPayload("https://developer.android.com/nfc")
        assertEquals(0x04, encoded[0].toInt() and 0xFF) // https:// prefix code
        val decoded = NdefPayloadParser.parseUriPayload(encoded)
        assertEquals("https://developer.android.com/nfc", decoded.uri)
        assertEquals(4, decoded.prefixCode)

        val mailtoEncoded = NdefPayloadParser.encodeUriPayload("mailto:hello@example.com")
        assertEquals(0x06, mailtoEncoded[0].toInt() and 0xFF)
        assertEquals("mailto:hello@example.com", NdefPayloadParser.parseUriPayload(mailtoEncoded).uri)
    }

    @Test
    fun parseVCard_extractsFieldsAndUnfoldsLines() {
        val raw = """
            BEGIN:VCARD
            VERSION:3.0
            FN:Maya Chen
            ORG:SignalCraft
             Lab
            TITLE:RF Engineer
            TEL:+1-415-555-0100
            EMAIL:maya@example.com
            URL:https://example.com
            ADR:;;100 Main St;SF;CA;94105;USA
            END:VCARD
        """.trimIndent()
        val decoded = NdefPayloadParser.parseRecord(
            NdefPayloadParser.TNF_MIME_MEDIA,
            "text/vcard".toByteArray(StandardCharsets.US_ASCII),
            raw.toByteArray(StandardCharsets.UTF_8)
        )
        assertTrue(decoded is DecodedNdefRecord.VCard)
        val vcard = decoded as DecodedNdefRecord.VCard
        assertEquals("Maya Chen", vcard.fullName)
        assertEquals("SignalCraftLab", vcard.organization)
        assertEquals("RF Engineer", vcard.title)
        assertEquals("+1-415-555-0100", vcard.phone)
        assertEquals("maya@example.com", vcard.email)
        assertEquals("https://example.com", vcard.website)
        assertEquals("100 Main St, SF, CA, 94105, USA", vcard.address)
    }

    @Test
    fun parseWifiWsc_nestedCredentialTlv() {
        fun tlv(tag: Int, value: ByteArray): ByteArray = byteArrayOf(
            ((tag shr 8) and 0xFF).toByte(), (tag and 0xFF).toByte(),
            ((value.size shr 8) and 0xFF).toByte(), (value.size and 0xFF).toByte()
        ) + value

        val inner = tlv(0x1045, "GuestNet".toByteArray(StandardCharsets.UTF_8)) +
            tlv(0x1003, byteArrayOf(0x00, 0x20)) +
            tlv(0x100F, byteArrayOf(0x00, 0x08)) +
            tlv(0x1027, "SecretPass123".toByteArray(StandardCharsets.UTF_8))
        val payload = tlv(0x100E, inner)

        val decoded = NdefPayloadParser.parseRecord(
            NdefPayloadParser.TNF_MIME_MEDIA,
            "application/vnd.wfa.wsc".toByteArray(StandardCharsets.US_ASCII),
            payload
        )
        assertTrue(decoded is DecodedNdefRecord.Wifi)
        val wifi = decoded as DecodedNdefRecord.Wifi
        assertEquals("GuestNet", wifi.ssid)
        assertEquals("WPA2-Personal", wifi.authType)
        assertEquals("AES", wifi.encryptionType)
        assertEquals("SecretPass123", wifi.networkKey)
    }

    @Test
    fun parseMimeJson_decodesPreview() {
        val json = "{\"ok\":true}"
        val decoded = NdefPayloadParser.parseRecord(
            NdefPayloadParser.TNF_MIME_MEDIA,
            "application/json".toByteArray(StandardCharsets.US_ASCII),
            json.toByteArray(StandardCharsets.UTF_8)
        )
        assertTrue(decoded is DecodedNdefRecord.Mime)
        assertEquals(json, (decoded as DecodedNdefRecord.Mime).textPreview)
    }

    @Test
    fun parseEmptyPayload_handledGracefully() {
        val text = NdefPayloadParser.parseTextPayload(ByteArray(0))
        assertEquals("", text.text)
        val uri = NdefPayloadParser.parseUriPayload(ByteArray(0))
        assertEquals("", uri.uri)
    }
}
