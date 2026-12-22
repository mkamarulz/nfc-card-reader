package com.example.data.nfc

import android.nfc.Tag
import android.nfc.TagLostException
import android.nfc.tech.IsoDep
import android.nfc.tech.MifareClassic
import android.nfc.tech.MifareUltralight
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.nfc.tech.NfcA
import android.nfc.tech.NfcB
import android.nfc.tech.NfcF
import android.nfc.tech.NfcV
import com.example.domain.model.DecodedNdefRecord
import com.example.domain.model.MifareClassicBlock
import com.example.domain.model.MifareClassicSector
import com.example.domain.model.SectorStatus
import com.example.domain.model.TagScanResult
import com.example.domain.model.UltralightPage
import com.example.domain.parser.EmvDetector
import com.example.domain.parser.HexUtils
import com.example.domain.parser.NdefPayloadParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

sealed class TagReadOutcome {
    data class Success(val result: TagScanResult) : TagReadOutcome()
    data class Failure(val title: String, val message: String) : TagReadOutcome()
}

/**
 * Off-main-thread NFC tag reader supporting NFC-A, NFC-B, NFC-F, NFC-V, ISO-DEP,
 * NDEF, MIFARE Ultralight, and MIFARE Classic (default public keys only).
 */
class NfcTagReader {

    private val defaultClassicKeys: List<Pair<String, ByteArray>> = listOf(
        "FF FF FF FF FF FF (Factory Default)" to MifareClassic.KEY_DEFAULT,
        "A0 A1 A2 A3 A4 A5 (MAD)" to MifareClassic.KEY_MIFARE_APPLICATION_DIRECTORY,
        "D3 F7 D3 F7 D3 F7 (NFC Forum)" to MifareClassic.KEY_NFC_FORUM,
        "00 00 00 00 00 00 (Zero)" to ByteArray(6)
    )

