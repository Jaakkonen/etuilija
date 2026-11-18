package fi.jaakkonen.etuilija.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fi.jaakkonen.etuilija.R
import fi.jaakkonen.etuilija.model.CardProvider
import fi.jaakkonen.etuilija.model.CardValidation
import fi.jaakkonen.etuilija.ui.theme.CardBrands

/** Callbacks for a single card; grouped to keep the composable signature stable. */
data class CardActions(
    val onStartEdit: () -> Unit,
    val onDraftChange: (String) -> Unit,
    val onCancel: () -> Unit,
    val onSave: () -> Unit,
    val onDelete: () -> Unit,
    val onScanCamera: (() -> Unit)?,
    val onScanGallery: () -> Unit,
    val onMoveUp: (() -> Unit)?,
    val onMoveDown: (() -> Unit)?,
    val onShowQr: (() -> Unit)?,
)

private val CardShape = RoundedCornerShape(24.dp)
private val OnCard = Color.White
private val OnCardMuted = Color.White.copy(alpha = 0.78f)
private val WarningOnCard = CardBrands.WarningTint

@Composable
fun LoyaltyCard(state: CardUiState, actions: CardActions, modifier: Modifier = Modifier) {
    val branding = remember(state.provider) { state.provider.branding() }
    val title = stringResource(branding.title)
    val moveUpLabel = stringResource(R.string.action_move_up)
    val moveDownLabel = stringResource(R.string.action_move_down)

    ElevatedCard(
        shape = CardShape,
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp),
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                // Reordering without drag gestures for TalkBack / switch access users.
                customActions = listOfNotNull(
                    actions.onMoveUp?.let { CustomAccessibilityAction(moveUpLabel) { it(); true } },
                    actions.onMoveDown?.let { CustomAccessibilityAction(moveDownLabel) { it(); true } },
                )
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(branding.gradient))
                // Subtle top sheen for a laminated-plastic look.
                .background(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.10f), 0.45f to Color.Transparent))
                .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 20.dp)
                .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
        ) {
            CardHeader(state, branding, title, actions)
            Spacer(Modifier.height(12.dp))
            Column(Modifier.padding(end = 12.dp)) {
                ChipRow(state.isConfigured, branding)
                Spacer(Modifier.height(16.dp))
                AnimatedContent(
                    targetState = state.isEditing,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "cardMode",
                ) { editing ->
                    when {
                        editing -> CardEditor(state, branding, actions)
                        state.isConfigured -> CardDisplay(state, branding, actions)
                        else -> CardEmptyState(actions)
                    }
                }
            }
        }
    }
}

@Composable
private fun CardHeader(state: CardUiState, branding: CardBranding, title: String, actions: CardActions) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(top = 8.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = OnCard,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(branding.subtitle), style = MaterialTheme.typography.bodySmall, color = OnCardMuted)
        }
        Icon(branding.icon, contentDescription = null, tint = branding.accent, modifier = Modifier.size(28.dp))
        CardOverflowMenu(state, title, actions)
    }
}

@Composable
private fun CardOverflowMenu(state: CardUiState, title: String, actions: CardActions) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.action_more, title), tint = OnCard)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (state.isConfigured && !state.isEditing) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_edit)) },
                    leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                    onClick = { expanded = false; actions.onStartEdit() },
                )
            }
            actions.onMoveUp?.let { move ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_move_up)) },
                    leadingIcon = { Icon(Icons.Filled.ArrowUpward, null) },
                    onClick = { expanded = false; move() },
                )
            }
            actions.onMoveDown?.let { move ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_move_down)) },
                    leadingIcon = { Icon(Icons.Filled.ArrowDownward, null) },
                    onClick = { expanded = false; move() },
                )
            }
            if (state.isConfigured) {
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) },
                    leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = MaterialTheme.colorScheme.error) },
                    onClick = { expanded = false; actions.onDelete() },
                )
            }
        }
    }
}

@Composable
private fun ChipRow(isConfigured: Boolean, branding: CardBranding) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        EmvChip()
        Surface(
            color = if (isConfigured) Color.Black.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.16f),
            shape = CircleShape,
        ) {
            Text(
                text = stringResource(if (isConfigured) R.string.status_configured else R.string.status_not_set),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (isConfigured) branding.accent else OnCard,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

/** Decorative EMV chip glyph with contact-pad grid. */
@Composable
private fun EmvChip() {
    val shape = RoundedCornerShape(7.dp)
    Box(
        Modifier
            .size(width = 44.dp, height = 34.dp)
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFFF1D77A), CardBrands.ChipGold, Color(0xFFC9A230))))
            .border(1.dp, CardBrands.ChipGoldEdge, shape)
            .clearAndSetSemantics { },
    ) {
        Column(Modifier.fillMaxSize().padding(5.dp), verticalArrangement = Arrangement.SpaceEvenly) {
            repeat(2) { HorizontalDivider(thickness = 0.75.dp, color = CardBrands.ChipGoldEdge) }
        }
        VerticalDivider(
            thickness = 0.75.dp,
            color = CardBrands.ChipGoldEdge,
            modifier = Modifier.align(Alignment.Center).padding(vertical = 5.dp),
        )
    }
}

