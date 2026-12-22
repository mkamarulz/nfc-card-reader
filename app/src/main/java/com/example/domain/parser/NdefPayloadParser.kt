package com.example.domain.parser

import com.example.domain.model.DecodedNdefRecord
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

/**
 * Pure Kotlin NDEF payload parser (no android.nfc dependencies) so every record format
 * is cleanly unit-testable on the JVM.
 */
object NdefPayloadParser {

    // NFC Forum TNF values (mirroring android.nfc.NdefRecord constants)
    const val TNF_EMPTY: Short = 0x00
    const val TNF_WELL_KNOWN: Short = 0x01
    const val TNF_MIME_MEDIA: Short = 0x02
    const val TNF_ABSOLUTE_URI: Short = 0x03
    const val TNF_EXTERNAL_TYPE: Short = 0x04
    const val TNF_UNKNOWN: Short = 0x05
    const val TNF_UNCHANGED: Short = 0x06

    val URI_PREFIXES: List<String> = listOf(
        "",                          // 0x00
        "http://www.",               // 0x01
        "https://www.",              // 0x02
        "http://",                   // 0x03
        "https://",                  // 0x04
        "tel:",                      // 0x05
        "mailto:",                   // 0x06
        "ftp://anonymous:anonymous@",// 0x07
        "ftp://ftp.",                // 0x08
        "ftps://",                   // 0x09
        "sftp://",                   // 0x0A
        "smb://",                    // 0x0B
        "nfs://",                    // 0x0C
        "ftp://",                    // 0x0D
        "dav://",                    // 0x0E
        "news:",                     // 0x0F
        "telnet://",                 // 0x10
        "imap:",                     // 0x11
        "rtsp://",                   // 0x12
        "urn:",                      // 0x13
        "pop:",                      // 0x14
        "sip:",                      // 0x15
        "sips:",                     // 0x16
        "tftp:",                     // 0x17
        "btspp://",                  // 0x18
        "btl2cap://",                // 0x19
        "btgoep://",                 // 0x1A
        "tcpobex://",                // 0x1B
        "irdaobex://",               // 0x1C
        "file://",                   // 0x1D
        "urn:epc:id:",               // 0x1E
        "urn:epc:tag:",              // 0x1F
        "urn:epc:pat:",              // 0x20
        "urn:epc:raw:",              // 0x21
        "urn:epc:",                  // 0x22
        "urn:nfc:"                   // 0x23
    )

    fun parseRecord(tnf: Short, type: ByteArray, payload: ByteArray): DecodedNdefRecord {
        val rawHex = HexUtils.bytesToHex(payload, " ")
        return when (tnf) {
            TNF_EMPTY -> DecodedNdefRecord.Empty(rawHex = rawHex, payloadSizeBytes = payload.size)
            TNF_WELL_KNOWN -> parseWellKnown(type, payload, rawHex)
            TNF_MIME_MEDIA -> parseMime(type, payload, rawHex)
            TNF_ABSOLUTE_URI -> DecodedNdefRecord.Uri(
                uri = String(type, StandardCharsets.UTF_8).ifBlank {
                    String(payload, StandardCharsets.UTF_8)
                },
                prefixCode = 0,
                rawHex = rawHex,
                payloadSizeBytes = payload.size
            )
            TNF_EXTERNAL_TYPE -> DecodedNdefRecord.External(
                domainType = String(type, StandardCharsets.UTF_8),
                textPreview = printableUtf8OrNull(payload),
                rawHex = rawHex,
                payloadSizeBytes = payload.size
            )
            else -> DecodedNdefRecord.Unknown(
                tnfName = tnfToName(tnf),
                typeName = String(type, StandardCharsets.UTF_8).ifBlank { "Binary" },
                rawHex = rawHex,
                payloadSizeBytes = payload.size
            )
        }
    }

    private fun parseWellKnown(
        type: ByteArray,
        payload: ByteArray,
        rawHex: String
    ): DecodedNdefRecord {
        val typeStr = String(type, StandardCharsets.US_ASCII)
        return when (typeStr) {
            "T" -> parseTextPayload(payload, rawHex)
            "U" -> parseUriPayload(payload, rawHex)
            else -> DecodedNdefRecord.Unknown(
                tnfName = "Well-Known",
                typeName = typeStr.ifBlank { "RTD" },
                rawHex = rawHex,
                payloadSizeBytes = payload.size
            )
        }
    }

