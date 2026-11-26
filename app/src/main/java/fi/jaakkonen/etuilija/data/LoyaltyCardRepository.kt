package fi.jaakkonen.etuilija.data

import android.content.Context
import android.content.SharedPreferences
import fi.jaakkonen.etuilija.hce.SBonusCardReader
import fi.jaakkonen.etuilija.model.CardOrder
import fi.jaakkonen.etuilija.model.CardProvider

/** Minimal key-value abstraction so the repository can be unit tested without Android. */
interface KeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
    fun remove(key: String)
}

class SharedPreferencesStore(private val prefs: SharedPreferences) : KeyValueStore {
    override fun getString(key: String): String? = prefs.getString(key, null)
    override fun putString(key: String, value: String) = prefs.edit().putString(key, value).apply()
    override fun remove(key: String) = prefs.edit().remove(key).apply()
}

class LoyaltyCardRepository(private val store: KeyValueStore) {

    constructor(context: Context) : this(
        SharedPreferencesStore(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))
    )

    companion object {
        const val PREFS_NAME = "etuilija_loyalty_prefs"
        const val KEY_CARD_ORDER = "card_order"
        const val KEY_S_BONUS_CAPTURE = "s_bonus_capture"
    }

    fun getCardNumber(provider: CardProvider): String =
        CardProvider.sanitize(store.getString(provider.storageKey).orEmpty())

    /** Stores the digits of [number]; a number without digits clears the card. */
    fun saveCardNumber(provider: CardProvider, number: String) {
        val clean = CardProvider.sanitize(number)
        if (clean.isEmpty()) clearCardNumber(provider) else store.putString(provider.storageKey, clean)
    }

    fun clearCardNumber(provider: CardProvider) = store.remove(provider.storageKey)

    /** Replies read from the user's physical S-Etukortti, replayed by the card emulation. */
    fun getSBonusCapture(): Map<String, String> = SBonusCardReader.decode(store.getString(KEY_S_BONUS_CAPTURE))

    fun saveSBonusCapture(capture: Map<String, String>) =
        if (capture.isEmpty()) store.remove(KEY_S_BONUS_CAPTURE)
        else store.putString(KEY_S_BONUS_CAPTURE, SBonusCardReader.encode(capture))

    fun getCardOrder(): List<CardProvider> = CardOrder.parse(store.getString(KEY_CARD_ORDER))

    /** Persists [order], normalised to a full permutation of all providers. */
    fun saveCardOrder(order: List<CardProvider>) =
        store.putString(KEY_CARD_ORDER, CardOrder.serialize(CardOrder.normalize(order)))
}
