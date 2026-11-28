package fi.jaakkonen.etuilija.hce

import android.nfc.cardemulation.HostApduService
import android.os.Bundle
import android.util.Log
import fi.jaakkonen.etuilija.data.LoyaltyCardRepository

/** Thin Android wrapper around [ApduCommandProcessor]; never lets an exception reach the NFC stack. */
class UnifiedLoyaltyHceService : HostApduService() {

    private lateinit var processor: ApduCommandProcessor
    private lateinit var feedback: CardReadFeedback

    override fun onCreate() {
        super.onCreate()
        val repository = LoyaltyCardRepository(applicationContext)
        processor = ApduCommandProcessor(repository::getSBonusCapture, repository::getCardNumber)
        feedback = CardReadFeedback(applicationContext)
    }

    override fun processCommandApdu(commandApdu: ByteArray?, extras: Bundle?): ByteArray {
        return try {
            val readBefore = processor.cardRead
            val response = processor.process(commandApdu)
            processor.cardRead?.takeIf { it != readBefore }?.let(feedback::cardRead)
            if (Log.isLoggable(TAG, Log.DEBUG)) {
                // Only the command is logged; responses may contain card numbers.
                Log.d(TAG, "APDU ${commandApdu?.toHex()} -> SW ${response.takeLast(2).toByteArray().toHex()}")
            }
            response
        } catch (e: Exception) {
            Log.e(TAG, "Failed to process APDU", e)
            ApduProtocol.SW_INTERNAL_ERROR
        }
    }

    override fun onDeactivated(reason: Int) {
        Log.i(TAG, "HCE session deactivated (reason=$reason, app=${processor.selectedApp})")
        processor.reset()
    }

    private companion object {
        const val TAG = "EtuilijaHceService"
    }
}
