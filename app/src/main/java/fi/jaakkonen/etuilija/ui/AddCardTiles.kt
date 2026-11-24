package fi.jaakkonen.etuilija.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fi.jaakkonen.etuilija.R
import fi.jaakkonen.etuilija.model.CardProvider

private val TileShape = RoundedCornerShape(18.dp)

/**
 * Compact entry points for cards that are not set up yet. They stay out of the way of the
 * cards in use; once a number is saved the provider moves up into the card list.
 */
@Composable
fun AddCardTiles(providers: List<CardProvider>, onAdd: (CardProvider) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.section_add_cards),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, bottom = 10.dp).semantics { heading() },
        )
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            providers.forEach { provider ->
                AddCardTile(provider, onClick = { onAdd(provider) }, modifier = Modifier.weight(1f).fillMaxHeight())
            }
            // Keep tiles the same width however many are left.
            repeat(CardProvider.entries.size - providers.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun AddCardTile(provider: CardProvider, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val branding = remember(provider) { provider.branding() }
    val title = stringResource(branding.title)
    val a11y = stringResource(R.string.add_card_a11y, title)
    Column(
        modifier
            .clip(TileShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .clearAndSetSemantics { contentDescription = a11y; role = Role.Button }
            .padding(horizontal = 8.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(branding.gradient)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}
