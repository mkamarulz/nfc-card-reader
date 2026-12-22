package com.example.data.nfc

import com.example.domain.model.DecodedNdefRecord
import com.example.domain.model.MifareClassicBlock
import com.example.domain.model.MifareClassicSector
import com.example.domain.model.SectorStatus
import com.example.domain.model.TagScanResult
import com.example.domain.model.UltralightPage
import com.example.domain.parser.HexUtils
import com.example.domain.parser.NdefPayloadParser
import java.nio.charset.StandardCharsets

/**
 * Provides realistic sample NFC tags for Demo Mode so every screen and decoder
 * can be explored without physical NFC hardware.
 */
object DemoTagFactory {

    data class DemoSample(
        val id: String,
        val label: String,
        val subtitle: String,
        val build: () -> TagScanResult
    )

    val samples: List<DemoSample> = listOf(
        DemoSample(
            id = "ntag215_url",
            label = "NTAG215 • URL",
            subtitle = "Website link + page map",
            build = ::buildNtag215Url
        ),
        DemoSample(
            id = "wifi_tag",
            label = "Wi-Fi Tag",
            subtitle = "WPA2 guest credentials",
            build = ::buildWifiTag
        ),
        DemoSample(
            id = "vcard",
            label = "vCard Badge",
            subtitle = "Business contact record",
            build = ::buildVCardTag
        ),
        DemoSample(
            id = "text_note",
            label = "Text Label",
            subtitle = "UTF-8 inventory note",
            build = ::buildTextTag
        ),
        DemoSample(
            id = "mifare_classic",
            label = "Classic 1K",
            subtitle = "Mixed default & locked sectors",
            build = ::buildMifareClassicTag
        ),
        DemoSample(
            id = "payment_card",
            label = "Payment Card",
            subtitle = "Privacy-safe EMV detection",
            build = ::buildPaymentCardTag
        ),
        DemoSample(
            id = "empty_tag",
            label = "Empty Tag",
            subtitle = "Blank writable NFC-A",
            build = ::buildEmptyTag
        )
    )

    private fun buildNtag215Url(): TagScanResult {
        val uidBytes = HexUtils.hexToBytes("04 A2 3F 82 5C 61 80")
        val uriPayload = NdefPayloadParser.encodeUriPayload("https://developer.android.com/develop/connectivity/nfc")
        val record = NdefPayloadParser.parseUriPayload(uriPayload)
        val rawHex = HexUtils.bytesToHex(uriPayload, " ")
        val pages = listOf(
            UltralightPage(0, "04 A2 3F 1E", "..?.", "UID0–2 / BCC0"),
            UltralightPage(1, "82 5C 61 80", ".\\a.", "UID3–6"),
            UltralightPage(2, "3C 48 00 00", "<H..", "BCC1 / Lock Bytes"),
            UltralightPage(3, "E1 10 3E 00", "..>.", "Capability Container (CC)"),
            UltralightPage(4, "03 31 D1 01", ".1..", "NDEF TLV Start"),
            UltralightPage(5, "2D 55 04 64", "-U.d", "URI Record"),
            UltralightPage(6, "65 76 65 6C", "evel"),
            UltralightPage(7, "6F 70 65 72", "oper"),
            UltralightPage(8, "2E 61 6E 64", ".and"),
            UltralightPage(9, "72 6F 69 64", "roid"),
            UltralightPage(10, "2E 63 6F 6D", ".com"),
            UltralightPage(11, "2F 64 65 76", "/dev")
        )
        return TagScanResult(
            customName = "Android NFC Docs",
            note = "Demo NTAG215 sticker taped near workbench",
            uidHex = HexUtils.bytesToHex(uidBytes, ":"),
            uidDecimal = HexUtils.bytesToUnsignedDecimal(uidBytes),
            uidDecimalReversed = HexUtils.bytesToUnsignedDecimal(uidBytes, reversed = true),
            tagType = "NTAG215 (NFC Forum Type 2)",
            technologies = listOf("NFC-A (ISO 14443-3A)", "NDEF", "MIFARE Ultralight"),
            atqa = "00 44",
            sak = "0x00",
            memorySizeBytes = 504,
            maxNdefSizeBytes = 492,
            isWritable = true,
            isReadOnly = false,
            isDemo = true,
            ndefRecords = listOf(record),
            rawNdefHex = rawHex,
            ultralightPages = pages
        )
    }

