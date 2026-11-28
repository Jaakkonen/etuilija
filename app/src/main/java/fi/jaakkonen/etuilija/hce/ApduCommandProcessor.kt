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

    /** The card whose number has been handed to the terminal in this session, if any. */
    var cardRead: CardProvider? = null
        private set

    /** True once the S-Bonus card number record has been handed to the terminal in this session. */
    val sBonusRead: Boolean get() = cardRead == CardProvider.S_BONUS

    /** The payment directory (PSE) was selected last, so SFI 1 is the directory file. */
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
        cardRead = null
    }

    private fun selectAid(aid: String): ByteArray {
        directorySelected = false
        return selectApplication(aid).also { response ->
            if (aid.startsWith(ApduProtocol.AID_PSE, ignoreCase = true) && response.size > 2) {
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
        // K-Group terminals read Plussa straight from the PSE directory, with no further commands.
        // With only an S-Etukortti, answer like a real S-Etukortti's PSE; its directory file
        // (SFI 1) then lists the bonus application.
        aid.startsWith(ApduProtocol.AID_PSE, ignoreCase = true) ->
            cardNumberFor(CardProvider.K_PLUSSA).ifEmpty { null }
                ?.let(ApduProtocol::buildPlussaPseResponse)
                ?.also { cardRead = CardProvider.K_PLUSSA }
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
        cardRead = CardProvider.S_BONUS
        return ApduProtocol.hexToBytes(reply)
    }

    private fun readReconstructedRecord(record: Int, sfi: Int): ByteArray = when {
        // Under the payment directory SFI 1 is the directory file: one record naming the bonus
        // application, as on a real S-Etukortti. Both PSE replies point terminals here (88 01 01).
        directorySelected ->
            if (sfi == 1 && record == 1 && cardNumberFor(CardProvider.S_BONUS).isNotEmpty()) {
                ApduProtocol.hexToBytes(ApduProtocol.S_BONUS_DIRECTORY_RECORD_HEX)
            } else {
                ApduProtocol.SW_RECORD_NOT_FOUND
            }
        selectedApp == CardProvider.K_PLUSSA ->
            cardNumberFor(CardProvider.K_PLUSSA).ifEmpty { null }
                ?.let(ApduProtocol::buildRawPlussaResponse)
                ?.also { cardRead = CardProvider.K_PLUSSA }
                ?: ApduProtocol.SW_RECORD_NOT_FOUND
        else -> readSBonusRecord(record, sfi)
    }

    /**
     * The bonus application's files. An S-Group terminal reads SFI 1 from record 1 upwards until
     * "record not found", then does the same for SFI 3, so records that do not exist must say so.
     */
    private fun readSBonusRecord(record: Int, sfi: Int): ByteArray {
        val number = cardNumberFor(CardProvider.S_BONUS)
        if (record != 1 || number.isEmpty()) return ApduProtocol.SW_RECORD_NOT_FOUND
        return when (sfi) {
            1 -> ApduProtocol.buildSBonusCardRecord(number).also { cardRead = CardProvider.S_BONUS }
            2 -> ApduProtocol.hexToBytes(ApduProtocol.S_BONUS_VALIDITY_RECORD_HEX)
            3 -> ApduProtocol.hexToBytes(ApduProtocol.S_BONUS_SFI3_RECORD_HEX)
            else -> ApduProtocol.SW_RECORD_NOT_FOUND
        }
    }

    private companion object {
        val DUMMY_CHALLENGE = byteArrayOf(0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08)
    }
}
