package com.example.data.repository

import com.example.data.local.ScanRecordDao
import com.example.data.local.ScanRecordEntity
import com.example.domain.model.DecodedNdefRecord
import com.example.domain.model.MifareClassicBlock
import com.example.domain.model.MifareClassicSector
import com.example.domain.model.SectorStatus
import com.example.domain.model.TagScanResult
import com.example.domain.model.UltralightPage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

class ScanRepository(private val dao: ScanRecordDao) {

    fun observeAll(): Flow<List<TagScanResult>> =
        dao.observeAll().map { list -> list.map(::entityToDomain) }

    fun search(query: String): Flow<List<TagScanResult>> =
        if (query.isBlank()) observeAll()
        else dao.search(query.trim()).map { list -> list.map(::entityToDomain) }

    suspend fun getById(id: Long): TagScanResult? =
        dao.getById(id)?.let(::entityToDomain)

    suspend fun save(result: TagScanResult): Long {
        // Double-check privacy invariant: payment cards never persist payload/hex data
        val safeResult = if (result.isPaymentCard) {
            result.copy(
                ndefRecords = emptyList(),
                rawNdefHex = "",
                ultralightPages = emptyList(),
                mifareSectors = emptyList()
            )
        } else {
            result
        }
        return dao.insert(domainToEntity(safeResult))
    }

    suspend fun updateMetadata(id: Long, customName: String, note: String) {
        dao.updateMetadata(id, customName.trim(), note.trim())
    }

    suspend fun deleteById(id: Long) {
        dao.deleteById(id)
    }

    suspend fun deleteAll() {
        dao.deleteAll()
    }

    private fun domainToEntity(result: TagScanResult): ScanRecordEntity = ScanRecordEntity(
        id = result.id,
        timestampMs = result.timestampMs,
        customName = result.customName,
        note = result.note,
        uidHex = result.uidHex,
        uidDecimal = result.uidDecimal,
        uidDecimalReversed = result.uidDecimalReversed,
        tagType = result.tagType,
        technologiesCsv = result.technologies.joinToString("|"),
        atqa = result.atqa,
        sak = result.sak,
        ats = result.ats,
        memorySizeBytes = result.memorySizeBytes,
        maxNdefSizeBytes = result.maxNdefSizeBytes,
        isWritable = result.isWritable,
        isReadOnly = result.isReadOnly,
        isPaymentCard = result.isPaymentCard,
        isDemo = result.isDemo,
        isEmptyTag = result.isEmptyTag,
        rawNdefHex = result.rawNdefHex,
        ndefSerialized = serializeNdefRecords(result.ndefRecords),
        ultralightSerialized = serializeUltralightPages(result.ultralightPages),
        mifareSerialized = serializeMifareSectors(result.mifareSectors),
        mifareStatusMessage = result.mifareStatusMessage,
        warningMessage = result.warningMessage
    )

    private fun entityToDomain(entity: ScanRecordEntity): TagScanResult = TagScanResult(
        id = entity.id,
        timestampMs = entity.timestampMs,
        customName = entity.customName,
        note = entity.note,
        uidHex = entity.uidHex,
        uidDecimal = entity.uidDecimal,
        uidDecimalReversed = entity.uidDecimalReversed,
        tagType = entity.tagType,
        technologies = entity.technologiesCsv.split("|").filter { it.isNotBlank() },
        atqa = entity.atqa,
        sak = entity.sak,
        ats = entity.ats,
        memorySizeBytes = entity.memorySizeBytes,
        maxNdefSizeBytes = entity.maxNdefSizeBytes,
        isWritable = entity.isWritable,
        isReadOnly = entity.isReadOnly,
        isPaymentCard = entity.isPaymentCard,
        isDemo = entity.isDemo,
        isEmptyTag = entity.isEmptyTag,
        ndefRecords = deserializeNdefRecords(entity.ndefSerialized),
        rawNdefHex = entity.rawNdefHex,
        ultralightPages = deserializeUltralightPages(entity.ultralightSerialized),
        mifareSectors = deserializeMifareSectors(entity.mifareSerialized),
        mifareStatusMessage = entity.mifareStatusMessage,
        warningMessage = entity.warningMessage
    )

