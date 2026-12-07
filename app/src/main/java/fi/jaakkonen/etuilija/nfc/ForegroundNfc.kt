package fi.jaakkonen.etuilija.nfc

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.nfc.NfcAdapter
import android.nfc.cardemulation.CardEmulation
import android.nfc.tech.IsoDep
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.hce.UnifiedLoyaltyHceService

/**
 * NFC while the wallet is on screen. Observe the activity's lifecycle with it.
 *
 * - Reports [NfcStatus] changes, e.g. NFC toggled from Quick Settings.
 * - Makes Etuilija's cards win over other apps registered for the same AIDs (e.g. the official
 *   Plussa-mobiilikortti) instead of Android asking which one to use.
 * - Reads a physical card on request, see [readCard].
 */
class ForegroundNfc(
    private val activity: Activity,
    private val onStatusChanged: (NfcStatus) -> Unit,
    /** Called on the main thread with what was read, or null if the tapped card was unreadable. */
    private val onCardTapped: (PhysicalCard?) -> Unit,
) : DefaultLifecycleObserver {

    private val adapter: NfcAdapter? get() = NfcAdapter.getDefaultAdapter(activity)

    private val stateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = onStatusChanged(NfcStatus.detect(activity))
    }

    override fun onStart(owner: LifecycleOwner) {
        ContextCompat.registerReceiver(
            activity, stateReceiver,
            IntentFilter(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onStatusChanged(NfcStatus.detect(activity))
    }

    override fun onStop(owner: LifecycleOwner) {
        activity.unregisterReceiver(stateReceiver)
    }

    /** Only allowed while resumed. */
    override fun onResume(owner: LifecycleOwner) {
        runCatching {
            cardEmulation()?.setPreferredService(activity, ComponentName(activity, UnifiedLoyaltyHceService::class.java))
        }
    }

    override fun onPause(owner: LifecycleOwner) {
        readCard(null)
        runCatching { cardEmulation()?.unsetPreferredService(activity) }
    }

    /**
     * Turns reader mode on to read [provider]'s physical card, or off for null. While it is on the
     * phone is a reader instead of a card, so it is only on for as long as a read is requested.
     * Only allowed while resumed.
     */
    fun readCard(provider: CardProvider?) {
        val adapter = adapter ?: return
        if (provider == null) {
            runCatching { adapter.disableReaderMode(activity) }
            return
        }
        val flags = NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK
        runCatching {
            adapter.enableReaderMode(activity, { tag ->
                val card = runCatching {
                    IsoDep.get(tag)?.use { isoDep ->
                        isoDep.connect()
                        isoDep.timeout = TIMEOUT_MS
                        PhysicalCard.read(provider, isoDep::transceive)
                    }
                }.getOrNull()
                activity.runOnUiThread { onCardTapped(card) }
            }, flags, null)
        }
    }

    private fun cardEmulation(): CardEmulation? = adapter?.let(CardEmulation::getInstance)

    private companion object {
        const val TIMEOUT_MS = 3000
    }
}
