package fi.jaakkonen.etuilija.nfc

import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.nfc.apdu.CardChannel
import fi.jaakkonen.etuilija.nfc.plussa.PlussaCardReader
import fi.jaakkonen.etuilija.nfc.sbonus.SBonusCardReader

/** A card number read over NFC from a physical card (or another phone). */
data class PhysicalCard(val provider: CardProvider, val number: String) {
    companion object {
        /** Reads [provider]'s card through [channel]; null if it is not that card or cannot be read. */
        fun read(provider: CardProvider, channel: CardChannel): PhysicalCard? {
            val number = when (provider) {
                CardProvider.S_BONUS -> SBonusCardReader.read(channel)
                CardProvider.K_PLUSSA -> PlussaCardReader.read(channel)
                CardProvider.LIDL_PLUS -> null
            } ?: return null
            return PhysicalCard(provider, number)
        }
    }
}
