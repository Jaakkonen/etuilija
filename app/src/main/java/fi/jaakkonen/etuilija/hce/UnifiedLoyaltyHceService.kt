package fi.jaakkonen.etuilija.hce

import android.nfc.cardemulation.HostApduService
import android.os.Bundle
import android.util.Log
import fi.jaakkonen.etuilija.data.LoyaltyCardRepository
import fi.jaakkonen.etuilija.hce.ByteArrayExt.toHex
import fi.jaakkonen.etuilija.model.CardProvider

class UnifiedLoyaltyHceService : HostApduService() {

    private lateinit var repository: LoyaltyCardRepository
    private var lastSelectedApp: CardProvider? = null

    companion object {
        private const val TAG = "EtuilijaHceService"
    }

    override fun onCreate() {
        super.onCreate()
        repository = LoyaltyCardRepository(applicationContext)
        Log.i(TAG, "UnifiedLoyaltyHceService started")
    }

    override fun processCommandApdu(commandApdu: ByteArray?, extras: Bundle?): ByteArray {
        if (commandApdu == null || commandApdu.size < 4) {
            return ApduProtocol.SW_UNKNOWN_COMMAND
        }

        val cmdHex = commandApdu.toHex()
        Log.d(TAG, "APDU In: $cmdHex")

        // 1. Check SELECT AID / APPLICATION
        if (ApduProtocol.isSelectAidCommand(commandApdu)) {
            val aid = ApduProtocol.extractAidHex(commandApdu)
            Log.i(TAG, "SELECT AID: $aid")

            return when {
                aid.startsWith(ApduProtocol.AID_S_BONUS, ignoreCase = true) -> {
                    lastSelectedApp = CardProvider.S_BONUS
                    Log.i(TAG, "Matched S-Bonus AID")
                    ApduProtocol.hexToBytes(ApduProtocol.S_BONUS_FCI_RESPONSE_HEX)
                }

                aid.startsWith(ApduProtocol.AID_K_PLUSSA_SHORT, ignoreCase = true) -> {
                    lastSelectedApp = CardProvider.K_PLUSSA
                    Log.i(TAG, "Matched K-Plussa AID")
                    ApduProtocol.hexToBytes(ApduProtocol.K_PLUSSA_FCI_RESPONSE_HEX)
                }

                aid.startsWith(ApduProtocol.AID_PPSE, ignoreCase = true) -> {
                    Log.i(TAG, "Matched PPSE (2PAY.SYS.DDF01)")
                    ApduProtocol.hexToBytes(ApduProtocol.PPSE_RESPONSE_HEX)
                }

                aid.startsWith(ApduProtocol.AID_PSE, ignoreCase = true) -> {
                    Log.i(TAG, "Matched PSE (1PAY.SYS.DDF01)")
                    ApduProtocol.hexToBytes(ApduProtocol.PSE_RESPONSE_HEX)
                }

                else -> {
                    Log.w(TAG, "Unrecognized AID: $aid")
                    ApduProtocol.SW_APP_NOT_FOUND
                }
            }
        }

        // 2. Check SELECT FILE (e.g. 00 A4 00 00)
        if (ApduProtocol.isSelectFileCommand(commandApdu)) {
            Log.d(TAG, "SELECT FILE received -> SW_SUCCESS")
            return ApduProtocol.SW_SUCCESS
        }

        // 3. Check READ RECORD (00 B2 ...)
        if (ApduProtocol.isReadRecordCommand(commandApdu)) {
            val p1 = commandApdu[2].toInt() and 0xFF // Record number
            val p2 = commandApdu[3].toInt() and 0xFF // Reference / SFI
            val sfi = p2 ushr 3

            Log.i(TAG, "READ RECORD: Rec=$p1, P2=$p2 (SFI=$sfi)")

            return when (sfi) {
                1 -> {
                    // SFI 1: Return expiration and metadata record
                    ApduProtocol.hexToBytes(ApduProtocol.SFI1_RESPONSE_HEX)
                }
                2 -> {
                    // SFI 2: Return S-Bonus card number
                    val sCard = repository.getCardNumber(CardProvider.S_BONUS)
                    if (sCard.isNotEmpty()) {
                        Log.i(TAG, "Emulating S-Bonus card number")
                        ApduProtocol.buildSfi2CardRecord(sCard)
                    } else {
                        Log.w(TAG, "S-Bonus card number not configured in Etuilija")
                        ApduProtocol.SW_RECORD_NOT_FOUND
                    }
                }
                else -> {
                    // Fallback for other SFI queries: if Plussa was selected, return Plussa record
                    if (lastSelectedApp == CardProvider.K_PLUSSA) {
                        val plussaCard = repository.getCardNumber(CardProvider.K_PLUSSA)
                        if (plussaCard.isNotEmpty()) {
                            Log.i(TAG, "Emulating K-Plussa card number")
                            ApduProtocol.buildRawPlussaResponse(plussaCard)
                        } else {
                            ApduProtocol.SW_RECORD_NOT_FOUND
                        }
                    } else {
                        ApduProtocol.SW_SUCCESS
                    }
                }
            }
        }

        // 4. Check GPO (Get Processing Options: 80 A8 ...)
        if (ApduProtocol.isGetProcessingOptions(commandApdu)) {
            Log.d(TAG, "GET PROCESSING OPTIONS received -> SW_SUCCESS")
            return ApduProtocol.SW_SUCCESS
        }

        // 5. Check GET CHALLENGE (00 84 ...)
        if (ApduProtocol.isGetChallenge(commandApdu)) {
            Log.d(TAG, "GET CHALLENGE received -> returning dummy challenge + 9000")
            val dummyChallenge = byteArrayOf(0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08)
            return dummyChallenge + ApduProtocol.SW_SUCCESS
        }

        Log.d(TAG, "Returning SW_SUCCESS for unhandled command")
        return ApduProtocol.SW_SUCCESS
    }

    override fun onDeactivated(reason: Int) {
        val reasonStr = when (reason) {
            DEACTIVATION_LINK_LOSS -> "Link Loss"
            DEACTIVATION_DESELECTED -> "Deselected"
            else -> "Reason $reason"
        }
        Log.i(TAG, "HCE session deactivated: $reasonStr")
        lastSelectedApp = null
    }
}
