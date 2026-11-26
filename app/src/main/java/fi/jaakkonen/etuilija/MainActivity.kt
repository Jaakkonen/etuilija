package fi.jaakkonen.etuilija

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.nfc.NfcAdapter
import android.nfc.cardemulation.CardEmulation
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fi.jaakkonen.etuilija.data.LoyaltyCardRepository
import fi.jaakkonen.etuilija.hce.UnifiedLoyaltyHceService
import fi.jaakkonen.etuilija.scan.ContentResolverBarcodeReader
import fi.jaakkonen.etuilija.scan.MlKitTextReader
import fi.jaakkonen.etuilija.ui.MainViewModel
import fi.jaakkonen.etuilija.ui.NfcStatus
import fi.jaakkonen.etuilija.ui.WalletScreen
import fi.jaakkonen.etuilija.ui.theme.EtuilijaTheme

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
     */
    override fun onResume() {
        super.onResume()
        runCatching {
            cardEmulation()?.setPreferredService(this, ComponentName(this, UnifiedLoyaltyHceService::class.java))
        }
    }

    override fun onPause() {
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
