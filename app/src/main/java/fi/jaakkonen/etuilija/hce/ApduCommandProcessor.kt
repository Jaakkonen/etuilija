package fi.jaakkonen.etuilija.hce

import fi.jaakkonen.etuilija.model.CardProvider

/**
 * Platform-independent APDU state machine behind [UnifiedLoyaltyHceService].
 *
 * @param cardNumberFor returns the stored card number for a provider ("" when not configured).
 */
class ApduCommandProcessor(private val cardNumberFor: (CardProvider) -> String) {

    /** Application chosen by the most recent SELECT AID in this NFC session. */
    var selectedApp: CardProvider? = null
        private set

    /** True once the S-Bonus card number record has been handed to the terminal in this session. */
    var sBonusRead: Boolean = false
        private set

    fun process(apdu: ByteArray?): ByteArray {
        if (apdu == null || apdu.size < 4) return ApduProtocol.SW_UNKNOWN_COMMAND

        return when {
            ApduProtocol.isSelectAidCommand(apdu) -> selectAid(ApduProtocol.extractAidHex(apdu))
            ApduProtocol.isSelectFileCommand(apdu) -> ApduProtocol.SW_SUCCESS
            ApduProtocol.isReadRecordCommand(apdu) -> readRecord(sfi = (apdu[3].toInt() and 0xFF) ushr 3)
            ApduProtocol.isGetProcessingOptions(apdu) -> ApduProtocol.SW_SUCCESS
            ApduProtocol.isGetChallenge(apdu) -> DUMMY_CHALLENGE + ApduProtocol.SW_SUCCESS
            else -> ApduProtocol.SW_SUCCESS
        }
    }

    /** Ends the current NFC session. */
    fun reset() {
        selectedApp = null
        sBonusRead = false
    }

    private fun selectAid(aid: String): ByteArray = when {
        aid.isEmpty() -> ApduProtocol.SW_APP_NOT_FOUND
        aid.startsWith(ApduProtocol.AID_S_BONUS, ignoreCase = true) -> {
            selectedApp = CardProvider.S_BONUS
            ApduProtocol.hexToBytes(ApduProtocol.S_BONUS_FCI_RESPONSE_HEX)
        }
        aid.startsWith(ApduProtocol.AID_K_PLUSSA_SHORT, ignoreCase = true) -> {
            selectedApp = CardProvider.K_PLUSSA
            ApduProtocol.hexToBytes(ApduProtocol.K_PLUSSA_FCI_RESPONSE_HEX)
        }
        // S-Group terminals look for the bonus card in the payment directory. Without an
        // S-Etukortti there is nothing to advertise, so the terminal is told to look elsewhere.
        aid.startsWith(ApduProtocol.AID_PPSE, ignoreCase = true) ->
            if (cardNumberFor(CardProvider.S_BONUS).isEmpty()) ApduProtocol.SW_APP_NOT_FOUND
            else ApduProtocol.hexToBytes(ApduProtocol.PPSE_RESPONSE_HEX)
        // K-Group terminals read Plussa straight from the PSE directory, with no further commands.
        aid.startsWith(ApduProtocol.AID_PSE, ignoreCase = true) ->
            cardNumberFor(CardProvider.K_PLUSSA).ifEmpty { null }
                ?.let(ApduProtocol::buildPlussaPseResponse)
                ?: ApduProtocol.SW_APP_NOT_FOUND
        else -> ApduProtocol.SW_APP_NOT_FOUND
    }

    private fun readRecord(sfi: Int): ByteArray = when (sfi) {
        1 -> ApduProtocol.hexToBytes(ApduProtocol.SFI1_RESPONSE_HEX)
        2 -> cardNumberFor(CardProvider.S_BONUS).ifEmpty { null }
            ?.let { ApduProtocol.buildSfi2CardRecord(it).also { sBonusRead = true } }
            ?: ApduProtocol.SW_RECORD_NOT_FOUND
        else -> if (selectedApp == CardProvider.K_PLUSSA) {
            cardNumberFor(CardProvider.K_PLUSSA).ifEmpty { null }
                ?.let(ApduProtocol::buildRawPlussaResponse)
                ?: ApduProtocol.SW_RECORD_NOT_FOUND
        } else {
            ApduProtocol.SW_SUCCESS
        }
    }

    private companion object {
        val DUMMY_CHALLENGE = byteArrayOf(0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08)
    }
}