    private fun buildWifiTag(): TagScanResult {
        val uidBytes = HexUtils.hexToBytes("04 7B 19 4A 2E 6B 81")
        // Build authentic WSC TLV payload: Credential(0x100E) containing SSID, Auth(WPA2=0x0020), Enc(AES=0x0008), Key
        val ssidBytes = "StudioGuest-5G".toByteArray(StandardCharsets.UTF_8)
        val keyBytes = "CoffeeAndNFC2026".toByteArray(StandardCharsets.UTF_8)
        fun tlv(tag: Int, value: ByteArray): ByteArray = byteArrayOf(
            ((tag shr 8) and 0xFF).toByte(), (tag and 0xFF).toByte(),
            ((value.size shr 8) and 0xFF).toByte(), (value.size and 0xFF).toByte()
        ) + value
        val inner = tlv(0x1045, ssidBytes) +
            tlv(0x1003, byteArrayOf(0x00, 0x20)) +
            tlv(0x100F, byteArrayOf(0x00, 0x08)) +
            tlv(0x1027, keyBytes)
        val payload = tlv(0x100E, inner)
        val wifiRecord = NdefPayloadParser.parseWifiWsc(payload)
        return TagScanResult(
            customName = "Guest Wi-Fi Stand",
            note = "Lobby reception desk tap-to-join tag",
            uidHex = HexUtils.bytesToHex(uidBytes, ":"),
            uidDecimal = HexUtils.bytesToUnsignedDecimal(uidBytes),
            uidDecimalReversed = HexUtils.bytesToUnsignedDecimal(uidBytes, reversed = true),
            tagType = "NTAG213 (NFC Forum Type 2)",
            technologies = listOf("NFC-A (ISO 14443-3A)", "NDEF", "MIFARE Ultralight"),
            atqa = "00 44",
            sak = "0x00",
            memorySizeBytes = 144,
            maxNdefSizeBytes = 137,
            isWritable = false,
            isReadOnly = true,
            isDemo = true,
            ndefRecords = listOf(wifiRecord),
            rawNdefHex = HexUtils.bytesToHex(payload, " ")
        )
    }

    private fun buildVCardTag(): TagScanResult {
        val uidBytes = HexUtils.hexToBytes("04 D4 88 12 9B 55 80")
        val vcardText = """
            BEGIN:VCARD
            VERSION:3.0
            FN:Maya Chen
            ORG:SignalCraft Hardware Lab
            TITLE:Lead RF Engineer
            TEL:+1-415-555-0194
            EMAIL:maya.chen@signalcraft.example
            URL:https://signalcraft.example
            ADR:;;742 Market St;San Francisco;CA;94103;USA
            END:VCARD
        """.trimIndent()
        val payload = vcardText.toByteArray(StandardCharsets.UTF_8)
        val record = NdefPayloadParser.parseVCard(payload)
        return TagScanResult(
            customName = "Maya Chen Card",
            note = "Conference booth digital business card",
            uidHex = HexUtils.bytesToHex(uidBytes, ":"),
            uidDecimal = HexUtils.bytesToUnsignedDecimal(uidBytes),
            uidDecimalReversed = HexUtils.bytesToUnsignedDecimal(uidBytes, reversed = true),
            tagType = "NFC Forum Type 4 (ISO-DEP)",
            technologies = listOf("NFC-A (ISO 14443-3A)", "ISO-DEP (ISO 14443-4)", "NDEF"),
            atqa = "00 04",
            sak = "0x20",
            ats = "75 77 81 02 80",
            memorySizeBytes = 2048,
            maxNdefSizeBytes = 2040,
            isWritable = true,
            isReadOnly = false,
            isDemo = true,
            ndefRecords = listOf(record),
            rawNdefHex = HexUtils.bytesToHex(payload, " ")
        )
    }

    private fun buildTextTag(): TagScanResult {
        val uidBytes = HexUtils.hexToBytes("E0 04 01 50 9A 4B 11 22")
        val textPayload = NdefPayloadParser.encodeTextPayload("Shelf B-14 • Oscilloscope Probes (x4)", "en")
        val record = NdefPayloadParser.parseTextPayload(textPayload)
        val mimePayload = "{\"bin\":\"B-14\",\"qty\":4,\"calibrated\":true}".toByteArray(StandardCharsets.UTF_8)
        val mimeRecord = NdefPayloadParser.parseRecord(
            NdefPayloadParser.TNF_MIME_MEDIA,
            "application/json".toByteArray(StandardCharsets.US_ASCII),
            mimePayload
        )
        return TagScanResult(
            customName = "Lab Bin B-14",
            note = "Equipment cage inventory tag (NFC-V)",
            uidHex = HexUtils.bytesToHex(uidBytes, ":"),
            uidDecimal = HexUtils.bytesToUnsignedDecimal(uidBytes),
            uidDecimalReversed = HexUtils.bytesToUnsignedDecimal(uidBytes, reversed = true),
            tagType = "ISO 15693 (NFC-V) Tag",
            technologies = listOf("NFC-V (ISO 15693)", "NDEF"),
            memorySizeBytes = 256,
            maxNdefSizeBytes = 240,
            isWritable = true,
            isReadOnly = false,
            isDemo = true,
            ndefRecords = listOf(record, mimeRecord),
            rawNdefHex = HexUtils.bytesToHex(textPayload + mimePayload, " ")
        )
    }

