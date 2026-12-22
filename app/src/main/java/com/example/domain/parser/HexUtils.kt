package com.example.domain.parser

import java.math.BigInteger

/**
 * Pure Kotlin hex, UID, and binary formatting utilities with zero Android dependencies.
 */
object HexUtils {

    private const val HEX_CHARS = "0123456789ABCDEF"

    /** Converts bytes to uppercase hex string. Example: "04:A1:B2:C3" or "04A1B2C3". */
    fun bytesToHex(bytes: ByteArray, separator: String = ""): String {
        if (bytes.isEmpty()) return ""
        val sb = StringBuilder(bytes.size * (2 + separator.length))
        for (i in bytes.indices) {
            if (i > 0 && separator.isNotEmpty()) sb.append(separator)
            val v = bytes[i].toInt() and 0xFF
            sb.append(HEX_CHARS[v ushr 4])
            sb.append(HEX_CHARS[v and 0x0F])
        }
        return sb.toString()
    }

    /** Parses a hex string (ignoring spaces, colons, dashes, and 0x prefix) into a ByteArray. */
    fun hexToBytes(hex: String): ByteArray {
        val cleaned = hex
            .replace("0x", "", ignoreCase = true)
            .replace(":", "")
            .replace(" ", "")
            .replace("-", "")
            .trim()
        require(cleaned.length % 2 == 0) { "Hex string must have an even number of characters" }
        if (cleaned.isEmpty()) return ByteArray(0)
        val result = ByteArray(cleaned.length / 2)
        for (i in result.indices) {
            val high = cleaned[i * 2].digitToIntOrNull(16)
                ?: throw IllegalArgumentException("Invalid hex character '${cleaned[i * 2]}'")
            val low = cleaned[i * 2 + 1].digitToIntOrNull(16)
                ?: throw IllegalArgumentException("Invalid hex character '${cleaned[i * 2 + 1]}'")
            result[i] = ((high shl 4) or low).toByte()
        }
        return result
    }

    /**
     * Converts UID bytes to unsigned decimal string (big-endian by default).
     * Uses BigInteger so 7-byte and 10-byte UIDs never overflow signed 64-bit Long.
     */
    fun bytesToUnsignedDecimal(bytes: ByteArray, reversed: Boolean = false): String {
        if (bytes.isEmpty()) return "0"
        val ordered = if (reversed) bytes.reversedArray() else bytes
        return BigInteger(1, ordered).toString()
    }

    /** Converts a hex UID string directly to unsigned decimal. */
    fun uidHexToDecimal(uidHex: String, reversed: Boolean = false): String {
        return bytesToUnsignedDecimal(hexToBytes(uidHex), reversed)
    }

    /** Formats ATQA 2-byte array as "00 44" (standard NFC-A notation). */
    fun formatAtqa(bytes: ByteArray?): String? {
        if (bytes == null || bytes.isEmpty()) return null
        return bytesToHex(bytes, " ")
    }

    /** Formats SAK short/byte as "0x08". */
    fun formatSak(sak: Short?): String? {
        if (sak == null) return null
        val masked = sak.toInt() and 0xFF
        return "0x" + HEX_CHARS[masked ushr 4] + HEX_CHARS[masked and 0x0F]
    }

    /** Converts bytes to printable ASCII, replacing non-printable characters with '.'. */
    fun bytesToAscii(bytes: ByteArray): String {
        val sb = StringBuilder(bytes.size)
        for (b in bytes) {
            val c = b.toInt() and 0xFF
            sb.append(if (c in 0x20..0x7E) c.toChar() else '.')
        }
        return sb.toString()
    }

    /** Formats arbitrary bytes into a classic offset + hex + ASCII dump. */
    fun formatHexDump(bytes: ByteArray, bytesPerLine: Int = 8): String {
        if (bytes.isEmpty()) return ""
        require(bytesPerLine > 0) { "bytesPerLine must be > 0" }
        val sb = StringBuilder()
        var offset = 0
        while (offset < bytes.size) {
            if (offset > 0) sb.append('\n')
            val end = minOf(offset + bytesPerLine, bytes.size)
            val slice = bytes.copyOfRange(offset, end)
            sb.append(offset.toString(16).uppercase().padStart(4, '0'))
            sb.append("  ")
            for (i in 0 until bytesPerLine) {
                if (i < slice.size) {
                    val v = slice[i].toInt() and 0xFF
                    sb.append(HEX_CHARS[v ushr 4])
                    sb.append(HEX_CHARS[v and 0x0F])
                } else {
                    sb.append("  ")
                }
                if (i < bytesPerLine - 1) sb.append(' ')
            }
            sb.append("  |")
            sb.append(bytesToAscii(slice))
            sb.append('|')
            offset = end
        }
        return sb.toString()
    }
}
