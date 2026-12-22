package com.example.domain.parser

/**
 * Privacy-first EMV contactless payment card detector.
 *
 * SAFETY: Only sends SELECT PPSE ("2PAY.SYS.DDF01") to check whether a card responds as a
 * payment application directory. Never sends GPO or READ RECORD, and never extracts PAN,
 * expiry dates, Track 2 data, CVV, or cardholder names.
 */
object EmvDetector {

    /** Standard EMV SELECT PPSE APDU: 00 A4 04 00 0E "2PAY.SYS.DDF01" 00 */
    val SELECT_PPSE_APDU: ByteArray = HexUtils.hexToBytes("00A404000E325041592E5359532E444446303100")

    private val KNOWN_PAYMENT_RID_PREFIXES = listOf(
        "A000000003", // Visa
        "A000000004", // Mastercard
        "A000000025", // American Express
        "A000000065", // JCB
        "A000000152", // Discover
        "A000000324", // Discover / Diners
        "A000000333", // UnionPay
        "A000000277", // Interac
        "A000000098", // Visa Debit / Electron
        "A000000658", // Mir
        "A000000524"  // RuPay
    )

    /**
     * Checks if a SELECT PPSE response indicates a payment card.
     * Requires status word 90 00 and either the PPSE FCI template (0x6F) containing 2PAY.SYS.DDF01
     * or a known payment RID prefix inside the directory response.
     */
    fun isPaymentPpseResponse(response: ByteArray?): Boolean {
        if (response == null || response.size < 4) return false
        val sw1 = response[response.size - 2].toInt() and 0xFF
        val sw2 = response[response.size - 1].toInt() and 0xFF
        if (sw1 != 0x90 || sw2 != 0x00) return false

        val hex = HexUtils.bytesToHex(response)
        val hasFciTemplate = (response[0].toInt() and 0xFF) == 0x6F
        val hasPpseName = hex.contains("325041592E5359532E4444463031") // "2PAY.SYS.DDF01"
        val hasPaymentRid = KNOWN_PAYMENT_RID_PREFIXES.any { hex.contains(it) }
        return hasPaymentRid || (hasFciTemplate && hasPpseName)
    }

    /** Heuristic check for historical bytes / ATS hints when PPSE isn't queried. */
    fun matchesKnownPaymentRid(hexPayload: String): Boolean {
        val upper = hexPayload.uppercase().replace(" ", "").replace(":", "")
        return KNOWN_PAYMENT_RID_PREFIXES.any { upper.contains(it) }
    }
}
