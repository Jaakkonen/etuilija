package fi.jaakkonen.etuilija.nfc

import org.junit.Assert.assertEquals
import org.junit.Test

class NfcStatusTest {
    @Test
    fun mapsDeviceCapabilities() {
        assertEquals(NfcStatus.READY, NfcStatus.from(hasHce = true, hasAdapter = true, isEnabled = true))
        assertEquals(NfcStatus.DISABLED, NfcStatus.from(hasHce = true, hasAdapter = true, isEnabled = false))
        assertEquals(NfcStatus.UNSUPPORTED, NfcStatus.from(hasHce = false, hasAdapter = true, isEnabled = true))
        assertEquals(NfcStatus.UNSUPPORTED, NfcStatus.from(hasHce = true, hasAdapter = false, isEnabled = false))
    }
}
