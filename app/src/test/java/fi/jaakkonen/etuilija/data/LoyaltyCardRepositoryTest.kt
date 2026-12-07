package fi.jaakkonen.etuilija.data

import fi.jaakkonen.etuilija.card.CardOrder
import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.nfc.sbonus.SBonusCapture
import org.junit.Assert.*
import org.junit.Test

class LoyaltyCardRepositoryTest {
    private val store = InMemoryStore()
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

    private val capture = SBonusCapture.decode("SELECT=6F009000;R2.1=700CDF66096004071234567890129000")!!

    @Test
    fun captureIsStoredInTheFormatOfEarlierVersions() {
        repository.saveSBonusCapture(capture)
        assertEquals("SELECT=6F009000;R2.1=700CDF66096004071234567890129000", store.values["s_bonus_capture"])
        assertEquals(capture, repository.sBonusCapture())
        repository.saveSBonusCapture(null)
        assertNull(repository.sBonusCapture())
        assertFalse(store.values.containsKey("s_bonus_capture"))
    }

    @Test
    fun captureStaysWithTheNumberItWasReadFrom() {
        repository.saveSBonusCapture(capture)
        repository.saveCardNumber(CardProvider.S_BONUS, "6004 0712 3456 7890 12")
        assertEquals(capture, repository.sBonusCapture())
        // Other cards do not affect it.
        repository.saveCardNumber(CardProvider.K_PLUSSA, "6006123456789012")
        repository.removeCard(CardProvider.K_PLUSSA)
        assertEquals(capture, repository.sBonusCapture())
    }

    @Test
    fun anotherNumberOrRemovingTheCardDropsTheCapture() {
        repository.saveSBonusCapture(capture)
        repository.saveCardNumber(CardProvider.S_BONUS, "600407999999999999")
        assertNull(repository.sBonusCapture())

        repository.saveSBonusCapture(capture)
        repository.saveCardNumber(CardProvider.S_BONUS, "600407123456789012")
        repository.removeCard(CardProvider.S_BONUS)
        assertNull(repository.sBonusCapture())
    }

    @Test
    fun captureWithoutANumberIsKeptWithAnyNumber() {
        val noNumber = SBonusCapture.decode("SELECT=6F009000;R1.1=70009000")!!
        repository.saveSBonusCapture(noNumber)
        repository.saveCardNumber(CardProvider.S_BONUS, "600407999999999999")
        assertEquals(noNumber, repository.sBonusCapture())
    }
}
