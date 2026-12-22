package com.example.domain.parser

import com.example.domain.model.DecodedNdefRecord
import com.example.domain.model.TagScanResult
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * RFC 4180 CSV exporter with spreadsheet formula-injection neutralization.
 * Payment card rows intentionally omit all payload/hex data.
 */
object CsvExporter {

    private val isoFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    fun export(records: List<TagScanResult>): String {
        val sb = StringBuilder()
        sb.appendLine(
            "Timestamp,Custom Name,UID Hex,UID Decimal,Tag Type,Technologies,ATQA,SAK,ATS,Memory Bytes,Writable,Payment Card,NDEF Summary,Note"
        )
        for (item in records) {
            val timestamp = Instant.ofEpochMilli(item.timestampMs)
                .atZone(ZoneId.systemDefault())
                .format(isoFormatter)
            val summary = if (item.isPaymentCard) {
                "Payment card detected (no data stored)"
            } else {
                item.ndefRecords.joinToString(" | ") { summarizeRecord(it) }
            }
            val columns = listOf(
                timestamp,
                item.customName,
                item.uidHex,
                item.uidDecimal,
                item.tagType,
                item.technologies.joinToString("; "),
                item.atqa.orEmpty(),
                item.sak.orEmpty(),
                item.ats.orEmpty(),
                item.memorySizeBytes?.toString().orEmpty(),
                item.isWritable?.let { if (it) "Yes" else "No" }.orEmpty(),
                if (item.isPaymentCard) "Yes" else "No",
                summary,
                item.note
            )
            sb.appendLine(columns.joinToString(",") { escapeCsvCell(it) })
        }
        return sb.toString()
    }

    private fun summarizeRecord(record: DecodedNdefRecord): String = when (record) {
        is DecodedNdefRecord.Text -> "Text(${record.languageCode}): ${record.text}"
        is DecodedNdefRecord.Uri -> "URI: ${record.uri}"
        is DecodedNdefRecord.VCard -> "vCard: ${record.fullName}"
        is DecodedNdefRecord.Wifi -> "Wi-Fi: ${record.ssid} (${record.authType})"
        is DecodedNdefRecord.Mime -> "MIME(${record.mimeType})"
        is DecodedNdefRecord.External -> "External(${record.domainType})"
        is DecodedNdefRecord.Empty -> "Empty"
        is DecodedNdefRecord.Unknown -> "Unknown(${record.typeName})"
    }

    internal fun escapeCsvCell(value: String): String {
        val sanitized = if (value.isNotEmpty() && value[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
            "'$value"
        } else {
            value
        }
        val escaped = sanitized.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
