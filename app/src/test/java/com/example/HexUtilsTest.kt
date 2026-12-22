package com.example

import com.example.domain.parser.HexUtils
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HexUtilsTest {

    @Test
    fun bytesToHex_noSeparatorAndColonSeparator() {
        val bytes = byteArrayOf(0x04, 0xA2.toByte(), 0x3F, 0x82.toByte())
        assertEquals("04A23F82", HexUtils.bytesToHex(bytes))
        assertEquals("04:A2:3F:82", HexUtils.bytesToHex(bytes, ":"))
        assertEquals("", HexUtils.bytesToHex(ByteArray(0)))
    }

    @Test
    fun hexToBytes_acceptsSeparatorsAndPrefix() {
        val expected = byteArrayOf(0x04, 0xA2.toByte(), 0x3F, 0x82.toByte())
        assertArrayEquals(expected, HexUtils.hexToBytes("04:a2:3f:82"))
        assertArrayEquals(expected, HexUtils.hexToBytes("0x04 A2-3F 82"))
        assertArrayEquals(ByteArray(0), HexUtils.hexToBytes(""))
    }

    @Test(expected = IllegalArgumentException::class)
    fun hexToBytes_oddLengthThrows() {
        HexUtils.hexToBytes("04A")
    }

    @Test(expected = IllegalArgumentException::class)
    fun hexToBytes_invalidCharThrows() {
        HexUtils.hexToBytes("04ZZ")
    }

    @Test
    fun uidHexToDecimal_supports7ByteAndReversed() {
        val uid7 = "04:A2:3F:82:5C:61:80"
        val expectedForward = java.math.BigInteger("04A23F825C6180", 16).toString()
        val expectedReversed = java.math.BigInteger("80615C823FA204", 16).toString()
        assertEquals(expectedForward, HexUtils.uidHexToDecimal(uid7, reversed = false))
        assertEquals(expectedReversed, HexUtils.uidHexToDecimal(uid7, reversed = true))
        assertEquals("1304293560574336", HexUtils.uidHexToDecimal(uid7, reversed = false))
    }

    @Test
    fun formatAtqaAndSak() {
        assertEquals("00 44", HexUtils.formatAtqa(byteArrayOf(0x00, 0x44)))
        assertNull(HexUtils.formatAtqa(null))
        assertEquals("0x08", HexUtils.formatSak(0x08))
        assertEquals("0x20", HexUtils.formatSak(0x20))
        assertNull(HexUtils.formatSak(null))
    }

    @Test
    fun formatHexDump_includesOffsetHexAndAscii() {
        val payload = "HelloNFC!".toByteArray(Charsets.US_ASCII)
        val dump = HexUtils.formatHexDump(payload, bytesPerLine = 8)
        assertTrue(dump.contains("0000  48 65 6C 6C 6F 4E 46 43  |HelloNFC|"))
        assertTrue(dump.contains("0008  21                       |!|"))
    }
}
