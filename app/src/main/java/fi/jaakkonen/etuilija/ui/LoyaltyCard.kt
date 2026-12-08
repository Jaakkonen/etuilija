package fi.jaakkonen.etuilija.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
fun LoyaltyCard(card: SavedCard, actions: CardActions, modifier: Modifier = Modifier) {
    val branding = remember(card.provider) { card.provider.branding() }
    val title = card.provider.displayName
    val moveUpLabel = stringResource(R.string.action_move_up)
    val moveDownLabel = stringResource(R.string.action_move_down)
    val showQr = actions.onShowQr
    val primaryAction = showQr ?: actions.onStartEdit
    val primaryLabel = stringResource(if (showQr != null) R.string.btn_show_qr else R.string.action_edit)

    Box(
        modifier
            .fillMaxWidth()
            .minAspectRatio(1.586f)
            .shadow(10.dp, CardShape, ambientColor = branding.gradient.first(), spotColor = branding.gradient.first())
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
        Column(Modifier.fillMaxWidth().padding(start = 22.dp, end = 8.dp, top = 12.dp, bottom = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = OnCard,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                Icon(branding.icon, contentDescription = null, tint = branding.accent, modifier = Modifier.size(26.dp))
                CardOverflowMenu(title, actions)
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.padding(end = 14.dp)) {
                CardNumber(card.number)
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
private fun CardOverflowMenu(title: String, actions: CardActions) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.action_more, title), tint = OnCardMuted)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_edit)) },
                leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                onClick = { expanded = false; actions.onStartEdit() },
            )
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
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = MaterialTheme.colorScheme.error) },
                onClick = { expanded = false; actions.onDelete() },
            )
        }
    }
}