    suspend fun readTag(tag: Tag): TagReadOutcome = withContext(Dispatchers.IO) {
        val uidBytes = tag.id ?: ByteArray(0)
        val uidHex = HexUtils.bytesToHex(uidBytes, ":").ifBlank { "Unknown" }
        val uidDecimal = HexUtils.bytesToUnsignedDecimal(uidBytes, reversed = false)
        val uidDecimalReversed = HexUtils.bytesToUnsignedDecimal(uidBytes, reversed = true)
        val techList = tag.techList.orEmpty().map { simplifyTechName(it) }.distinct()

        try {
            // 1. Gather basic RF handshake parameters (ATQA / SAK / ATS)
            var atqa: String? = null
            var sak: String? = null
            var ats: String? = null

            NfcA.get(tag)?.let { nfcA ->
                atqa = HexUtils.formatAtqa(nfcA.atqa)
                sak = HexUtils.formatSak(nfcA.sak)
            }

            // 2. Privacy-first EMV payment card check via ISO-DEP SELECT PPSE
            var isPaymentCard = false
            IsoDep.get(tag)?.let { isoDep ->
                try {
                    isoDep.connect()
                    isoDep.timeout = 2500
                    val historical = isoDep.historicalBytes ?: isoDep.hiLayerResponse
                    if (historical != null && historical.isNotEmpty()) {
                        ats = HexUtils.bytesToHex(historical, " ")
                    }
                    val ppseResponse = runCatching {
                        isoDep.transceive(EmvDetector.SELECT_PPSE_APDU)
                    }.getOrNull()
                    if (EmvDetector.isPaymentPpseResponse(ppseResponse)) {
                        isPaymentCard = true
                    }
                } finally {
                    runCatching { isoDep.close() }
                }
            }

            // If payment card detected, STOP immediately and store zero card payload data!
            if (isPaymentCard) {
                return@withContext TagReadOutcome.Success(
                    TagScanResult(
                        uidHex = uidHex,
                        uidDecimal = uidDecimal,
                        uidDecimalReversed = uidDecimalReversed,
                        tagType = "Contactless Payment Card (EMV)",
                        technologies = techList,
                        atqa = atqa,
                        sak = sak,
                        ats = ats,
                        isPaymentCard = true,
                        isWritable = false,
                        isReadOnly = true,
                        warningMessage = "Payment card detected. Card numbers and banking data are never read or stored."
                    )
                )
            }

            // 3. Read NDEF message if supported
            var ndefRecords: List<DecodedNdefRecord> = emptyList()
            var rawNdefHex = ""
            var maxNdefSize: Int? = null
            var isWritable: Boolean? = null
            var isReadOnly: Boolean? = null
            var isEmptyTag = false
            var warning: String? = null
            var tagTypeHint: String? = null

            Ndef.get(tag)?.let { ndef ->
                try {
                    ndef.connect()
                    maxNdefSize = ndef.maxSize
                    isWritable = ndef.isWritable
                    isReadOnly = !ndef.isWritable
                    tagTypeHint = friendlyNdefType(ndef.type)
                    val message = try {
                        ndef.ndefMessage
                    } catch (e: IOException) {
                        warning = "Could not read NDEF payload (${e.localizedMessage ?: "I/O error"})."
                        null
                    } catch (e: Exception) {
                        warning = "Tag contains an unsupported or malformed NDEF message."
                        null
                    }
                    if (message != null && message.records.isNotEmpty()) {
                        rawNdefHex = HexUtils.bytesToHex(message.toByteArray(), " ")
                        ndefRecords = message.records.map { record ->
                            NdefPayloadParser.parseRecord(
                                tnf = record.tnf,
                                type = record.type ?: ByteArray(0),
                                payload = record.payload ?: ByteArray(0)
                            )
                        }
                        if (ndefRecords.all { it is DecodedNdefRecord.Empty }) {
                            isEmptyTag = true
                        }
                    } else if (warning == null) {
                        isEmptyTag = true
                    }
                } finally {
                    runCatching { ndef.close() }
                }
            } ?: run {
                if (NdefFormatable.get(tag) != null) {
                    isEmptyTag = true
                    isWritable = true
                    isReadOnly = false
                }
            }

            // 4. Read MIFARE Ultralight / NTAG pages if supported
            var ultralightPages: List<UltralightPage> = emptyList()
            var memorySizeBytes: Int? = maxNdefSize

            MifareUltralight.get(tag)?.let { ul ->
                try {
                    ul.connect()
                    ul.timeout = 2500
                    val ulType = when (ul.type) {
                        MifareUltralight.TYPE_ULTRALIGHT_C -> "MIFARE Ultralight C"
                        MifareUltralight.TYPE_ULTRALIGHT -> "MIFARE Ultralight / NTAG"
                        else -> "MIFARE Ultralight"
                    }
                    if (tagTypeHint == null) tagTypeHint = ulType

                    val pages = readUltralightPagesSafely(ul)
                    ultralightPages = pages
                    if (pages.isNotEmpty()) {
                        val ccSize = inferNtagMemoryFromCc(pages)
                        memorySizeBytes = ccSize ?: (pages.size * 4)
                        tagTypeHint = refineUltralightType(pages, ulType)
                    }
                } catch (_: TagLostException) {
                    warning = "Tag moved away before all memory pages could be read."
                } catch (_: IOException) {
                    warning = warning ?: "Partial read: some Ultralight pages could not be accessed."
                } finally {
                    runCatching { ul.close() }
                }
            }

            // 5. Read MIFARE Classic sectors (default public keys ONLY)
            var mifareSectors: List<MifareClassicSector> = emptyList()
            var mifareStatusMessage: String? = null

            val classic = runCatching { MifareClassic.get(tag) }.getOrNull()
            if (classic != null) {
                try {
                    classic.connect()
                    classic.timeout = 3000
                    tagTypeHint = when (classic.type) {
                        MifareClassic.TYPE_CLASSIC -> when (classic.size) {
                            MifareClassic.SIZE_MINI -> "MIFARE Classic Mini (320 B)"
                            MifareClassic.SIZE_1K -> "MIFARE Classic 1K"
                            MifareClassic.SIZE_2K -> "MIFARE Classic 2K"
                            MifareClassic.SIZE_4K -> "MIFARE Classic 4K"
                            else -> "MIFARE Classic"
                        }
                        MifareClassic.TYPE_PLUS -> "MIFARE Plus"
                        MifareClassic.TYPE_PRO -> "MIFARE Pro"
                        else -> "MIFARE Classic"
                    }
                    memorySizeBytes = classic.size
                    mifareSectors = readClassicSectorsWithDefaultKeys(classic)
                    val unlockedCount = mifareSectors.count { it.status == SectorStatus.READ_DEFAULT_KEY }
                    val lockedCount = mifareSectors.count { it.status == SectorStatus.LOCKED }
                    mifareStatusMessage = "Read $unlockedCount/${mifareSectors.size} sectors using default public keys ($lockedCount locked)."
                } catch (_: TagLostException) {
                    mifareStatusMessage = "Tag removed too early while reading MIFARE Classic sectors."
                } catch (_: IOException) {
                    mifareStatusMessage = "MIFARE Classic I/O interrupted; some sectors could not be read."
                } finally {
                    runCatching { classic.close() }
                }
            } else if (techList.any { it.contains("MifareClassic", ignoreCase = true) }) {
                mifareStatusMessage = "This phone's NFC chipset does not support MIFARE Classic hardware commands."
            }

            // 6. Infer type/memory for NFC-V, NFC-F, NFC-B tags when not otherwise identified
            if (tagTypeHint == null) {
                tagTypeHint = inferTagTypeFromTech(techList, sak)
            }
            if (memorySizeBytes == null) {
                NfcV.get(tag)?.let { memorySizeBytes = readNfcVMemorySize(it) }
            }

            val finalType = tagTypeHint ?: "NFC Tag"
            val result = TagScanResult(
                uidHex = uidHex,
                uidDecimal = uidDecimal,
                uidDecimalReversed = uidDecimalReversed,
                tagType = finalType,
                technologies = techList,
                atqa = atqa,
                sak = sak,
                ats = ats,
                memorySizeBytes = memorySizeBytes,
                maxNdefSizeBytes = maxNdefSize,
                isWritable = isWritable,
                isReadOnly = isReadOnly,
                isPaymentCard = false,
                isDemo = false,
                isEmptyTag = isEmptyTag && ultralightPages.isEmpty() && mifareSectors.isEmpty() || (isEmptyTag && ndefRecords.isEmpty()),
                ndefRecords = ndefRecords,
                rawNdefHex = rawNdefHex,
                ultralightPages = ultralightPages,
                mifareSectors = mifareSectors,
                mifareStatusMessage = mifareStatusMessage,
                warningMessage = warning
            )
            TagReadOutcome.Success(result)
        } catch (_: TagLostException) {
            TagReadOutcome.Failure(
                title = "Tag Removed Too Early",
                message = "Hold the tag steady against the back of your phone until scanning completes."
            )
        } catch (e: IOException) {
            TagReadOutcome.Failure(
                title = "Communication Error",
                message = "Could not finish reading the tag (${e.localizedMessage ?: "I/O error"}). Try repositioning the card."
            )
        } catch (_: SecurityException) {
            TagReadOutcome.Failure(
                title = "NFC Access Denied",
                message = "Android blocked access to this tag. Check that NFC is enabled and try again."
            )
        } catch (e: Exception) {
            TagReadOutcome.Failure(
                title = "Unsupported Tag Format",
                message = "This tag could not be decoded (${e.localizedMessage ?: "unexpected format"})."
            )
        }
    }

