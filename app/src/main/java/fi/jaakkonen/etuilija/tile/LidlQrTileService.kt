package fi.jaakkonen.etuilija.tile

import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import fi.jaakkonen.etuilija.MainActivity
import fi.jaakkonen.etuilija.data.LoyaltyCardRepository
import fi.jaakkonen.etuilija.model.CardProvider

class LidlQrTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val repo = LoyaltyCardRepository(applicationContext)
        val lidlNumber = repo.getCardNumber(CardProvider.LIDL_PLUS)
        qsTile?.apply {
            state = if (lidlNumber.isNotBlank()) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            subtitle = if (lidlNumber.isNotBlank()) "Show QR" else "Not set"
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_SHOW_LIDL_QR, true)
        }
        startActivityAndCollapse(intent)
    }
}
