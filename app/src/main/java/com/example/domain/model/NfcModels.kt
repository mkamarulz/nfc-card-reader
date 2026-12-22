package com.example.domain.model

sealed class DecodedNdefRecord {
    abstract val rawHex: String
    abstract val typeLabel: String
    abstract val payloadSizeBytes: Int

    data class Text(
        val text: String,
        val languageCode: String,
        val encoding: String,
        override val rawHex: String,
        override val payloadSizeBytes: Int
    ) : DecodedNdefRecord() {
        override val typeLabel: String = "Text"
    }

    data class Uri(
        val uri: String,
        val prefixCode: Int,
        override val rawHex: String,
        override val payloadSizeBytes: Int
    ) : DecodedNdefRecord() {
        override val typeLabel: String = "URI"
    }

    data class VCard(
        val fullName: String,
        val organization: String?,
        val title: String?,
        val phone: String?,
        val email: String?,
        val website: String?,
        val address: String?,
        val rawText: String,
        override val rawHex: String,
        override val payloadSizeBytes: Int
    ) : DecodedNdefRecord() {
        override val typeLabel: String = "vCard"
    }

    data class Wifi(
        val ssid: String,
        val authType: String,
        val encryptionType: String,
        val networkKey: String,
        override val rawHex: String,
        override val payloadSizeBytes: Int
    ) : DecodedNdefRecord() {
        override val typeLabel: String = "Wi-Fi"
    }

    data class Mime(
        val mimeType: String,
        val textPreview: String?,
        override val rawHex: String,
        override val payloadSizeBytes: Int
    ) : DecodedNdefRecord() {
        override val typeLabel: String = "MIME"
    }

    data class External(
        val domainType: String,
        val textPreview: String?,
        override val rawHex: String,
        override val payloadSizeBytes: Int
    ) : DecodedNdefRecord() {
        override val typeLabel: String = "External"
    }

    data class Empty(
        override val rawHex: String = "",
        override val payloadSizeBytes: Int = 0
    ) : DecodedNdefRecord() {
        override val typeLabel: String = "Empty"
    }

    data class Unknown(
        val tnfName: String,
        val typeName: String,
        override val rawHex: String,
        override val payloadSizeBytes: Int
    ) : DecodedNdefRecord() {
        override val typeLabel: String = tnfName
    }
}

data class UltralightPage(
    val pageIndex: Int,
    val hexData: String,
    val ascii: String,
    val label: String? = null,
    val readable: Boolean = true
)

data class MifareClassicBlock(
    val blockIndex: Int,
    val hexData: String,
    val ascii: String,
    val isTrailer: Boolean = false
)

enum class SectorStatus {
    READ_DEFAULT_KEY,
    LOCKED,
    UNSUPPORTED
}

data class MifareClassicSector(
    val sectorIndex: Int,
    val status: SectorStatus,
    val keyUsed: String? = null,
    val blocks: List<MifareClassicBlock> = emptyList(),
    val note: String? = null
)

data class TagScanResult(
    val id: Long = 0L,
    val timestampMs: Long = System.currentTimeMillis(),
    val customName: String = "",
    val note: String = "",
    val uidHex: String,
    val uidDecimal: String,
    val uidDecimalReversed: String,
    val tagType: String,
    val technologies: List<String>,
    val atqa: String? = null,
    val sak: String? = null,
    val ats: String? = null,
    val memorySizeBytes: Int? = null,
    val maxNdefSizeBytes: Int? = null,
    val isWritable: Boolean? = null,
    val isReadOnly: Boolean? = null,
    val isPaymentCard: Boolean = false,
    val isDemo: Boolean = false,
    val isEmptyTag: Boolean = false,
    val ndefRecords: List<DecodedNdefRecord> = emptyList(),
    val rawNdefHex: String = "",
    val ultralightPages: List<UltralightPage> = emptyList(),
    val mifareSectors: List<MifareClassicSector> = emptyList(),
    val mifareStatusMessage: String? = null,
    val warningMessage: String? = null
) {
    val displayTitle: String
        get() = customName.ifBlank {
            when {
                isPaymentCard -> "Payment Card"
                else -> tagType
            }
        }
}

enum class WriteRecordType {
    TEXT,
    URL
}

sealed class NfcHardwareStatus {
    data object SupportedEnabled : NfcHardwareStatus()
    data object SupportedDisabled : NfcHardwareStatus()
    data object Unsupported : NfcHardwareStatus()
}

sealed class ScanUiMessage {
    data class Error(val title: String, val detail: String) : ScanUiMessage()
    data class Info(val title: String, val detail: String) : ScanUiMessage()
}

sealed class WriteState {
    data object Idle : WriteState()
    data object WaitingForTag : WriteState()
    data class ConfirmOverwrite(
        val existingSummary: String,
        val tagUidHex: String,
        val maxSizeBytes: Int,
        val payloadSizeBytes: Int
    ) : WriteState()
    data object Writing : WriteState()
    data class Success(val message: String, val tagUidHex: String, val isDemo: Boolean = false) : WriteState()
    data class Error(val title: String, val message: String) : WriteState()
}