    private fun readUltralightPagesSafely(ul: MifareUltralight): List<UltralightPage> {
        val result = mutableListOf<UltralightPage>()
        var pageOffset = 0
        // Cap at 256 pages (1 KB) to keep scans snappy and prevent infinite loops on quirks
        while (pageOffset < 256) {
            val chunk = try {
                ul.readPages(pageOffset)
            } catch (_: IOException) {
                break
            }
            if (chunk == null || chunk.size < 16) break
            // Stop on wrap-around back to page 0 (some Ultralight clones wrap silently)
            if (pageOffset > 0 && result.size >= 4) {
                val p0Hex = result[0].hexData
                val currentHex = HexUtils.bytesToHex(chunk.copyOfRange(0, 4), " ")
                if (currentHex == p0Hex) break
            }
            for (i in 0 until 4) {
                val pageNum = pageOffset + i
                val slice = chunk.copyOfRange(i * 4, (i + 1) * 4)
                result.add(
                    UltralightPage(
                        pageIndex = pageNum,
                        hexData = HexUtils.bytesToHex(slice, " "),
                        ascii = HexUtils.bytesToAscii(slice),
                        label = labelUltralightPage(pageNum),
                        readable = true
                    )
                )
            }
            // If CC byte is known, stop after advertised NTAG memory + 5 config pages
            if (pageOffset == 0) {
                val ccSize = inferNtagMemoryFromCc(result)
                if (ccSize != null && ccSize > 0) {
                    val maxExpectedPages = (ccSize / 4) + 9
                    if (result.size >= maxExpectedPages) break
                }
            }
            pageOffset += 4
        }
        return result
    }

    private fun inferNtagMemoryFromCc(pages: List<UltralightPage>): Int? {
        val ccPage = pages.firstOrNull { it.pageIndex == 3 } ?: return null
        val bytes = runCatching { HexUtils.hexToBytes(ccPage.hexData) }.getOrNull() ?: return null
        if (bytes.size == 4 && (bytes[0].toInt() and 0xFF) == 0xE1) {
            val sizeByte = bytes[2].toInt() and 0xFF
            if (sizeByte > 0) return sizeByte * 8
        }
        return null
    }

    private fun refineUltralightType(pages: List<UltralightPage>, fallback: String): String {
        val ccBytes = inferNtagMemoryFromCc(pages) ?: return fallback
        return when (ccBytes) {
            144 -> "NTAG213 (NFC Forum Type 2)"
            496, 504 -> "NTAG215 (NFC Forum Type 2)"
            868, 888 -> "NTAG216 (NFC Forum Type 2)"
            48 -> "MIFARE Ultralight (48 B User)"
            else -> "$fallback ($ccBytes B)"
        }
    }

    private fun labelUltralightPage(page: Int): String? = when (page) {
        0 -> "UID0–2 / BCC0"
        1 -> "UID3–6"
        2 -> "BCC1 / Lock Bytes"
        3 -> "Capability Container (CC)"
        else -> null
    }

