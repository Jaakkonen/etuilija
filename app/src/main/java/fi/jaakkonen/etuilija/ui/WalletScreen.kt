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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.Nfc, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.app_name), fontWeight = FontWeight.Bold)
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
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
            itemsIndexed(state.cards, key = { _, card -> card.provider.name }) { index, card ->
                val provider = card.provider
                LoyaltyCard(
                    state = card,
                    actions = CardActions(
                        onStartEdit = { viewModel.startEditing(provider) },
                        onDraftChange = { viewModel.updateDraft(provider, it) },
                        onCancel = { viewModel.cancelEditing(provider) },
                        onSave = { viewModel.save(provider) },
                        onDelete = { viewModel.delete(provider) },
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
                        onMoveUp = if (index > 0) { { haptics.tick(); viewModel.move(provider, -1) } } else null,
                        onMoveDown = if (index < state.cards.lastIndex) { { haptics.tick(); viewModel.move(provider, 1) } } else null,
                        onShowQr = if (provider == CardProvider.LIDL_PLUS) { { viewModel.requestLidlQr() } } else null,
                    ),
                    modifier = Modifier.animateItem(),
                )
            }
        }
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

private fun openNfcSettings(context: Context) {
    val intents = listOf(Intent(Settings.ACTION_NFC_SETTINGS), Intent(Settings.ACTION_WIRELESS_SETTINGS))
    for (intent in intents) {
        try {
            context.startActivity(intent)
            return
        } catch (e: ActivityNotFoundException) {
            // try next
        }
    }
}
