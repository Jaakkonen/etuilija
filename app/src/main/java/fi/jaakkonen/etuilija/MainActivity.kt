package fi.jaakkonen.etuilija

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fi.jaakkonen.etuilija.data.LoyaltyCardRepository
import fi.jaakkonen.etuilija.hce.TerminalReadEvents
import fi.jaakkonen.etuilija.nfc.ForegroundNfc
import fi.jaakkonen.etuilija.scan.ContentResolverImageScanner
import fi.jaakkonen.etuilija.scan.MlKitTextReader
import fi.jaakkonen.etuilija.ui.WalletScreen
import fi.jaakkonen.etuilija.ui.WalletViewModel
import fi.jaakkonen.etuilija.ui.theme.EtuilijaTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** The wallet screen. Its class name is the launcher entry and must not change. */
class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_SHOW_LIDL_QR = "extra_show_lidl_qr"
    }

    private val viewModel: WalletViewModel by viewModels {
        viewModelFactory {
            initializer {
                val app = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY])
                WalletViewModel(
                    savedState = createSavedStateHandle(),
                    repository = LoyaltyCardRepository(app),
                    scanner = ContentResolverImageScanner(app.contentResolver, MlKitTextReader(app)),
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val nfc = ForegroundNfc(this, onStatusChanged = viewModel::setNfcStatus, onCardTapped = viewModel::onCardTapped)
        lifecycle.addObserver(nfc)
        // Only on a fresh launch: a configuration change must not reopen a dismissed QR dialog.
        if (savedInstanceState == null) handleIntent(intent)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                launch { TerminalReadEvents.events.collect(viewModel::onTerminalRead) }
                viewModel.state.map { it.cardReadRequest }.distinctUntilChanged().collect(nfc::readCard)
            }
        }
        setContent {
            EtuilijaTheme {
                WalletScreen(viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_SHOW_LIDL_QR, false) == true) {
            intent.removeExtra(EXTRA_SHOW_LIDL_QR)
            viewModel.requestLidlQr()
        }
    }
}
