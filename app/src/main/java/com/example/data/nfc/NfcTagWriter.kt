package com.example.data.nfc

import android.nfc.FormatException
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.Tag
import android.nfc.TagLostException
import android.nfc.tech.IsoDep
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import com.example.domain.model.WriteRecordType
import com.example.domain.parser.EmvDetector
import com.example.domain.parser.HexUtils
import com.example.domain.parser.NdefPayloadParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

sealed class WriteInspectOutcome {
    data class ReadyToWriteEmpty(val tagUidHex: String, val maxSizeBytes: Int) : WriteInspectOutcome()
    data class NeedsOverwriteConfirm(
        val tagUidHex: String,
        val existingSummary: String,
        val maxSizeBytes: Int,
        val payloadSizeBytes: Int
    ) : WriteInspectOutcome()
    data class Failed(val title: String, val message: String) : WriteInspectOutcome()
}

sealed class WriteCommitOutcome {
    data class Success(val tagUidHex: String, val message: String) : WriteCommitOutcome()
    data class Failed(val title: String, val message: String) : WriteCommitOutcome()
}

/**
 * Off-main-thread NDEF writer supporting Text and URL records with overwrite safety checks
 * and refusal to write to EMV payment cards.
 */
class NfcTagWriter {

    fun buildNdefMessage(type: WriteRecordType, value: String, languageCode: String = "en"): NdefMessage {
        val record = when (type) {
            WriteRecordType.TEXT -> {
                val payload = NdefPayloadParser.encodeTextPayload(value, languageCode)
                NdefRecord(NdefRecord.TNF_WELL_KNOWN, NdefRecord.RTD_TEXT, ByteArray(0), payload)
            }
            WriteRecordType.URL -> {
                val normalized = if (value.contains("://") || value.startsWith("mailto:") || value.startsWith("tel:")) {
                    value.trim()
                } else {
                    "https://${value.trim()}"
                }
                val payload = NdefPayloadParser.encodeUriPayload(normalized)
                NdefRecord(NdefRecord.TNF_WELL_KNOWN, NdefRecord.RTD_URI, ByteArray(0), payload)
            }
        }
        return NdefMessage(arrayOf(record))
    }

    fun estimatePayloadBytes(type: WriteRecordType, value: String, languageCode: String = "en"): Int {
        return buildNdefMessage(type, value, languageCode).byteArrayLength
    }

    suspend fun inspectTagForWrite(
        tag: Tag,
        payloadSizeBytes: Int
    ): WriteInspectOutcome = withContext(Dispatchers.IO) {
        val uidHex = HexUtils.bytesToHex(tag.id ?: ByteArray(0), ":").ifBlank { "Unknown" }

        // Refuse to write to contactless payment cards
        IsoDep.get(tag)?.let { isoDep ->
            val isPayment = try {
                isoDep.connect()
                isoDep.timeout = 2000
                val resp = runCatching { isoDep.transceive(EmvDetector.SELECT_PPSE_APDU) }.getOrNull()
                EmvDetector.isPaymentPpseResponse(resp)
            } catch (_: Exception) {
                false
            } finally {
                runCatching { isoDep.close() }
            }
            if (isPayment) {
                return@withContext WriteInspectOutcome.Failed(
                    title = "Cannot Write to Payment Card",
                    message = "Writing is blocked on contactless bank cards for safety."
                )
            }
        }

        val ndef = Ndef.get(tag)
        if (ndef != null) {
            return@withContext try {
                ndef.connect()
                if (!ndef.isWritable) {
                    WriteInspectOutcome.Failed(
                        title = "Tag Is Read-Only",
                        message = "This NFC tag is permanently locked and cannot be written."
                    )
                } else if (payloadSizeBytes > ndef.maxSize) {
                    WriteInspectOutcome.Failed(
                        title = "Message Too Large",
                        message = "Your data needs $payloadSizeBytes bytes, but this tag holds up to ${ndef.maxSize} bytes."
                    )
                } else {
                    val existing = runCatching { ndef.ndefMessage }.getOrNull()
                    if (existing != null && existing.records.isNotEmpty()) {
                        val firstRecord = existing.records.first()
                        val decoded = NdefPayloadParser.parseRecord(
                            firstRecord.tnf,
                            firstRecord.type ?: ByteArray(0),
                            firstRecord.payload ?: ByteArray(0)
                        )
                        if (decoded is com.example.domain.model.DecodedNdefRecord.Empty) {
                            WriteInspectOutcome.ReadyToWriteEmpty(uidHex, ndef.maxSize)
                        } else {
                            val summary = "${existing.records.size} record(s) — first: ${decoded.typeLabel}"
                            WriteInspectOutcome.NeedsOverwriteConfirm(
                                tagUidHex = uidHex,
                                existingSummary = summary,
                                maxSizeBytes = ndef.maxSize,
                                payloadSizeBytes = payloadSizeBytes
                            )
                        }
                    } else {
                        WriteInspectOutcome.ReadyToWriteEmpty(uidHex, ndef.maxSize)
                    }
                }
            } catch (_: TagLostException) {
                WriteInspectOutcome.Failed("Tag Removed", "Keep the tag against the phone while checking capacity.")
            } catch (e: IOException) {
                WriteInspectOutcome.Failed("I/O Error", e.localizedMessage ?: "Failed to inspect tag.")
            } finally {
                runCatching { ndef.close() }
            }
        }

        val formatable = NdefFormatable.get(tag)
        if (formatable != null) {
            return@withContext WriteInspectOutcome.ReadyToWriteEmpty(uidHex, maxSizeBytes = 137)
        }

        WriteInspectOutcome.Failed(
            title = "Not NDEF Writable",
            message = "This tag does not support standard NDEF writing or formatting."
        )
    }

