package fi.jaakkonen.etuilija.data

import android.content.Context
import android.content.SharedPreferences
import fi.jaakkonen.etuilija.card.CardNumbers
import fi.jaakkonen.etuilija.card.CardOrder
import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.nfc.sbonus.SBonusCapture

/**
 * The user's cards. Read by the wallet screen, the card emulation and the Quick Settings tile, so
 * every rule about what may be stored together lives here.
 */
class LoyaltyCardRepository(private val prefs: SharedPreferences) {

    constructor(context: Context) : this(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))

    /** The saved number as digits; "" when the card is not set up. */
    fun cardNumber(provider: CardProvider): String =
        CardNumbers.sanitize(prefs.getString(provider.storageKey, null).orEmpty())

    /**
     * Stores the digits of [number]; a number without digits removes the card. An S-Etukortti
     * capture of a different card is dropped, so the emulation never replays someone else's number.
     */
    fun saveCardNumber(provider: CardProvider, number: String) {
        val clean = CardNumbers.sanitize(number)
        if (clean.isEmpty()) return removeCard(provider)
        put(provider.storageKey, clean)
        if (provider == CardProvider.S_BONUS) {
            val captured = sBonusCapture()?.cardNumber
            if (captured != null && captured != clean) saveSBonusCapture(null)
        }
    }

    /** Removes the card, together with anything read from it. */
    fun removeCard(provider: CardProvider) {
        put(provider.storageKey, null)
        if (provider == CardProvider.S_BONUS) saveSBonusCapture(null)
    }

    /** Replies read from the user's physical S-Etukortti, replayed by the card emulation. */
    fun sBonusCapture(): SBonusCapture? = SBonusCapture.decode(prefs.getString(KEY_S_BONUS_CAPTURE, null))

    fun saveSBonusCapture(capture: SBonusCapture?) = put(KEY_S_BONUS_CAPTURE, capture?.encode())

    fun cardOrder(): List<CardProvider> = CardOrder.parse(prefs.getString(KEY_CARD_ORDER, null))

    /** Persists [order], normalised to a full permutation of all providers. */
    fun saveCardOrder(order: List<CardProvider>) =
        put(KEY_CARD_ORDER, CardOrder.serialize(CardOrder.normalize(order)))

    /** Stores [value] under [key]; null removes it. */
    private fun put(key: String, value: String?) = prefs.edit().putString(key, value).apply()

    companion object {
        // Keys are kept compatible with data written by earlier versions.
        private const val PREFS_NAME = "etuilija_loyalty_prefs"
        private const val KEY_CARD_ORDER = "card_order"
        private const val KEY_S_BONUS_CAPTURE = "s_bonus_capture"

        private val CardProvider.storageKey: String
            get() = when (this) {
                CardProvider.S_BONUS -> "card_s_bonus"
                CardProvider.K_PLUSSA -> "card_k_plussa"
                CardProvider.LIDL_PLUS -> "card_lidl_plus"
            }
    }
}
