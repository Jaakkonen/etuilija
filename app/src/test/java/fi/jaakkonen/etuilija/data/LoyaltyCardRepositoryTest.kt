package fi.jaakkonen.etuilija.data

import fi.jaakkonen.etuilija.model.CardOrder
import fi.jaakkonen.etuilija.model.CardProvider
import org.junit.Assert.*
import org.junit.Test

class LoyaltyCardRepositoryTest {
    private val store = InMemoryStore()
    private val repository = LoyaltyCardRepository(store)

    @Test
    fun savesSanitizedNumbersUnderStableKeys() {
        repository.saveCardNumber(CardProvider.S_BONUS, "6004 07-12 3456")
        assertEquals("6004071234 56".replace(" ", ""), repository.getCardNumber(CardProvider.S_BONUS))
        // Keys must stay compatible with data written by earlier versions.
        assertEquals(setOf("card_s_bonus"), store.values.keys)
    }

    @Test
    fun missingCardsAreEmpty() {
        CardProvider.entries.forEach { assertEquals("", repository.getCardNumber(it)) }
    }

    @Test
    fun savingNumberWithoutDigitsClearsCard() {
        repository.saveCardNumber(CardProvider.K_PLUSSA, "6006123456789012")
        repository.saveCardNumber(CardProvider.K_PLUSSA, "  --  ")
        assertEquals("", repository.getCardNumber(CardProvider.K_PLUSSA))
        assertFalse(store.values.containsKey(CardProvider.K_PLUSSA.storageKey))
    }

    @Test
    fun corruptStoredValuesAreSanitizedOnRead() {
        store.values[CardProvider.LIDL_PLUS.storageKey] = "77 12x34"
        assertEquals("771234", repository.getCardNumber(CardProvider.LIDL_PLUS))
    }

    @Test
    fun clearRemovesOnlyThatCard() {
        repository.saveCardNumber(CardProvider.S_BONUS, "600407123456")
        repository.saveCardNumber(CardProvider.LIDL_PLUS, "771234567890123456")
        repository.clearCardNumber(CardProvider.S_BONUS)
        assertEquals("", repository.getCardNumber(CardProvider.S_BONUS))
        assertEquals("771234567890123456", repository.getCardNumber(CardProvider.LIDL_PLUS))
    }

    @Test
    fun cardOrderDefaultsAndPersists() {
        assertEquals(CardOrder.DEFAULT, repository.getCardOrder())
        val order = listOf(CardProvider.LIDL_PLUS, CardProvider.K_PLUSSA, CardProvider.S_BONUS)
        repository.saveCardOrder(order)
        assertEquals(order, repository.getCardOrder())
    }

    @Test
    fun partialCardOrderIsNormalized() {
        repository.saveCardOrder(listOf(CardProvider.LIDL_PLUS, CardProvider.LIDL_PLUS))
        assertEquals(
            listOf(CardProvider.LIDL_PLUS, CardProvider.S_BONUS, CardProvider.K_PLUSSA),
            repository.getCardOrder(),
        )
    }
}