    fun parseTextPayload(payload: ByteArray, rawHex: String = HexUtils.bytesToHex(payload, " ")): DecodedNdefRecord.Text {
        if (payload.isEmpty()) {
            return DecodedNdefRecord.Text("", "en", "UTF-8", rawHex, 0)
        }
        val status = payload[0].toInt() and 0xFF
        val isUtf16 = (status and 0x80) != 0
        val langLength = status and 0x3F
        val safeLangEnd = minOf(1 + langLength, payload.size)
        val langCode = if (safeLangEnd > 1) {
            String(payload, 1, safeLangEnd - 1, StandardCharsets.US_ASCII)
        } else {
            ""
        }
        val charset: Charset = if (isUtf16) StandardCharsets.UTF_16 else StandardCharsets.UTF_8
        val text = if (safeLangEnd < payload.size) {
            String(payload, safeLangEnd, payload.size - safeLangEnd, charset)
        } else {
            ""
        }
        return DecodedNdefRecord.Text(
            text = text,
            languageCode = langCode,
            encoding = if (isUtf16) "UTF-16" else "UTF-8",
            rawHex = rawHex,
            payloadSizeBytes = payload.size
        )
    }

    fun parseUriPayload(payload: ByteArray, rawHex: String = HexUtils.bytesToHex(payload, " ")): DecodedNdefRecord.Uri {
        if (payload.isEmpty()) {
            return DecodedNdefRecord.Uri("", 0, rawHex, 0)
        }
        val prefixCode = payload[0].toInt() and 0xFF
        val prefix = URI_PREFIXES.getOrElse(prefixCode) { "" }
        val remainder = if (payload.size > 1) {
            String(payload, 1, payload.size - 1, StandardCharsets.UTF_8)
        } else {
            ""
        }
        return DecodedNdefRecord.Uri(
            uri = prefix + remainder,
            prefixCode = prefixCode,
            rawHex = rawHex,
            payloadSizeBytes = payload.size
        )
    }

    private fun parseMime(
        type: ByteArray,
        payload: ByteArray,
        rawHex: String
    ): DecodedNdefRecord {
        val mimeType = String(type, StandardCharsets.US_ASCII).lowercase().trim()
        return when {
            mimeType == "text/vcard" || mimeType == "text/x-vcard" -> parseVCard(payload, rawHex)
            mimeType == "application/vnd.wfa.wsc" -> parseWifiWsc(payload, rawHex)
            else -> DecodedNdefRecord.Mime(
                mimeType = mimeType.ifBlank { "application/octet-stream" },
                textPreview = if (mimeType.startsWith("text/") || mimeType == "application/json" || mimeType == "application/xml") {
                    String(payload, StandardCharsets.UTF_8)
                } else {
                    printableUtf8OrNull(payload)
                },
                rawHex = rawHex,
                payloadSizeBytes = payload.size
            )
        }
    }

    fun parseVCard(payload: ByteArray, rawHex: String = HexUtils.bytesToHex(payload, " ")): DecodedNdefRecord.VCard {
        val raw = String(payload, StandardCharsets.UTF_8)
        // Unfold folded lines (CRLF + space/tab) per RFC 6350
        val unfolded = raw.replace(Regex("\\r?\\n[ \\t]"), "")
        val lines = unfolded.split(Regex("\\r?\\n"))

        var fullName: String? = null
        var structuredName: String? = null
        var org: String? = null
        var title: String? = null
        var phone: String? = null
        var email: String? = null
        var url: String? = null
        var address: String? = null

        for (line in lines) {
            val colonIdx = line.indexOf(':')
            if (colonIdx <= 0) continue
            val keyPart = line.substring(0, colonIdx).uppercase().split(';').first().trim()
            val value = line.substring(colonIdx + 1).trim()
            if (value.isEmpty()) continue
            when (keyPart) {
                "FN" -> if (fullName == null) fullName = value
                "N" -> if (structuredName == null) {
                    val parts = value.split(';').filter { it.isNotBlank() }
                    structuredName = if (parts.size >= 2) "${parts[1]} ${parts[0]}" else parts.joinToString(" ")
                }
                "ORG" -> if (org == null) org = value.replace(';', ' ').trim()
                "TITLE" -> if (title == null) title = value
                "TEL" -> if (phone == null) phone = value
                "EMAIL" -> if (email == null) email = value
                "URL" -> if (url == null) url = value
                "ADR" -> if (address == null) {
                    address = value.split(';').filter { it.isNotBlank() }.joinToString(", ")
                }
            }
        }

        return DecodedNdefRecord.VCard(
            fullName = fullName ?: structuredName ?: "Unnamed Contact",
            organization = org,
            title = title,
            phone = phone,
            email = email,
            website = url,
            address = address,
            rawText = raw.trim(),
            rawHex = rawHex,
            payloadSizeBytes = payload.size
        )
    }

