package fi.jaakkonen.etuilija.model

import net.jqwik.api.*
import org.junit.Assert.*

class CardOrderPropertyTest {

    @Provide
    fun orders(): Arbitrary<List<CardProvider>> =
        Arbitraries.of(CardOrder.DEFAULT.permutations())

    @Property
    fun parseAlwaysReturnsAPermutation(@ForAll raw: String) {
        val order = CardOrder.parse(raw)
        assertEquals(CardProvider.entries.toSet(), order.toSet())
        assertEquals(CardProvider.entries.size, order.size)
    }

    @Property
    fun serializeParseRoundTrip(@ForAll("orders") order: List<CardProvider>) {
        assertEquals(order, CardOrder.parse(CardOrder.serialize(order)))
    }

    @Property
    fun moveKeepsPermutationAndPlacesItemCorrectly(
        @ForAll("orders") order: List<CardProvider>,
        @ForAll provider: CardProvider,
        @ForAll offset: Int,
    ) {
        val moved = CardOrder.move(order, provider, offset)
        assertEquals(order.toSet(), moved.toSet())
        assertEquals(order.size, moved.size)
        val expectedIndex = (order.indexOf(provider).toLong() + offset).coerceIn(0, order.lastIndex.toLong()).toInt()
        assertEquals(expectedIndex, moved.indexOf(provider))
    }

    @Property
    fun moveUpThenDownRestores(@ForAll("orders") order: List<CardProvider>, @ForAll provider: CardProvider) {
        if (order.indexOf(provider) > 0) {
            assertEquals(order, CardOrder.move(CardOrder.move(order, provider, -1), provider, 1))
        }
    }

    @Example
    fun parseDropsUnknownAndDuplicateEntries() {
        assertEquals(
            listOf(CardProvider.LIDL_PLUS, CardProvider.S_BONUS, CardProvider.K_PLUSSA),
            CardOrder.parse("LIDL_PLUS, BOGUS,LIDL_PLUS,S_BONUS"),
        )
        assertEquals(CardOrder.DEFAULT, CardOrder.parse(null))
        assertEquals(CardOrder.DEFAULT, CardOrder.parse(""))
    }

    private fun <T> List<T>.permutations(): List<List<T>> =
        if (size <= 1) listOf(this)
        else flatMap { head -> (this - head).permutations().map { listOf(head) + it } }
}
