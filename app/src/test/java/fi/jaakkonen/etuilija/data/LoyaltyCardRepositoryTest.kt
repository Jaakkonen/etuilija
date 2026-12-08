package fi.jaakkonen.etuilija.data

import fi.jaakkonen.etuilija.card.CardOrder
import fi.jaakkonen.etuilija.card.CardProvider
import org.junit.Assert.*
import org.junit.Test

class LoyaltyCardRepositoryTest {
    private val store = InMemoryPrefs()
    private val repository = LoyaltyCardRepository(store)

    @Test
    fun savesSanitizedNumbersUnderStableKeys() {
        repository.saveCardNumber(CardProvider.S_BONUS, "6004 07-12 3456")
        assertEquals("6004071234 56".replace(" ", ""), repository.cardNumber(CardProvider.S_BONUS))
        // Keys must stay compatible with data written by earlier versions.
        assertEquals(setOf("card_s_bonus"), store.values.keys)
        repository.saveCardNumber(CardProvider.K_PLUSSA, "6006123456789012")
        repository.saveCardNumber(CardProvider.LIDL_PLUS, "771234567890123456")
        repository.saveCardOrder(CardOrder.DEFAULT)
        assertEquals(setOf("card_s_bonus", "card_k_plussa", "card_lidl_plus", "card_order"), store.values.keys)
    }

    @Test
    fun missingCardsAreEmpty() {
        CardProvider.entries.forEach { assertEquals("", repository.cardNumber(it)) }
    }

    @Test
    fun savingNumberWithoutDigitsClearsCard() {
        repository.saveCardNumber(CardProvider.K_PLUSSA, "6006123456789012")
        repository.saveCardNumber(CardProvider.K_PLUSSA, "  --  ")
        assertEquals("", repository.cardNumber(CardProvider.K_PLUSSA))
        assertFalse(store.values.containsKey("card_k_plussa"))
    }

    @Test
    fun corruptStoredValuesAreSanitizedOnRead() {
        store.values["card_lidl_plus"] = "77 12x34"
        assertEquals("771234", repository.cardNumber(CardProvider.LIDL_PLUS))
    }

    @Test
    fun clearRemovesOnlyThatCard() {
        repository.saveCardNumber(CardProvider.S_BONUS, "600407123456")
        repository.saveCardNumber(CardProvider.LIDL_PLUS, "771234567890123456")
        repository.removeCard(CardProvider.S_BONUS)
        assertEquals("", repository.cardNumber(CardProvider.S_BONUS))
        assertEquals("771234567890123456", repository.cardNumber(CardProvider.LIDL_PLUS))
    }

    @Test
    fun cardOrderDefaultsAndPersists() {
        assertEquals(CardOrder.DEFAULT, repository.cardOrder())
        val order = listOf(CardProvider.LIDL_PLUS, CardProvider.K_PLUSSA, CardProvider.S_BONUS)
        repository.saveCardOrder(order)
        assertEquals(order, repository.cardOrder())
    }

    @Test
    fun partialCardOrderIsNormalized() {
        repository.saveCardOrder(listOf(CardProvider.LIDL_PLUS, CardProvider.LIDL_PLUS))
        assertEquals(
            listOf(CardProvider.LIDL_PLUS, CardProvider.S_BONUS, CardProvider.K_PLUSSA),
            repository.cardOrder(),
        )
    }
}
