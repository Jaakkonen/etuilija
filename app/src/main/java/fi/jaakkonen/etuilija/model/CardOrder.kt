package fi.jaakkonen.etuilija.model

/** Pure helpers for the user-defined display order of cards. */
object CardOrder {
    /**
     * Lidl Plus first: its QR code is opened at every visit, whereas the NFC cards work in the
     * background and are rarely opened once set up.
     */
    val DEFAULT: List<CardProvider> = listOf(CardProvider.LIDL_PLUS, CardProvider.S_BONUS, CardProvider.K_PLUSSA)

    /**
     * Parses a persisted order. Unknown or duplicate entries are dropped and providers missing
     * from the stored value are appended in their default position, so the result is always a
     * permutation of [CardProvider.entries].
     */
    fun parse(serialized: String?): List<CardProvider> {
        if (serialized.isNullOrBlank()) return DEFAULT
        return normalize(
            serialized.split(',').mapNotNull { name -> CardProvider.entries.firstOrNull { it.name == name.trim() } }
        )
    }

    /** Removes duplicates and appends any missing providers in default order. */
    fun normalize(order: List<CardProvider>): List<CardProvider> {
        val distinct = order.distinct()
        return distinct + DEFAULT.filterNot { it in distinct }
    }

    fun serialize(order: List<CardProvider>): String = order.joinToString(",") { it.name }

    /** Moves [provider] by [offset] positions, clamped to the list bounds. */
    fun move(order: List<CardProvider>, provider: CardProvider, offset: Int): List<CardProvider> {
        val from = order.indexOf(provider)
        if (from < 0) return order
        val to = (from.toLong() + offset).coerceIn(0L, order.lastIndex.toLong()).toInt()
        if (to == from) return order
        return order.toMutableList().apply { add(to, removeAt(from)) }
    }
}