    /**
     * Parses Wi-Fi Simple Configuration (WSC) TLV binary payload used in NFC Wi-Fi tags.
     * Supports nested Credential attribute (0x100E) as well as flat attributes.
     */
    fun parseWifiWsc(payload: ByteArray, rawHex: String = HexUtils.bytesToHex(payload, " ")): DecodedNdefRecord.Wifi {
        var ssid = ""
        var authType = "Open"
        var encType = "None"
        var networkKey = ""

        fun parseTlvBlock(data: ByteArray, start: Int, end: Int) {
            var pos = start
            while (pos + 4 <= end) {
                val tag = ((data[pos].toInt() and 0xFF) shl 8) or (data[pos + 1].toInt() and 0xFF)
                val len = ((data[pos + 2].toInt() and 0xFF) shl 8) or (data[pos + 3].toInt() and 0xFF)
                val valueStart = pos + 4
                val valueEnd = valueStart + len
                if (valueEnd > end) break

                when (tag) {
                    0x100E -> parseTlvBlock(data, valueStart, valueEnd) // Credential container
                    0x1045 -> ssid = String(data, valueStart, len, StandardCharsets.UTF_8)
                    0x1027 -> networkKey = String(data, valueStart, len, StandardCharsets.UTF_8)
                    0x1003 -> if (len >= 2) {
                        val code = ((data[valueStart].toInt() and 0xFF) shl 8) or (data[valueStart + 1].toInt() and 0xFF)
                        authType = mapWifiAuthType(code)
                    }
                    0x100F -> if (len >= 2) {
                        val code = ((data[valueStart].toInt() and 0xFF) shl 8) or (data[valueStart + 1].toInt() and 0xFF)
                        encType = mapWifiEncryptionType(code)
                    }
                }
                pos = valueEnd
            }
        }

        parseTlvBlock(payload, 0, payload.size)

        return DecodedNdefRecord.Wifi(
            ssid = ssid.ifBlank { "Unknown Network" },
            authType = authType,
            encryptionType = encType,
            networkKey = networkKey,
            rawHex = rawHex,
            payloadSizeBytes = payload.size
        )
    }

    /** Encodes a Well-Known Text payload (UTF-8) for unit-tested round-tripping and tag writing. */
    fun encodeTextPayload(text: String, languageCode: String = "en"): ByteArray {
        val langBytes = languageCode.toByteArray(StandardCharsets.US_ASCII)
        require(langBytes.size <= 0x3F) { "Language code too long" }
        val textBytes = text.toByteArray(StandardCharsets.UTF_8)
        return ByteArray(1 + langBytes.size + textBytes.size).apply {
            this[0] = langBytes.size.toByte()
            langBytes.copyInto(this, destinationOffset = 1)
            textBytes.copyInto(this, destinationOffset = 1 + langBytes.size)
        }
    }

    /** Encodes a Well-Known URI payload using the longest matching NFC Forum prefix code. */
    fun encodeUriPayload(rawUri: String): ByteArray {
        val uri = rawUri.trim()
        var bestCode = 0
        var bestPrefixLen = 0
        for (i in 1 until URI_PREFIXES.size) {
            val prefix = URI_PREFIXES[i]
            if (uri.startsWith(prefix, ignoreCase = true) && prefix.length > bestPrefixLen) {
                bestCode = i
                bestPrefixLen = prefix.length
            }
        }
        val body = uri.substring(bestPrefixLen).toByteArray(StandardCharsets.UTF_8)
        return ByteArray(1 + body.size).apply {
            this[0] = bestCode.toByte()
            body.copyInto(this, destinationOffset = 1)
        }
    }

    private fun mapWifiAuthType(code: Int): String = when {
        (code and 0x0020) != 0 -> "WPA2-Personal"
        (code and 0x0010) != 0 -> "WPA2-Enterprise"
        (code and 0x0002) != 0 -> "WPA-Personal"
        (code and 0x0008) != 0 -> "WPA-Enterprise"
        (code and 0x0004) != 0 -> "Shared"
        (code and 0x0001) != 0 -> "Open"
        else -> "Unknown (0x${code.toString(16).uppercase()})"
    }

    private fun mapWifiEncryptionType(code: Int): String = when {
        (code and 0x0008) != 0 -> "AES"
        (code and 0x0004) != 0 -> "TKIP"
        (code and 0x0002) != 0 -> "WEP"
        (code and 0x0001) != 0 -> "None"
        else -> "Unknown (0x${code.toString(16).uppercase()})"
    }

    private fun printableUtf8OrNull(bytes: ByteArray): String? {
        if (bytes.isEmpty()) return null
        val text = String(bytes, StandardCharsets.UTF_8)
        val printableCount = text.count { it == '\n' || it == '\r' || it == '\t' || !it.isISOControl() }
        return if (printableCount.toFloat() / text.length >= 0.85f) text else null
    }

    private fun tnfToName(tnf: Short): String = when (tnf) {
        TNF_EMPTY -> "Empty"
        TNF_WELL_KNOWN -> "Well-Known"
        TNF_MIME_MEDIA -> "MIME"
        TNF_ABSOLUTE_URI -> "Absolute URI"
        TNF_EXTERNAL_TYPE -> "External"
        TNF_UNCHANGED -> "Unchanged"
        else -> "Unknown"
    }
}