@Composable
private fun CardDisplay(state: CardUiState, branding: CardBranding, actions: CardActions) {
    val a11yNumber = stringResource(R.string.card_number_a11y, state.savedNumber.takeLast(4))
    Column(Modifier.fillMaxWidth()) {
        Text(
            CardFormatter.maskCardNumber(state.savedNumber),
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace, letterSpacing = 2.sp),
            fontWeight = FontWeight.Bold,
            color = OnCard,
            modifier = Modifier.semantics { contentDescription = a11yNumber },
        )
        Spacer(Modifier.height(16.dp))
        if (actions.onShowQr != null) {
            Button(
                onClick = actions.onShowQr,
                colors = ButtonDefaults.buttonColors(containerColor = branding.accent, contentColor = branding.onAccent),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Icon(Icons.Filled.QrCode, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.btn_show_qr), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
        } else {
            OutlinedButton(
                onClick = actions.onStartEdit,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = OnCard),
                border = BorderStroke(1.dp, OnCard.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.align(Alignment.End),
            ) {
                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.action_edit))
            }
        }
    }
}

@Composable
private fun CardEmptyState(actions: CardActions) {
    Column(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.empty_card_desc), style = MaterialTheme.typography.bodyMedium, color = OnCardMuted)
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = actions.onStartEdit,
            colors = ButtonDefaults.buttonColors(containerColor = OnCard, contentColor = Color(0xFF1B1B1B)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.action_add_card), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun CardEditor(state: CardUiState, branding: CardBranding, actions: CardActions) {
    val validation = state.draftValidation
    val draft = state.draft.orEmpty()
    val showError = draft.isNotEmpty() && validation != CardValidation.VALID &&
        // While typing, "too short" is expected; only show it as an error once the prefix is wrong or too long.
        (validation != CardValidation.TOO_SHORT)
    val canSave = validation == CardValidation.VALID && draft != state.savedNumber
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (!state.isConfigured || draft.isEmpty()) runCatching { focusRequester.requestFocus() } }

    Column(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = draft,
            onValueChange = actions.onDraftChange,
            label = { Text(stringResource(R.string.card_number_label)) },
            placeholder = { Text(stringResource(branding.placeholder), color = OnCard.copy(alpha = 0.6f)) },
            visualTransformation = remember { CardNumberVisualTransformation() },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (canSave) actions.onSave() }),
            singleLine = true,
            isError = showError,
            supportingText = { Text(validationMessage(state.provider, validation, draft)) },
            trailingIcon = {
                when {
                    state.isScanning -> CircularProgressIndicator(Modifier.size(20.dp), color = OnCard, strokeWidth = 2.dp)
                    validation == CardValidation.VALID ->
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = CardBrands.ValidTint)
                    showError -> Icon(Icons.Filled.Error, contentDescription = null, tint = WarningOnCard)
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = OnCard,
                unfocusedTextColor = OnCard,
                errorTextColor = OnCard,
                focusedBorderColor = branding.accent,
                unfocusedBorderColor = OnCard.copy(alpha = 0.6f),
                errorBorderColor = WarningOnCard,
                focusedLabelColor = branding.accent,
                unfocusedLabelColor = OnCardMuted,
                errorLabelColor = WarningOnCard,
                focusedSupportingTextColor = OnCardMuted,
                unfocusedSupportingTextColor = OnCardMuted,
                errorSupportingTextColor = WarningOnCard,
                cursorColor = branding.accent,
                errorCursorColor = WarningOnCard,
            ),
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
        )

        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val scanColors = ButtonDefaults.filledTonalButtonColors(containerColor = OnCard.copy(alpha = 0.18f), contentColor = OnCard)
            actions.onScanCamera?.let { scan ->
                FilledTonalButton(
                    onClick = scan,
                    enabled = !state.isScanning,
                    colors = scanColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_scan_camera), maxLines = 1)
                }
            }
            FilledTonalButton(
                onClick = actions.onScanGallery,
                enabled = !state.isScanning,
                colors = scanColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_scan_image), maxLines = 1)
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = actions.onCancel,
                colors = ButtonDefaults.textButtonColors(contentColor = OnCard),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.action_cancel)) }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = actions.onSave,
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(
                    containerColor = branding.accent,
                    contentColor = branding.onAccent,
                    disabledContainerColor = OnCard.copy(alpha = 0.16f),
                    disabledContentColor = OnCard.copy(alpha = 0.6f),
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.action_save), fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun validationMessage(provider: CardProvider, validation: CardValidation, draft: String): String {
    val range = provider.lengthRange
    return when (validation) {
        CardValidation.VALID -> stringResource(R.string.validation_valid)
        CardValidation.INVALID_PREFIX -> stringResource(R.string.validation_bad_prefix, provider.acceptedPrefixes.joinToString(" / "))
        CardValidation.TOO_LONG -> stringResource(R.string.validation_too_long, range.last)
        CardValidation.TOO_SHORT, CardValidation.EMPTY ->
            if (range.first == range.last) stringResource(R.string.validation_digits_exact, draft.length, range.last)
            else stringResource(R.string.validation_digits_range, draft.length, range.first, range.last)
    }
}
