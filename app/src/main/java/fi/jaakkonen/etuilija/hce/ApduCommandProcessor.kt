package fi.jaakkonen.etuilija.hce

import fi.jaakkonen.etuilija.model.CardProvider

/**
 * Platform-independent APDU state machine behind [UnifiedLoyaltyHceService].
 *
 * @param cardNumberFor returns the stored card number for a provider ("" when not configured).
 */
class ApduCommandProcessor(
    /**
     * Replies read from the user's own S-Etukortti (see [SBonusCardReader]); when present they are
     * replayed as they are, in place of the reconstructed bonus application.
     */
    private val sBonusCapture: () -> Map<String, String> = { emptyMap() },
    private val cardNumberFor: (CardProvider) -> String,
) {

    /** Application chosen by the most recent SELECT AID in this NFC session. */
    var selectedApp: CardProvider? = null
        private set

    /** True once the S-Bonus card number record has been handed to the terminal in this session. */
    var sBonusRead: Boolean = false
        private set

    /** A payment directory (PSE/PPSE) was selected last, so SFI 1 is the directory file. */
    private var directorySelected = false

    fun process(apdu: ByteArray?): ByteArray {
        if (apdu == null || apdu.size < 4) return ApduProtocol.SW_UNKNOWN_COMMAND

        return when {
            ApduProtocol.isSelectAidCommand(apdu) -> selectAid(ApduProtocol.extractAidHex(apdu))
            ApduProtocol.isSelectFileCommand(apdu) -> ApduProtocol.SW_SUCCESS
            ApduProtocol.isReadRecordCommand(apdu) -> readRecord(
                record = apdu[2].toInt() and 0xFF,
                sfi = (apdu[3].toInt() and 0xFF) ushr 3,
            )
            // The bonus application's FCI asks for the terminal country code (PDOL), so the
            // terminal follows with GET PROCESSING OPTIONS and needs to be told where the records are.
            ApduProtocol.isGetProcessingOptions(apdu) ->
                if (selectedApp == CardProvider.S_BONUS) {
                    val capture = sBonusCapture()
                    when {
                        capture.isEmpty() -> ApduProtocol.hexToBytes(ApduProtocol.S_BONUS_GPO_RESPONSE_HEX)
                        // The real card answered this (or refused it): do the same.
                        else -> capture[SBonusCardReader.KEY_GPO]?.let(ApduProtocol::hexToBytes)
                            ?: ApduProtocol.SW_FUNC_NOT_SUPPORTED
                    }
                }
                else ApduProtocol.SW_SUCCESS
            ApduProtocol.isGetChallenge(apdu) -> DUMMY_CHALLENGE + ApduProtocol.SW_SUCCESS
            else -> ApduProtocol.SW_SUCCESS
        }
    }

    /** Ends the current NFC session. */
    fun reset() {
        selectedApp = null
        directorySelected = false
        sBonusRead = false
    }

    private fun selectAid(aid: String): ByteArray {
        directorySelected = false
        return selectApplication(aid).also { response ->
            val isDirectory = aid.startsWith(ApduProtocol.AID_PPSE, ignoreCase = true) ||
                aid.startsWith(ApduProtocol.AID_PSE, ignoreCase = true)
            if (isDirectory && response.size > 2) {
                directorySelected = true
                selectedApp = null
            }
        }
    }

    private fun selectApplication(aid: String): ByteArray = when {
        aid.isEmpty() -> ApduProtocol.SW_APP_NOT_FOUND
        aid.startsWith(ApduProtocol.AID_S_BONUS, ignoreCase = true) -> {
            selectedApp = CardProvider.S_BONUS
            ApduProtocol.hexToBytes(
                sBonusCapture()[SBonusCardReader.KEY_SELECT] ?: ApduProtocol.S_BONUS_FCI_RESPONSE_HEX
            )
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
        // With only an S-Etukortti, answer like a real S-Etukortti's PSE; its directory file
        // (SFI 1) then lists the bonus application.
        aid.startsWith(ApduProtocol.AID_PSE, ignoreCase = true) ->
            cardNumberFor(CardProvider.K_PLUSSA).ifEmpty { null }
                ?.let(ApduProtocol::buildPlussaPseResponse)
                ?: if (cardNumberFor(CardProvider.S_BONUS).isEmpty()) ApduProtocol.SW_APP_NOT_FOUND
                else ApduProtocol.hexToBytes(ApduProtocol.S_BONUS_PSE_FCI_RESPONSE_HEX)
        else -> ApduProtocol.SW_APP_NOT_FOUND
    }

    private fun readRecord(record: Int, sfi: Int): ByteArray {
        val capture = sBonusCapture()
        if (capture.isEmpty() || directorySelected || selectedApp == CardProvider.K_PLUSSA) {
            return readReconstructedRecord(record, sfi)
        }
        val reply = capture[SBonusCardReader.recordKey(sfi, record)] ?: return ApduProtocol.SW_RECORD_NOT_FOUND
        sBonusRead = true
        return ApduProtocol.hexToBytes(reply)
    }

    private fun readReconstructedRecord(record: Int, sfi: Int): ByteArray = when (sfi) {
        // Under a payment directory SFI 1 is the directory file: one record naming the bonus
        // application, as on a real S-Etukortti. Both PSE replies point terminals here (88 01 01).
        1 -> if (directorySelected) {
            if (record == 1 && cardNumberFor(CardProvider.S_BONUS).isNotEmpty()) {
                ApduProtocol.hexToBytes(ApduProtocol.S_BONUS_DIRECTORY_RECORD_HEX)
            } else {
                ApduProtocol.SW_RECORD_NOT_FOUND
            }
        } else {
            ApduProtocol.hexToBytes(ApduProtocol.SFI1_RESPONSE_HEX)
        }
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
