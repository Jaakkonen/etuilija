package fi.jaakkonen.etuilija.data

import android.content.Context
import android.content.SharedPreferences
import fi.jaakkonen.etuilija.model.CardProvider

class LoyaltyCardRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        const val PREFS_NAME = "etuilija_loyalty_prefs"
        const val KEY_S_BONUS = "card_s_bonus"
        const val KEY_K_PLUSSA = "card_k_plussa"
        const val KEY_LIDL_PLUS = "card_lidl_plus"
    }

    fun getCardNumber(provider: CardProvider): String {
        val key = when (provider) {
            CardProvider.S_BONUS -> KEY_S_BONUS
            CardProvider.K_PLUSSA -> KEY_K_PLUSSA
            CardProvider.LIDL_PLUS -> KEY_LIDL_PLUS
        }
        return prefs.getString(key, "") ?: ""
    }

    fun saveCardNumber(provider: CardProvider, number: String) {
        val clean = CardProvider.sanitize(number)
        val key = when (provider) {
            CardProvider.S_BONUS -> KEY_S_BONUS
            CardProvider.K_PLUSSA -> KEY_K_PLUSSA
            CardProvider.LIDL_PLUS -> KEY_LIDL_PLUS
        }
        prefs.edit().putString(key, clean).apply()
    }

    fun clearCardNumber(provider: CardProvider) {
        val key = when (provider) {
            CardProvider.S_BONUS -> KEY_S_BONUS
            CardProvider.K_PLUSSA -> KEY_K_PLUSSA
            CardProvider.LIDL_PLUS -> KEY_LIDL_PLUS
        }
        prefs.edit().remove(key).apply()
    }
}
