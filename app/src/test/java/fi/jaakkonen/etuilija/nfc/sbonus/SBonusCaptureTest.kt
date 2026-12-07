package fi.jaakkonen.etuilija.nfc.sbonus

import fi.jaakkonen.etuilija.nfc.apdu.hexToBytes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SBonusCaptureTest {

    /** As stored by earlier versions; must keep decoding. */
    private val stored = "SELECT=6F098407A00000037900009000;GPO=800600801001020090 00;R2.1=700CDF66096004071234567890129000"
        .replace(" ", "")

    @Test
    fun decodesTheStoredFormat() {
        val capture = SBonusCapture.decode(stored)!!
        assertEquals("600407123456789012", capture.cardNumber)
        assertEquals(setOf(RecordAddress(2, 1)), capture.records.keys)
        assertEquals(stored, capture.encode())
    }

    @Test
    fun captureWithoutProcessingOptionsSurvivesStorage() {
        val capture = SBonusCapture(
            select = "6F009000".hexToBytes(),
            processingOptions = null,
            records = mapOf(RecordAddress(1, 1) to "70009000".hexToBytes()),
        )
        assertEquals(capture, SBonusCapture.decode(capture.encode()))
        assertNull(capture.cardNumber)
    }

    @Test
    fun garbageIsNothingToReplay() {
        assertNull(SBonusCapture.decode(null))
        assertNull(SBonusCapture.decode(""))
        assertNull(SBonusCapture.decode("R1.1=zz;nonsense;=;X=9"))
        // Records alone, or a SELECT alone, cannot be replayed.
        assertNull(SBonusCapture.decode("R1.1=70009000"))
        assertNull(SBonusCapture.decode("SELECT=6F009000"))
    }

    @Test
    fun numberMustBeDigits() {
        assertNull(SBonusCapture.decode("SELECT=6F009000;R1.1=7003DF66009000")!!.cardNumber)
        assertNull(SBonusCapture.decode("SELECT=6F009000;R1.1=7004DF6602AB129000")!!.cardNumber)
    }
}
