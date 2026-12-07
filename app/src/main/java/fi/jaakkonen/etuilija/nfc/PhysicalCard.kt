package fi.jaakkonen.etuilija.nfc

import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.nfc.apdu.CardChannel
import fi.jaakkonen.etuilija.nfc.plussa.PlussaCardReader
import fi.jaakkonen.etuilija.nfc.sbonus.SBonusCapture
import fi.jaakkonen.etuilija.nfc.sbonus.SBonusCardReader

/** What was read from a card (or another phone) held against this phone. */
sealed interface PhysicalCard {
    val provider: CardProvider

    data class Plussa(val number: String) : PhysicalCard {
        override val provider get() = CardProvider.K_PLUSSA
    }

    data class SBonus(val capture: SBonusCapture) : PhysicalCard {
        override val provider get() = CardProvider.S_BONUS
    }

    companion object {
        /** Reads [provider]'s card through [channel]; null if it is not that card or cannot be read. */
        fun read(provider: CardProvider, channel: CardChannel): PhysicalCard? = when (provider) {
            CardProvider.S_BONUS -> SBonusCardReader.read(channel)?.let(::SBonus)
            CardProvider.K_PLUSSA -> PlussaCardReader.read(channel)?.let(::Plussa)
            CardProvider.LIDL_PLUS -> null
        }
    }
}
