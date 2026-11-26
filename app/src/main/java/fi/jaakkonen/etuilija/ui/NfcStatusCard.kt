package fi.jaakkonen.etuilija.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.PortableWifiOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fi.jaakkonen.etuilija.R

@Composable
fun NfcStatusCard(
    status: NfcStatus,
    hasNfcCard: Boolean,
    hasSBonus: Boolean,
    hasKPlussa: Boolean,
    sBonusBlocked: Boolean,
    onOpenPaymentSettings: () -> Unit,
    onOpenNfcSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val (container, accent) = when (status) {
        NfcStatus.READY -> colors.surfaceContainer to colors.primary
        NfcStatus.DISABLED -> colors.errorContainer to colors.error
        NfcStatus.UNSUPPORTED -> colors.surfaceContainer to colors.onSurfaceVariant
    }
    val content = if (status == NfcStatus.DISABLED) colors.onErrorContainer else colors.onSurface
    val (title, description) = when {
        status == NfcStatus.UNSUPPORTED -> R.string.nfc_unsupported_title to R.string.nfc_unsupported_desc
        status == NfcStatus.DISABLED -> R.string.nfc_disabled_title to R.string.nfc_disabled_desc
        hasSBonus && sBonusBlocked -> R.string.s_bonus_blocked_title to R.string.s_bonus_blocked_desc
        hasSBonus && hasKPlussa -> R.string.hce_active_title to R.string.hce_active_desc_both
        hasSBonus -> R.string.hce_active_title to R.string.hce_active_desc_s
        hasNfcCard -> R.string.hce_active_title to R.string.hce_active_desc
        else -> R.string.nfc_no_cards_title to R.string.nfc_no_cards_desc
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (status == NfcStatus.UNSUPPORTED) Icons.Filled.PortableWifiOff else Icons.Filled.Nfc,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    Text(stringResource(description), style = MaterialTheme.typography.bodySmall, color = content.copy(alpha = 0.72f))
                }
            }
            val needsPaymentSetting = status == NfcStatus.READY && hasSBonus && sBonusBlocked
            if (status == NfcStatus.DISABLED || needsPaymentSetting) {
                Spacer(Modifier.height(12.dp))
                FilledTonalButton(
                    onClick = if (needsPaymentSetting) onOpenPaymentSettings else onOpenNfcSettings,
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.action_open_nfc_settings))
                }
            }
        }
    }
}
