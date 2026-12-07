package fi.jaakkonen.etuilija.hce

import android.nfc.cardemulation.HostApduService
import android.os.Bundle
import android.util.Log
import fi.jaakkonen.etuilija.data.LoyaltyCardRepository
import fi.jaakkonen.etuilija.nfc.apdu.StatusWord
import fi.jaakkonen.etuilija.nfc.apdu.toHex

/**
 * Android's entry point for card emulation: hands every command to [LoyaltyCardEmulator] and never
 * lets an exception reach the NFC stack. The class name is registered with the system and must
 * not change.
 */
class UnifiedLoyaltyHceService : HostApduService() {

    private lateinit var emulator: LoyaltyCardEmulator

    override fun onCreate() {
        super.onCreate()
        val repository = LoyaltyCardRepository(applicationContext)
        val feedback = TerminalReadFeedback(applicationContext)
        emulator = LoyaltyCardEmulator(
            cardNumber = repository::cardNumber,
            sBonusCapture = repository::sBonusCapture,
            onTerminalRead = feedback::onTerminalRead,
        )
    }

    override fun processCommandApdu(commandApdu: ByteArray?, extras: Bundle?): ByteArray {
        return try {
            emulator.process(commandApdu).also { response ->
                if (Log.isLoggable(TAG, Log.DEBUG)) {
                    // Only the command is logged; responses may contain card numbers.
                    Log.d(TAG, "APDU ${commandApdu?.toHex()} -> SW ${response.takeLast(2).toByteArray().toHex()}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to process APDU", e)
            StatusWord.UNKNOWN_ERROR
        }
    }

    override fun onDeactivated(reason: Int) {
        Log.i(TAG, "HCE session deactivated (reason=$reason, app=${emulator.selectedApplication})")
        emulator.endSession()
    }

    private companion object {
        const val TAG = "EtuilijaHceService"
    }
}
