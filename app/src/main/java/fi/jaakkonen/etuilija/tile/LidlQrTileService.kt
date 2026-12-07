package fi.jaakkonen.etuilija.tile

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import fi.jaakkonen.etuilija.MainActivity
import fi.jaakkonen.etuilija.R
import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.data.LoyaltyCardRepository

/** Quick Settings tile that opens the Lidl Plus QR code. Its class name must not change: users add the tile by it. */
class LidlQrTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val configured = LoyaltyCardRepository(applicationContext)
            .cardNumber(CardProvider.LIDL_PLUS).isNotEmpty()
        qsTile?.apply {
            state = if (configured) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                subtitle = getString(if (configured) R.string.tile_show_qr else R.string.tile_not_set)
            }
            updateTile()
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_SHOW_LIDL_QR, true)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // The Intent overload throws UnsupportedOperationException for apps targeting API 34+.
            val pendingIntent = PendingIntent.getActivity(
                this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
