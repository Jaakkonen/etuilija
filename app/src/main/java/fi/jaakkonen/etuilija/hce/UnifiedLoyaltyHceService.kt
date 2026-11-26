package fi.jaakkonen.etuilija.hce

import android.nfc.cardemulation.HostApduService
import android.os.Bundle
import android.util.Log
import fi.jaakkonen.etuilija.data.LoyaltyCardRepository

/** Thin Android wrapper around [ApduCommandProcessor]; never lets an exception reach the NFC stack. */
open class UnifiedLoyaltyHceService : HostApduService() {

    private lateinit var processor: ApduCommandProcessor

    override fun onCreate() {
        super.onCreate()
        val repository = LoyaltyCardRepository(applicationContext)
        processor = ApduCommandProcessor(repository::getSBonusCapture, repository::getCardNumber)
    }

    override fun processCommandApdu(commandApdu: ByteArray?, extras: Bundle?): ByteArray {
        return try {
            val response = processor.process(commandApdu)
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
        if (processor.sBonusRead) HceEvents.notifySBonusRead()
        processor.reset()
    }

    private companion object {
        const val TAG = "EtuilijaHceService"
    }
}
