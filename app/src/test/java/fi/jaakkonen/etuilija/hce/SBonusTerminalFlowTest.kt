package fi.jaakkonen.etuilija.hce

import fi.jaakkonen.etuilija.model.CardProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Plays an S-Group terminal against the HCE command processor: payment directory first, then the
 * bonus application it advertises, then the records. Unlike the K-Plussa flow there is no official
 * implementation to compare with; this checks that the exchange is internally consistent.
 */
class SBonusTerminalFlowTest {

    private val number = "600407123456789012"
    private val cards = mutableMapOf(CardProvider.S_BONUS to number)
    private val processor = ApduCommandProcessor { cards[it].orEmpty() }

    private fun send(hex: String): String = processor.process(hex.hexToBytes()).toHex()

    private val selectPpse = "00A404000E325041592E5359532E444446303100"

    @Test
    fun terminalFindsTheBonusApplicationThroughThePaymentDirectoryAndReadsTheNumber() {
        // 1. SELECT 2PAY.SYS.DDF01 -> directory entry (tag 4F) names the bonus application.
        val directory = send(selectPpse)
        assertTrue(directory.endsWith("9000"))
        val entry = directory.indexOf("4F07")
        assertTrue("no application entry in the directory", entry > 0)
        val advertisedAid = directory.substring(entry + 4, entry + 4 + 14)
        assertEquals(ApduProtocol.AID_S_BONUS, advertisedAid)

        // 2. SELECT the advertised application -> FCI echoing the same AID.
        val fci = send("00A4040007${advertisedAid}00")
        assertTrue(fci.startsWith("6F") && fci.endsWith("9000"))
        assertTrue(fci.contains("8407$advertisedAid"))
        assertEquals(CardProvider.S_BONUS, processor.selectedApp)
        assertFalse(processor.sBonusRead)

        // 3. READ RECORD 1 of SFI 1 and SFI 2 -> the second carries the card number in BCD.
        assertTrue(send("00B2010C00").endsWith("9000"))
        assertEquals("700CDF6609${number}9000", send("00B2011400"))
        assertTrue(processor.sBonusRead)

        // 4. Field off: the session is over and nothing leaks into the next tap.
        processor.reset()
        assertFalse(processor.sBonusRead)
    }

    @Test
    fun seventeenDigitNumberIsPaddedWithF() {
        cards[CardProvider.S_BONUS] = "60040712345678901"
        assertEquals("700CDF660960040712345678901F9000", send("00B2011400"))
    }

    @Test
    fun withoutAnSEtukorttiThePaymentDirectoryIsNotAnswered() {
        cards.clear()
        assertEquals("6A82", send(selectPpse))
        assertEquals("6A83", send("00B2011400"))
        assertFalse(processor.sBonusRead)
    }

    @Test
    fun directoryTemplateLengthsAreConsistent() {
        val body = ApduProtocol.PPSE_RESPONSE_HEX.dropLast(4).hexToBytes()
        assertEquals(0x6F.toByte(), body[0])
        assertEquals(body.size - 2, body[1].toInt())
        val fci = ApduProtocol.S_BONUS_FCI_RESPONSE_HEX.dropLast(4).hexToBytes()
        assertEquals(fci.size - 2, fci[1].toInt())
    }

    /**
     * The payment directory must be registered by the foreground-only service and nowhere else,
     * or Etuilija would compete with the payment app when it is not open.
     */
    @Test
    fun paymentDirectoryIsRegisteredOnlyByTheForegroundService() {
        val tap = File("src/main/res/xml/apduservice_sbonus_tap.xml").readText()
        val always = File("src/main/res/xml/apduservice.xml").readText()
        assertTrue(tap.contains("""android:name="${ApduProtocol.AID_PPSE}""""))
        assertTrue(tap.contains("""android:category="other""""))
        assertFalse(tap.contains("payment\""))
        assertFalse(always.contains(ApduProtocol.AID_PPSE))
        assertTrue(always.contains("""android:name="${ApduProtocol.AID_S_BONUS}""""))
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains(".hce.SBonusTapHceService"))
        assertTrue(manifest.contains("@xml/apduservice_sbonus_tap"))
    }
}
