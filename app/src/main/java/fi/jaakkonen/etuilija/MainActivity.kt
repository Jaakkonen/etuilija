package fi.jaakkonen.etuilija

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.nfc.NfcAdapter
import android.nfc.cardemulation.CardEmulation
import android.nfc.tech.IsoDep
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fi.jaakkonen.etuilija.data.LoyaltyCardRepository
import fi.jaakkonen.etuilija.hce.HceEvents
import fi.jaakkonen.etuilija.hce.PlussaCardReader
import fi.jaakkonen.etuilija.model.CardProvider
import fi.jaakkonen.etuilija.hce.SBonusCardReader
import fi.jaakkonen.etuilija.hce.SBonusTapHceService
import fi.jaakkonen.etuilija.hce.UnifiedLoyaltyHceService
import fi.jaakkonen.etuilija.scan.ContentResolverBarcodeReader
import fi.jaakkonen.etuilija.scan.MlKitTextReader
import fi.jaakkonen.etuilija.ui.MainViewModel
import fi.jaakkonen.etuilija.ui.NfcStatus
import fi.jaakkonen.etuilija.ui.WalletScreen
import fi.jaakkonen.etuilija.ui.theme.EtuilijaTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_SHOW_LIDL_QR = "extra_show_lidl_qr"
    }

    private val viewModel: MainViewModel by viewModels {
        viewModelFactory {
            initializer {
                val app = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY])
                MainViewModel(
                    savedState = createSavedStateHandle(),
                    repository = LoyaltyCardRepository(app),
                    barcodeReader = ContentResolverBarcodeReader(app.contentResolver, MlKitTextReader(app)),
                )
            }
        }
    }

    /** Tracks NFC being toggled (e.g. from Quick Settings) while the app is visible. */
    private val nfcStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refreshNfcStatus()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Only on a fresh launch: a configuration change must not reopen a dismissed QR dialog.
        if (savedInstanceState == null) handleIntent(intent)
        lifecycleScope.launch {
            // setPreferredService is only allowed while resumed.
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                launch { HceEvents.sBonusRead.collect { viewModel.onSBonusRead() } }
                launch {
                    viewModel.state.map { it.cardReadRequest }.distinctUntilChanged()
                        .collect(::setCardReader)
                }
                viewModel.state.map { it.answersPaymentDirectory }.distinctUntilChanged()
                    .collect(::applyPreferredService)
            }
        }
        setContent {
            EtuilijaTheme {
                WalletScreen(viewModel)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        ContextCompat.registerReceiver(
            this, nfcStateReceiver,
            IntentFilter(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        refreshNfcStatus()
    }

    override fun onStop() {
        unregisterReceiver(nfcStateReceiver)
        super.onStop()
    }

    /**
     * While the app is on screen its cards win over other apps registered for the same AIDs
     * (e.g. the official Plussa-mobiilikortti), instead of Android asking which one to use.
     * With an S-Etukortti waiting to be read, the preferred service is the one that also answers
     * the payment directory; once it has been read, payment taps go back to the payment app.
     */
    private fun applyPreferredService(answerPaymentDirectory: Boolean) {
        val emulation = cardEmulation() ?: return
        fun prefer(service: Class<*>): Boolean =
            runCatching { emulation.setPreferredService(this, ComponentName(this, service)) }.getOrDefault(false)

        if (!answerPaymentDirectory) {
            prefer(UnifiedLoyaltyHceService::class.java)
            return
        }
        // Before Android 15 this is refused unless the user lets an open app override the
        // default payment app; fall back so the other cards keep their foreground priority.
        val allowed = prefer(SBonusTapHceService::class.java)
        if (!allowed) prefer(UnifiedLoyaltyHceService::class.java)
        viewModel.setSBonusTapBlocked(!allowed)
    }

    override fun onResume() {
        super.onResume()
        viewModel.armSBonusTap()
        applyPreferredService(viewModel.state.value.answersPaymentDirectory)
    }

    /**
     * Reader mode for reading the user's physical S-Etukortti. While it is on, the phone acts as
     * a reader instead of a card, so it is only enabled for the duration of the request.
     */
    private fun setCardReader(provider: CardProvider?) {
        val adapter = NfcAdapter.getDefaultAdapter(this) ?: return
        if (provider == null) {
            runCatching { adapter.disableReaderMode(this) }
            return
        }
        val flags = NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK
        runCatching {
            adapter.enableReaderMode(this, { tag ->
                fun <T> withCard(read: ((ByteArray) -> ByteArray) -> T?): T? = runCatching {
                    IsoDep.get(tag)?.use { card ->
                        card.connect()
                        card.timeout = 3000
                        read(card::transceive)
                    }
                }.getOrNull()
                if (provider == CardProvider.K_PLUSSA) {
                    val number = withCard(PlussaCardReader::read)
                    runOnUiThread { viewModel.onPlussaCardRead(number) }
                } else {
                    val capture = withCard(SBonusCardReader::read)
                    runOnUiThread { viewModel.onSBonusCardRead(capture) }
                }
            }, flags, null)
        }
    }

    override fun onPause() {
        runCatching { NfcAdapter.getDefaultAdapter(this)?.disableReaderMode(this) }
        runCatching { cardEmulation()?.unsetPreferredService(this) }
        super.onPause()
    }

    private fun cardEmulation(): CardEmulation? =
        NfcAdapter.getDefaultAdapter(this)?.let(CardEmulation::getInstance)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun refreshNfcStatus() = viewModel.setNfcStatus(NfcStatus.detect(this))

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_SHOW_LIDL_QR, false) == true) {
            intent.removeExtra(EXTRA_SHOW_LIDL_QR)
            viewModel.requestLidlQr()
        }
    }
}
