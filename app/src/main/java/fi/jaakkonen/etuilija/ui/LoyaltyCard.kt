package fi.jaakkonen.etuilija.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fi.jaakkonen.etuilija.R
import kotlin.math.roundToInt

/** Callbacks for a single card; grouped to keep the composable signature stable. */
data class CardActions(
    val onStartEdit: () -> Unit,
    val onDelete: () -> Unit,
    val onMoveUp: (() -> Unit)?,
    val onMoveDown: (() -> Unit)?,
    val onShowQr: (() -> Unit)?,
)

private val CardShape = RoundedCornerShape(22.dp)
private val OnCard = Color.White
private val OnCardMuted = Color.White.copy(alpha = 0.72f)

/** A loyalty card face with ID-1 proportions. Tapping it opens the QR code (Lidl) or the editor. */
@Composable
fun LoyaltyCard(state: CardUiState, actions: CardActions, modifier: Modifier = Modifier) {
    val branding = remember(state.provider) { state.provider.branding() }
    val title = stringResource(branding.title)
    val moveUpLabel = stringResource(R.string.action_move_up)
    val moveDownLabel = stringResource(R.string.action_move_down)
    val showQr = actions.onShowQr.takeIf { state.isConfigured }
    val primaryAction = showQr ?: actions.onStartEdit
    val primaryLabel = stringResource(
        when {
            showQr != null -> R.string.btn_show_qr
            state.isConfigured -> R.string.action_edit
            else -> R.string.action_add_card
        }
    )

    Box(
        modifier
            .fillMaxWidth()
            .minAspectRatio(1.586f)
            .shadow(10.dp, CardShape, ambientColor = branding.colors.gradientStart, spotColor = branding.colors.gradientStart)
            .clip(CardShape)
            .background(Brush.linearGradient(branding.gradient))
            .clickable(onClickLabel = primaryLabel, onClick = primaryAction)
            .semantics {
                // Reordering without drag gestures for TalkBack / switch access users.
                customActions = listOfNotNull(
                    actions.onMoveUp?.let { CustomAccessibilityAction(moveUpLabel) { it(); true } },
                    actions.onMoveDown?.let { CustomAccessibilityAction(moveDownLabel) { it(); true } },
                )
            },
        propagateMinConstraints = true,
    ) {
        CardDecoration(branding.accent, Modifier.matchParentSize())
        Column(Modifier.fillMaxWidth().padding(start = 22.dp, end = 8.dp, top = 10.dp, bottom = 20.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f).padding(top = 10.dp)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = OnCard,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(stringResource(branding.subtitle), style = MaterialTheme.typography.bodySmall, color = OnCardMuted)
                }
                Icon(branding.icon, contentDescription = null, tint = branding.accent, modifier = Modifier.padding(top = 12.dp).size(26.dp))
                CardOverflowMenu(state, title, actions)
            }
            Spacer(Modifier.weight(1f))
            Column(Modifier.padding(end = 14.dp)) {
                when {
                    !state.isConfigured -> AddCardPill()
                    else -> {
                        if (actions.onShowQr != null) {
                            ShowQrPill(branding)
                            Spacer(Modifier.height(14.dp))
                        }
                        CardNumber(state.savedNumber)
                    }
                }
            }
        }
    }
}

/** At least ID-1 card proportions, but grows taller when large font scales need the room. */
private fun Modifier.minAspectRatio(ratio: Float) = layout { measurable, constraints ->
    val minHeight = (constraints.maxWidth / ratio).roundToInt().coerceIn(constraints.minHeight, constraints.maxHeight)
    val placeable = measurable.measure(constraints.copy(minHeight = minHeight))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

/** Two soft accent-tinted arcs give the flat gradient some depth without competing with text. */
@Composable
private fun CardDecoration(accent: Color, modifier: Modifier) {
    Canvas(modifier) {
        drawCircle(
            brush = Brush.radialGradient(listOf(accent.copy(alpha = 0.12f), Color.Transparent), center = Offset(size.width, size.height), radius = size.width * 0.75f),
            radius = size.width * 0.75f,
            center = Offset(size.width, size.height),
        )
        drawCircle(color = Color.White.copy(alpha = 0.06f), radius = size.height * 0.9f, center = Offset(size.width * 1.02f, -size.height * 0.15f))
    }
}

@Composable
private fun CardNumber(number: String) {
    val a11yNumber = stringResource(R.string.card_number_a11y, number.takeLast(4))
    Text(
        CardFormatter.maskCardNumber(number),
        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum", letterSpacing = 1.5.sp),
        fontWeight = FontWeight.SemiBold,
        color = OnCard,
        maxLines = 1,
        modifier = Modifier.semantics { contentDescription = a11yNumber },
    )
}

@Composable
private fun AddCardPill() {
    Row(
        Modifier
            .clip(CircleShape)
            .background(OnCard)
            .padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Add, contentDescription = null, tint = Color(0xFF1B1B1B), modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.action_add_card), style = MaterialTheme.typography.labelLarge, color = Color(0xFF1B1B1B))
    }
}

@Composable
private fun ShowQrPill(branding: CardBranding) {
    Row(
        Modifier
            .clip(CircleShape)
            .background(branding.accent)
            .padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(branding.icon, contentDescription = null, tint = branding.onAccent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.btn_show_qr), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = branding.onAccent)
    }
}

@Composable
private fun CardOverflowMenu(state: CardUiState, title: String, actions: CardActions) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.action_more, title), tint = OnCardMuted)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (state.isConfigured) {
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