    private fun serializeNdefRecords(records: List<DecodedNdefRecord>): String {
        val arr = JSONArray()
        for (r in records) {
            val obj = JSONObject()
            obj.put("rawHex", r.rawHex)
            obj.put("size", r.payloadSizeBytes)
            when (r) {
                is DecodedNdefRecord.Text -> {
                    obj.put("kind", "text")
                    obj.put("text", r.text)
                    obj.put("lang", r.languageCode)
                    obj.put("enc", r.encoding)
                }
                is DecodedNdefRecord.Uri -> {
                    obj.put("kind", "uri")
                    obj.put("uri", r.uri)
                    obj.put("prefix", r.prefixCode)
                }
                is DecodedNdefRecord.VCard -> {
                    obj.put("kind", "vcard")
                    obj.put("fn", r.fullName)
                    obj.put("org", r.organization.orEmpty())
                    obj.put("title", r.title.orEmpty())
                    obj.put("tel", r.phone.orEmpty())
                    obj.put("email", r.email.orEmpty())
                    obj.put("url", r.website.orEmpty())
                    obj.put("adr", r.address.orEmpty())
                    obj.put("rawText", r.rawText)
                }
                is DecodedNdefRecord.Wifi -> {
                    obj.put("kind", "wifi")
                    obj.put("ssid", r.ssid)
                    obj.put("auth", r.authType)
                    obj.put("enc", r.encryptionType)
                    obj.put("key", r.networkKey)
                }
                is DecodedNdefRecord.Mime -> {
                    obj.put("kind", "mime")
                    obj.put("mime", r.mimeType)
                    obj.put("preview", r.textPreview.orEmpty())
                }
                is DecodedNdefRecord.External -> {
                    obj.put("kind", "external")
                    obj.put("domain", r.domainType)
                    obj.put("preview", r.textPreview.orEmpty())
                }
                is DecodedNdefRecord.Empty -> {
                    obj.put("kind", "empty")
                }
                is DecodedNdefRecord.Unknown -> {
                    obj.put("kind", "unknown")
                    obj.put("tnf", r.tnfName)
                    obj.put("type", r.typeName)
                }
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun deserializeNdefRecords(raw: String): List<DecodedNdefRecord> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val hex = obj.optString("rawHex")
                    val size = obj.optInt("size")
                    val item = when (obj.optString("kind")) {
                        "text" -> DecodedNdefRecord.Text(
                            text = obj.optString("text"),
                            languageCode = obj.optString("lang"),
                            encoding = obj.optString("enc", "UTF-8"),
                            rawHex = hex,
                            payloadSizeBytes = size
                        )
                        "uri" -> DecodedNdefRecord.Uri(
                            uri = obj.optString("uri"),
                            prefixCode = obj.optInt("prefix"),
                            rawHex = hex,
                            payloadSizeBytes = size
                        )
                        "vcard" -> DecodedNdefRecord.VCard(
                            fullName = obj.optString("fn"),
                            organization = obj.optString("org").ifBlank { null },
                            title = obj.optString("title").ifBlank { null },
                            phone = obj.optString("tel").ifBlank { null },
                            email = obj.optString("email").ifBlank { null },
                            website = obj.optString("url").ifBlank { null },
                            address = obj.optString("adr").ifBlank { null },
                            rawText = obj.optString("rawText"),
                            rawHex = hex,
                            payloadSizeBytes = size
                        )
                        "wifi" -> DecodedNdefRecord.Wifi(
                            ssid = obj.optString("ssid"),
                            authType = obj.optString("auth"),
                            encryptionType = obj.optString("enc"),
                            networkKey = obj.optString("key"),
                            rawHex = hex,
                            payloadSizeBytes = size
                        )
                        "mime" -> DecodedNdefRecord.Mime(
                            mimeType = obj.optString("mime"),
                            textPreview = obj.optString("preview").ifBlank { null },
                            rawHex = hex,
                            payloadSizeBytes = size
                        )
                        "external" -> DecodedNdefRecord.External(
                            domainType = obj.optString("domain"),
                            textPreview = obj.optString("preview").ifBlank { null },
                            rawHex = hex,
                            payloadSizeBytes = size
                        )
                        "empty" -> DecodedNdefRecord.Empty(rawHex = hex, payloadSizeBytes = size)
                        else -> DecodedNdefRecord.Unknown(
                            tnfName = obj.optString("tnf", "Unknown"),
                            typeName = obj.optString("type", "Binary"),
                            rawHex = hex,
                            payloadSizeBytes = size
                        )
                    }
                    add(item)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeUltralightPages(pages: List<UltralightPage>): String {
        val arr = JSONArray()
        for (p in pages) {
            arr.put(
                JSONObject()
                    .put("i", p.pageIndex)
                    .put("h", p.hexData)
                    .put("a", p.ascii)
                    .put("l", p.label.orEmpty())
                    .put("r", p.readable)
            )
        }
        return arr.toString()
    }

    private fun deserializeUltralightPages(raw: String): List<UltralightPage> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        UltralightPage(
                            pageIndex = o.optInt("i"),
                            hexData = o.optString("h"),
                            ascii = o.optString("a"),
                            label = o.optString("l").ifBlank { null },
                            readable = o.optBoolean("r", true)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeMifareSectors(sectors: List<MifareClassicSector>): String {
        val arr = JSONArray()
        for (s in sectors) {
            val blocksArr = JSONArray()
            for (b in s.blocks) {
                blocksArr.put(
                    JSONObject()
                        .put("i", b.blockIndex)
                        .put("h", b.hexData)
                        .put("a", b.ascii)
                        .put("t", b.isTrailer)
                )
            }
            arr.put(
                JSONObject()
                    .put("s", s.sectorIndex)
                    .put("st", s.status.name)
                    .put("k", s.keyUsed.orEmpty())
                    .put("n", s.note.orEmpty())
                    .put("b", blocksArr)
            )
        }
        return arr.toString()
    }

    private fun deserializeMifareSectors(raw: String): List<MifareClassicSector> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val blocksArr = o.optJSONArray("b") ?: JSONArray()
                    val blocks = buildList {
                        for (j in 0 until blocksArr.length()) {
                            val bo = blocksArr.getJSONObject(j)
                            add(
                                MifareClassicBlock(
                                    blockIndex = bo.optInt("i"),
                                    hexData = bo.optString("h"),
                                    ascii = bo.optString("a"),
                                    isTrailer = bo.optBoolean("t", false)
                                )
                            )
                        }
                    }
                    val status = runCatching {
                        SectorStatus.valueOf(o.optString("st"))
                    }.getOrDefault(SectorStatus.LOCKED)
                    add(
                        MifareClassicSector(
                            sectorIndex = o.optInt("s"),
                            status = status,
                            keyUsed = o.optString("k").ifBlank { null },
                            blocks = blocks,
                            note = o.optString("n").ifBlank { null }
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
