package fi.jaakkonen.etuilija.nfc

import android.content.Context
import android.content.pm.PackageManager
import android.nfc.NfcAdapter

/** Whether this phone can emulate cards right now. */
enum class NfcStatus {
    READY, DISABLED, UNSUPPORTED;

    companion object {
        fun from(hasHce: Boolean, hasAdapter: Boolean, isEnabled: Boolean): NfcStatus = when {
            !hasHce || !hasAdapter -> UNSUPPORTED
            !isEnabled -> DISABLED
            else -> READY
        }

        fun detect(context: Context): NfcStatus {
            val adapter = NfcAdapter.getDefaultAdapter(context)
            return from(
                hasHce = context.packageManager.hasSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION),
                hasAdapter = adapter != null,
                isEnabled = adapter?.isEnabled == true,
            )
        }
    }
}
