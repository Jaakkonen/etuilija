package fi.jaakkonen.etuilija.hce

import fi.jaakkonen.etuilija.model.CardProvider
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** In-process notifications from the HCE services to the UI. */
object HceEvents {
    private val _cardRead = MutableSharedFlow<CardProvider>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** Emits the card whose number a terminal has just read. */
    val cardRead: SharedFlow<CardProvider> = _cardRead.asSharedFlow()

    /** Tells the UI about a read; false when no screen of the app is listening. */
    fun notifyCardRead(provider: CardProvider): Boolean {
        if (_cardRead.subscriptionCount.value == 0) return false
        return _cardRead.tryEmit(provider)
    }
}
