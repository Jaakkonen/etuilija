package fi.jaakkonen.etuilija.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fi.jaakkonen.etuilija.R
import fi.jaakkonen.etuilija.model.CardProvider
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletScreen(viewModel: MainViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var showMenu by remember { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showLicenses by rememberSaveable { mutableStateOf(false) }
    val hasCamera = remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        viewModel.onImageAvailable(if (success) captureUri(context) else null)
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        viewModel.onImageAvailable(uri)
    }

    // One-shot user messages, with haptic feedback matching their meaning.
    val message = state.message
    val undoLabel = stringResource(R.string.action_undo)
    val messageText = message?.let { stringResource(it.text, *it.args.toTypedArray()) }
    LaunchedEffect(message?.id) {
        if (message == null || messageText == null) return@LaunchedEffect
        when (message.kind) {
            MessageKind.SUCCESS -> haptics.confirm()
            MessageKind.ERROR -> haptics.reject()
            MessageKind.INFO -> Unit
        }
        val result = snackbarHostState.showSnackbar(
            message = messageText,
            actionLabel = if (message.action == MessageAction.UNDO_DELETE) undoLabel else null,
            withDismissAction = message.action == null,
            duration = if (message.action != null) SnackbarDuration.Long else SnackbarDuration.Short,
        )
        // Cleared only after the snackbar finishes; clearing earlier would cancel this effect.
        viewModel.messageShown(message.id)
        if (result == SnackbarResult.ActionPerformed && message.action == MessageAction.UNDO_DELETE) {
            haptics.click()
            viewModel.undoDelete()
        }
    }

    if (showLicenses) {
        OssLicensesScreen(onDismiss = { showLicenses = false })
        return
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                actions = {
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.action_menu))
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_about)) },
                                onClick = { showMenu = false; showAbout = true },
                            )
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        LazyColumn(
            contentPadding = PaddingValues(
                start = innerPadding.calculateStartPadding(layoutDirection) + 16.dp,
                end = innerPadding.calculateEndPadding(layoutDirection) + 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "nfc_status") {
                NfcStatusCard(
                    status = state.nfcStatus,
                    hasNfcCard = state.hasNfcCard,
                    onOpenNfcSettings = { openNfcSettings(context) },
                    modifier = Modifier.animateItem(),
                )
            }
            val cards = state.configuredCards
            itemsIndexed(cards, key = { _, card -> card.provider.name }) { index, card ->
                val provider = card.provider
                LoyaltyCard(
                    state = card,
                    actions = CardActions(
                        onStartEdit = { viewModel.startEditing(provider) },
                        onDelete = { viewModel.delete(provider) },
                        onMoveUp = if (index > 0) { { haptics.tick(); viewModel.move(provider, -1) } } else null,
                        onMoveDown = if (index < cards.lastIndex) { { haptics.tick(); viewModel.move(provider, 1) } } else null,
                        onShowQr = if (provider == CardProvider.LIDL_PLUS) { { viewModel.requestLidlQr() } } else null,
                    ),
                    modifier = Modifier.animateItem(),
                )
            }
            if (state.unconfiguredCards.isNotEmpty()) {
                item(key = "add_cards") {
                    AddCardTiles(
                        providers = state.unconfiguredCards.map { it.provider },
                        onAdd = viewModel::startEditing,
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }

    if (showAbout) AboutDialog(onDismiss = { showAbout = false }, onShowLicenses = { showAbout = false; showLicenses = true })

    state.cards.firstOrNull { it.isEditing }?.let { card ->
        val provider = card.provider
        CardEditorSheet(
            state = card,
            actions = EditorActions(
                onDraftChange = { viewModel.updateDraft(provider, it) },
                onCancel = { viewModel.cancelEditing(provider) },
                onSave = { viewModel.save(provider) },
                onReadCard = when {
                    state.nfcStatus != NfcStatus.READY -> null
                    provider == CardProvider.S_BONUS -> ({ viewModel.requestSBonusCardRead() })
                    provider == CardProvider.K_PLUSSA -> ({ viewModel.requestPlussaCardRead() })
                    else -> null
                },
                onCancelReadCard = {
                    viewModel.cancelSBonusCardRead()
                    viewModel.cancelPlussaCardRead()
                },
                isReadingCard = state.cardReadRequest == provider,
                hasCardCapture = provider == CardProvider.S_BONUS && state.hasSBonusCapture,
                onScanCamera = if (hasCamera) {
                    {
                        viewModel.beginScan(provider)
                        try {
                            cameraLauncher.launch(captureUri(context))
                        } catch (e: ActivityNotFoundException) {
                            viewModel.scanLaunchFailed(ScanSource.CAMERA)
                        }
                    }
                } else null,
                onScanGallery = {
                    viewModel.beginScan(provider)
                    try {
                        galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    } catch (e: ActivityNotFoundException) {
                        viewModel.scanLaunchFailed(ScanSource.GALLERY)
                    }
                },
            ),
            snackbarHostState = snackbarHostState,
        )
    }

    val lidl = state.card(CardProvider.LIDL_PLUS)
    if (state.showLidlQr && lidl.isConfigured) {
        LidlQrDialog(cardNumber = lidl.savedNumber, onDismiss = viewModel::dismissLidlQr)
    }
}

/** Stable capture target, so the result survives process death while the camera app is open. */
private fun captureUri(context: Context): Uri {
    val dir = File(context.cacheDir, "scans").apply { mkdirs() }
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(dir, "capture.jpg"))
}

private fun openNfcSettings(context: Context, preferredAction: String? = null) {
    val actions = listOfNotNull(preferredAction, Settings.ACTION_NFC_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS)
    val intents = actions.map(::Intent)
    for (intent in intents) {
        try {
            context.startActivity(intent)
            return
        } catch (e: ActivityNotFoundException) {
            // try next
        }
    }
}
