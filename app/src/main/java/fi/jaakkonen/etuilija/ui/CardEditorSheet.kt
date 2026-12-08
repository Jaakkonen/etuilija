package fi.jaakkonen.etuilija.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fi.jaakkonen.etuilija.R
import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.card.CardValidation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class EditorActions(
    val onDraftChange: (String) -> Unit,
    val onCancel: () -> Unit,
    val onSave: () -> Unit,
    val onScanCamera: (() -> Unit)?,
    val onScanGallery: () -> Unit,
    /** Reads the physical card over NFC; null where that is not available. */
    val onReadCard: (() -> Unit)?,
    val onCancelReadCard: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardEditorSheet(
    editor: CardEditor,
    actions: EditorActions,
    snackbarHostState: SnackbarHostState,
) {
    val branding = remember(editor.provider) { editor.provider.branding() }
    val validation = editor.validation
    val draft = editor.draft
    // While typing, "too short" is expected; only flag a wrong prefix or an over-long number.
    val showError = draft.isNotEmpty() && validation != CardValidation.VALID && validation != CardValidation.TOO_SHORT
    val canSave = editor.canSave
    val focusRequester = remember { FocusRequester() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    // Open the keyboard only once the sheet has settled: focusing immediately makes the IME slide
    // in while the sheet is still animating up, so the sheet first appears under the keyboard and
    // then jumps above it.
    LaunchedEffect(Unit) {
        if (draft.isNotEmpty()) return@LaunchedEffect
        snapshotFlow { sheetState.currentValue }.first { it == SheetValue.Expanded }
        runCatching { focusRequester.requestFocus() }
    }

    ModalBottomSheet(
        onDismissRequest = actions.onCancel,
        sheetState = sheetState,
    ) {
        // The sheet is its own window, so the keyboard controller must come from inside it.
        val keyboard = LocalSoftwareKeyboardController.current

        // Close the keyboard first, then slide the sheet out, and only then drop it from
        // composition, so Cancel / Save animate like a swipe-down instead of vanishing under the IME.
        fun closeThen(action: () -> Unit) {
            keyboard?.hide()
            scope.launch { sheetState.hide() }.invokeOnCompletion { action() }
        }
        val save = { if (canSave) closeThen(actions.onSave) }

        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                editor.provider.displayName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(16.dp))

            val supporting = validationMessage(editor.provider, validation, draft)
            TextField(
                value = draft,
                onValueChange = actions.onDraftChange,
                label = { Text(stringResource(R.string.card_number_label)) },
                placeholder = { Text(stringResource(branding.placeholder)) },
                textStyle = LocalTextStyle.current.copy(fontFeatureSettings = "tnum", letterSpacing = 1.sp),
                visualTransformation = remember { CardNumberVisualTransformation() },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
                singleLine = true,
                isError = showError,
                supportingText = supporting?.let { msg -> { Text(msg) } },
                trailingIcon = {
                    when {
                        editor.isScanning -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        validation == CardValidation.VALID ->
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        showError -> Icon(Icons.Filled.Error, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    errorContainerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    errorIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            )

            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                actions.onScanCamera?.let { scan ->
                    FilledTonalButton(
                        onClick = scan,
                        enabled = !editor.isScanning,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_scan_camera), maxLines = 1)
                    }
                }
                FilledTonalButton(
                    onClick = actions.onScanGallery,
                    enabled = !editor.isScanning,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.action_scan_image), maxLines = 1)
                }
            }

            actions.onReadCard?.let { readCard ->
                Spacer(Modifier.height(12.dp))
                FilledTonalButton(
                    onClick = if (editor.isReadingCard) actions.onCancelReadCard else readCard,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    if (editor.isReadingCard) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.Nfc, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(
                            if (editor.isReadingCard) R.string.action_read_card_cancel else R.string.action_read_card
                        ),
                        maxLines = 1,
                    )
                }
                if (editor.isReadingCard) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.read_card_waiting),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { closeThen(actions.onCancel) }, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = save,
                    enabled = canSave,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                ) { Text(stringResource(R.string.action_save), fontWeight = FontWeight.SemiBold) }
            }
        }
        // Scan results arrive while the sheet is open; the screen's own host is hidden behind the scrim.
        SnackbarHost(snackbarHostState, Modifier.navigationBarsPadding())
    }
}

@Composable
private fun validationMessage(provider: CardProvider, validation: CardValidation, draft: String): String? {
    val range = provider.lengthRange
    return when (validation) {
        CardValidation.VALID -> null
        CardValidation.INVALID_PREFIX -> stringResource(R.string.validation_bad_prefix, provider.acceptedPrefixes.joinToString(" / "))
        CardValidation.TOO_LONG -> pluralStringResource(R.plurals.validation_too_long, range.last, range.last)
        CardValidation.TOO_SHORT, CardValidation.EMPTY ->
            if (range.first == range.last) stringResource(R.string.validation_digits_exact, draft.length, range.last)
            else pluralStringResource(R.plurals.validation_digits_range, draft.length, draft.length, range.first, range.last)
    }
}