    private fun buildMifareClassicTag(): TagScanResult {
        val uidBytes = HexUtils.hexToBytes("A4 3C 91 7F")
        val sectors = listOf(
            MifareClassicSector(
                sectorIndex = 0,
                status = SectorStatus.READ_DEFAULT_KEY,
                keyUsed = "Key A: A0 A1 A2 A3 A4 A5 (MAD)",
                blocks = listOf(
                    MifareClassicBlock(0, "A4 3C 91 7F 76 08 04 00 62 63 64 65 66 67 68 69", ".<..v...bcdefghi"),
                    MifareClassicBlock(1, "14 01 03 E1 03 E1 03 E1 03 E1 03 E1 03 E1 03 E1", "................"),
                    MifareClassicBlock(2, "03 E1 03 E1 03 E1 03 E1 03 E1 03 E1 03 E1 03 E1", "................"),
                    MifareClassicBlock(3, "A0 A1 A2 A3 A4 A5 78 77 88 C1 FF FF FF FF FF FF", "......xw........", isTrailer = true)
                )
            ),
            MifareClassicSector(
                sectorIndex = 1,
                status = SectorStatus.READ_DEFAULT_KEY,
                keyUsed = "Key A: D3 F7 D3 F7 D3 F7 (NFC Forum)",
                blocks = listOf(
                    MifareClassicBlock(4, "03 0F D1 01 0B 54 02 65 6E 4C 6F 62 62 79 20 34", ".....T.enLobby 4"),
                    MifareClassicBlock(5, "FE 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00", "................"),
                    MifareClassicBlock(6, "00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00", "................"),
                    MifareClassicBlock(7, "D3 F7 D3 F7 D3 F7 7F 07 88 40 FF FF FF FF FF FF", ".........@......", isTrailer = true)
                )
            ),
            MifareClassicSector(
                sectorIndex = 2,
                status = SectorStatus.LOCKED,
                note = "Protected by non-default key (skipped)"
            ),
            MifareClassicSector(
                sectorIndex = 3,
                status = SectorStatus.LOCKED,
                note = "Protected by non-default key (skipped)"
            )
        )
        val textPayload = NdefPayloadParser.encodeTextPayload("Lobby 4", "en")
        return TagScanResult(
            customName = "Building Access Keyfob",
            note = "Partial public sectors readable; access sectors locked",
            uidHex = HexUtils.bytesToHex(uidBytes, ":"),
            uidDecimal = HexUtils.bytesToUnsignedDecimal(uidBytes),
            uidDecimalReversed = HexUtils.bytesToUnsignedDecimal(uidBytes, reversed = true),
            tagType = "MIFARE Classic 1K",
            technologies = listOf("NFC-A (ISO 14443-3A)", "MIFARE Classic", "NDEF"),
            atqa = "00 04",
            sak = "0x08",
            memorySizeBytes = 1024,
            maxNdefSizeBytes = 716,
            isWritable = false,
            isReadOnly = false,
            isDemo = true,
            ndefRecords = listOf(NdefPayloadParser.parseTextPayload(textPayload)),
            rawNdefHex = HexUtils.bytesToHex(textPayload, " "),
            mifareSectors = sectors,
            mifareStatusMessage = "Read 2/4 sample sectors using default public keys (2 locked)."
        )
    }

    private fun buildPaymentCardTag(): TagScanResult {
        val uidBytes = HexUtils.hexToBytes("08 B1 22 C4")
        return TagScanResult(
            customName = "",
            note = "",
            uidHex = HexUtils.bytesToHex(uidBytes, ":"),
            uidDecimal = HexUtils.bytesToUnsignedDecimal(uidBytes),
            uidDecimalReversed = HexUtils.bytesToUnsignedDecimal(uidBytes, reversed = true),
            tagType = "Contactless Payment Card (EMV)",
            technologies = listOf("NFC-A (ISO 14443-3A)", "ISO-DEP (ISO 14443-4)"),
            atqa = "00 04",
            sak = "0x20",
            isPaymentCard = true,
            isWritable = false,
            isReadOnly = true,
            isDemo = true,
            warningMessage = "Payment card detected. Card numbers and banking data are never read or stored."
        )
    }

    private fun buildEmptyTag(): TagScanResult {
        val uidBytes = HexUtils.hexToBytes("04 51 9E 22 7D 4C 80")
        return TagScanResult(
            customName = "",
            note = "",
            uidHex = HexUtils.bytesToHex(uidBytes, ":"),
            uidDecimal = HexUtils.bytesToUnsignedDecimal(uidBytes),
            uidDecimalReversed = HexUtils.bytesToUnsignedDecimal(uidBytes, reversed = true),
            tagType = "NTAG213 (NFC Forum Type 2)",
            technologies = listOf("NFC-A (ISO 14443-3A)", "NDEF Formatable", "MIFARE Ultralight"),
            atqa = "00 44",
            sak = "0x00",
            memorySizeBytes = 144,
            maxNdefSizeBytes = 137,
            isWritable = true,
            isReadOnly = false,
            isEmptyTag = true,
            isDemo = true
        )
    }
}
