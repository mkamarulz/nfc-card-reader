package com.example

import com.example.domain.model.DecodedNdefRecord
import com.example.domain.model.TagScanResult
import com.example.domain.parser.CsvExporter
import com.example.domain.parser.EmvDetector
import com.example.domain.parser.HexUtils
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafetyAndExportTest {

    @Test
    fun emvDetector_detectsValidPpseVisaResponse() {
        // Minimal FCI template containing 2PAY.SYS.DDF01 and Visa RID A000000003 + SW 90 00
        val resp = HexUtils.hexToBytes("6F23840E325041592E5359532E4444463031A511BF0C0E610C4F07A00000000310109000")
        assertTrue(EmvDetector.isPaymentPpseResponse(resp))
    }

    @Test
    fun emvDetector_rejectsNonPaymentOrErrorStatus() {
        val notFound = HexUtils.hexToBytes("6A82")
        assertFalse(EmvDetector.isPaymentPpseResponse(notFound))
        val nonEmvOk = HexUtils.hexToBytes("010203049000")
        assertFalse(EmvDetector.isPaymentPpseResponse(nonEmvOk))
    }

    @Test
    fun csvExporter_sanitizesFormulasAndProtectsPaymentRows() {
        val normal = TagScanResult(
            timestampMs = 1700000000000L,
            customName = "=SUM(A1:A2)",
            note = "Quote \"test\"",
            uidHex = "04:AA:BB:CC",
            uidDecimal = "78298060",
            uidDecimalReversed = "3434850820",
            tagType = "NTAG215",
            technologies = listOf("NFC-A", "NDEF"),
            ndefRecords = listOf(DecodedNdefRecord.Text("Sample", "en", "UTF-8", "02 65 6E", 3))
        )
        val payment = TagScanResult(
            timestampMs = 1700000001000L,
            uidHex = "08:11:22:33",
            uidDecimal = "135340595",
            uidDecimalReversed = "857870600",
            tagType = "Contactless Payment Card (EMV)",
            technologies = listOf("NFC-A", "ISO-DEP"),
            isPaymentCard = true
        )
        val csv = CsvExporter.export(listOf(normal, payment))
        assertTrue(csv.contains("\"'=SUM(A1:A2)\""))
        assertTrue(csv.contains("\"Quote \"\"test\"\"\""))
        assertTrue(csv.contains("Payment card detected (no data stored)"))
    }
}
