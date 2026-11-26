package fi.jaakkonen.etuilija.hce

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** In-process notifications from the HCE services to the UI. */
object HceEvents {
    private val _sBonusRead = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** Emits when a terminal has read the S-Etukortti number and the NFC session has ended. */
    val sBonusRead: SharedFlow<Unit> = _sBonusRead.asSharedFlow()

    fun notifySBonusRead() {
        _sBonusRead.tryEmit(Unit)
    }
}