    suspend fun writeMessage(
        tag: Tag,
        message: NdefMessage
    ): WriteCommitOutcome = withContext(Dispatchers.IO) {
        val uidHex = HexUtils.bytesToHex(tag.id ?: ByteArray(0), ":").ifBlank { "Unknown" }
        val payloadSize = message.byteArrayLength

        val ndef = Ndef.get(tag)
        if (ndef != null) {
            return@withContext try {
                ndef.connect()
                if (!ndef.isWritable) {
                    WriteCommitOutcome.Failed("Tag Is Read-Only", "This tag cannot be overwritten.")
                } else if (payloadSize > ndef.maxSize) {
                    WriteCommitOutcome.Failed(
                        "Message Too Large",
                        "Needs $payloadSize bytes, tag capacity is ${ndef.maxSize} bytes."
                    )
                } else {
                    ndef.writeNdefMessage(message)
                    WriteCommitOutcome.Success(uidHex, "Wrote $payloadSize bytes to tag ($uidHex).")
                }
            } catch (_: TagLostException) {
                WriteCommitOutcome.Failed("Tag Removed Too Early", "Hold the tag steady until the write finishes.")
            } catch (_: FormatException) {
                WriteCommitOutcome.Failed("Format Error", "The NDEF message could not be encoded for this tag.")
            } catch (e: IOException) {
                WriteCommitOutcome.Failed("Write Failed", e.localizedMessage ?: "I/O error during write.")
            } finally {
                runCatching { ndef.close() }
            }
        }

        val formatable = NdefFormatable.get(tag)
        if (formatable != null) {
            return@withContext try {
                formatable.connect()
                formatable.format(message)
                WriteCommitOutcome.Success(uidHex, "Formatted and wrote $payloadSize bytes to tag ($uidHex).")
            } catch (_: TagLostException) {
                WriteCommitOutcome.Failed("Tag Removed Too Early", "Hold the tag steady while formatting.")
            } catch (_: FormatException) {
                WriteCommitOutcome.Failed("Format Error", "This tag could not be formatted as NDEF.")
            } catch (e: IOException) {
                WriteCommitOutcome.Failed("Format Failed", e.localizedMessage ?: "I/O error while formatting.")
            } finally {
                runCatching { formatable.close() }
            }
        }

        WriteCommitOutcome.Failed("Unsupported Tag", "This tag cannot accept NDEF messages.")
    }
}
