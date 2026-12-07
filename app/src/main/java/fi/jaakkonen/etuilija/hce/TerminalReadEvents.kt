package fi.jaakkonen.etuilija.hce

import fi.jaakkonen.etuilija.card.CardProvider
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Tells a visible wallet screen that a terminal has read a card, from the card emulation service. */
object TerminalReadEvents {
    private val reads = MutableSharedFlow<CardProvider>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** Emits the card whose number a terminal has just read. */
    val events: SharedFlow<CardProvider> = reads.asSharedFlow()

    /** Delivers [provider] to the screen; false when no screen of the app is listening. */
    fun publish(provider: CardProvider): Boolean {
        if (reads.subscriptionCount.value == 0) return false
        return reads.tryEmit(provider)
    }
}