    private fun readClassicSectorsWithDefaultKeys(classic: MifareClassic): List<MifareClassicSector> {
        val sectors = mutableListOf<MifareClassicSector>()
        for (sector in 0 until classic.sectorCount) {
            var matchedKeyName: String? = null
            var authed = false
            for ((name, key) in defaultClassicKeys) {
                val okA = runCatching { classic.authenticateSectorWithKeyA(sector, key) }.getOrDefault(false)
                if (okA) {
                    matchedKeyName = "Key A: $name"
                    authed = true
                    break
                }
                val okB = runCatching { classic.authenticateSectorWithKeyB(sector, key) }.getOrDefault(false)
                if (okB) {
                    matchedKeyName = "Key B: $name"
                    authed = true
                    break
                }
            }
            if (!authed) {
                sectors.add(
                    MifareClassicSector(
                        sectorIndex = sector,
                        status = SectorStatus.LOCKED,
                        note = "Protected by non-default key (skipped)"
                    )
                )
                continue
            }

            val firstBlock = classic.sectorToBlock(sector)
            val blockCount = classic.getBlockCountInSector(sector)
            val blocks = mutableListOf<MifareClassicBlock>()
            var readError = false
            for (b in 0 until blockCount) {
                val blockIdx = firstBlock + b
                try {
                    val data = classic.readBlock(blockIdx)
                    blocks.add(
                        MifareClassicBlock(
                            blockIndex = blockIdx,
                            hexData = HexUtils.bytesToHex(data, " "),
                            ascii = HexUtils.bytesToAscii(data),
                            isTrailer = b == blockCount - 1
                        )
                    )
                } catch (_: IOException) {
                    readError = true
                }
            }
            sectors.add(
                MifareClassicSector(
                    sectorIndex = sector,
                    status = SectorStatus.READ_DEFAULT_KEY,
                    keyUsed = matchedKeyName,
                    blocks = blocks,
                    note = if (readError) "Some blocks could not be read" else null
                )
            )
        }
        return sectors
    }

    private fun readNfcVMemorySize(nfcV: NfcV): Int? = runCatching {
        nfcV.connect()
        // ISO 15693 Get System Information command
        val cmd = byteArrayOf(0x02, 0x2B)
        val resp = nfcV.transceive(cmd)
        if (resp != null && resp.size >= 14 && resp[0].toInt() == 0) {
            val numBlocks = (resp[12].toInt() and 0xFF) + 1
            val blockSize = (resp[13].toInt() and 0x1F) + 1
            numBlocks * blockSize
        } else null
    }.also { runCatching { nfcV.close() } }.getOrNull()

    private fun simplifyTechName(fullName: String): String {
        val simple = fullName.substringAfterLast('.')
        return when (simple) {
            "NfcA" -> "NFC-A (ISO 14443-3A)"
            "NfcB" -> "NFC-B (ISO 14443-3B)"
            "NfcF" -> "NFC-F (FeliCa)"
            "NfcV" -> "NFC-V (ISO 15693)"
            "IsoDep" -> "ISO-DEP (ISO 14443-4)"
            "Ndef" -> "NDEF"
            "NdefFormatable" -> "NDEF Formatable"
            "MifareUltralight" -> "MIFARE Ultralight"
            "MifareClassic" -> "MIFARE Classic"
            else -> simple
        }
    }

    private fun friendlyNdefType(rawType: String?): String? = when (rawType) {
        Ndef.NFC_FORUM_TYPE_1 -> "NFC Forum Type 1"
        Ndef.NFC_FORUM_TYPE_2 -> "NFC Forum Type 2"
        Ndef.NFC_FORUM_TYPE_3 -> "NFC Forum Type 3 (FeliCa)"
        Ndef.NFC_FORUM_TYPE_4 -> "NFC Forum Type 4 (ISO-DEP)"
        Ndef.MIFARE_CLASSIC -> "MIFARE Classic (NDEF)"
        else -> null
    }

    private fun inferTagTypeFromTech(techs: List<String>, sak: String?): String = when {
        techs.any { it.startsWith("NFC-F") } -> "FeliCa / NFC Forum Type 3"
        techs.any { it.startsWith("NFC-V") } -> "ISO 15693 (NFC-V) Tag"
        techs.any { it.startsWith("NFC-B") } -> "ISO 14443-3B (NFC-B) Card"
        techs.any { it.startsWith("ISO-DEP") } -> "ISO-DEP Smart Card"
        sak == "0x08" -> "MIFARE Classic 1K (Compatible)"
        sak == "0x18" -> "MIFARE Classic 4K (Compatible)"
        sak == "0x00" -> "NFC-A Type 2 / Ultralight"
        else -> "NFC Tag"
    }
}
