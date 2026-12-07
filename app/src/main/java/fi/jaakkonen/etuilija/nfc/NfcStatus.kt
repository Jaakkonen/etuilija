package fi.jaakkonen.etuilija.nfc

import android.content.Context
import android.content.pm.PackageManager
import android.nfc.NfcAdapter

/** Whether this phone can emulate cards right now. */
enum class NfcStatus {
    READY, DISABLED, UNSUPPORTED;

    companion object {
        fun detect(context: Context): NfcStatus {
            val adapter = NfcAdapter.getDefaultAdapter(context)
            return when {
                adapter == null -> UNSUPPORTED
                !context.packageManager.hasSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION) -> UNSUPPORTED
                !adapter.isEnabled -> DISABLED
                else -> READY
            }
        }
    }
}
