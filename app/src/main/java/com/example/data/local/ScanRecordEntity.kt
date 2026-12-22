package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "scan_history")
data class ScanRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampMs: Long,
    val customName: String,
    val note: String,
    val uidHex: String,
    val uidDecimal: String,
    val uidDecimalReversed: String,
    val tagType: String,
    val technologiesCsv: String,
    val atqa: String?,
    val sak: String?,
    val ats: String?,
    val memorySizeBytes: Int?,
    val maxNdefSizeBytes: Int?,
    val isWritable: Boolean?,
    val isReadOnly: Boolean?,
    val isPaymentCard: Boolean,
    val isDemo: Boolean,
    val isEmptyTag: Boolean,
    val rawNdefHex: String,
    val ndefSerialized: String,
    val ultralightSerialized: String,
    val mifareSerialized: String,
    val mifareStatusMessage: String?,
    val warningMessage: String?
)
