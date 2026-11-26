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
     * Terminals also probe the contact-style directory (1PAY.SYS.DDF01) over NFC. A real
     * S-Etukortti answers with a pointer to its directory file, which lists the bonus application.
     */
    @Test
    fun contactStyleDirectoryListsTheBonusApplicationLikeARealCard() {
        val selectPse = "00A404000E315041592E5359532E4444463031"
        assertEquals(
            "6F2A840E315041592E5359532E4444463031A5188801015F2D046669656E" +
                "BF0C0BDF02020246DF47037502229000",
            send(selectPse),
        )
        // 88 01 01 -> directory is SFI 1; record 1 holds the entry, record 2 ends the list.
        assertEquals("701261104F07A00000037900005005424F4E55539000", send("00B2010C00"))
        assertEquals("6A83", send("00B2020C00"))
        // Selecting the application switches SFI 1 back to the application's own record.
        send("00A4040007A0000003790000")
        assertEquals(ApduProtocol.SFI1_RESPONSE_HEX, send("00B2010C00"))
    }

    /** With both cards, the K-Plussa reply to 1PAY must still lead an S terminal to the bonus card. */
    @Test
    fun withAPlussaCardTooTheDirectoryFileStillListsTheBonusApplication() {
        cards[CardProvider.K_PLUSSA] = "7032401234567890"
        val pse = send("00A404000E315041592E5359532E4444463031")
        assertEquals(ApduProtocol.buildPlussaPseResponse("7032401234567890").toHex(), pse)
        assertTrue("PSE must point at SFI 1", pse.contains("880101"))
        assertEquals("701261104F07A00000037900005005424F4E55539000", send("00B2010C00"))
    }

    @Test
    fun plussaOnlyDirectoryFileHasNoEntries() {
        cards.clear()
        cards[CardProvider.K_PLUSSA] = "7032401234567890"
        send("00A404000E315041592E5359532E4444463031")
        assertEquals("6A83", send("00B2010C00"))
    }

    /** The FCI carries a PDOL, so GET PROCESSING OPTIONS must return a usable AIP/AFL. */
    @Test
    fun processingOptionsPointAtTheTwoRecordsThatExist() {
        send("00A4040007A0000003790000")
        val gpo = send("80A8000004830202460 0".replace(" ", ""))
        assertEquals("800A000008010100100101009000", gpo)
        // Follow the AFL exactly as a terminal would: (SFI << 3 | 4) as P2, first..last record.
        val afl = gpo.substring(8, gpo.length - 4).chunked(8)
        val records = afl.flatMap { entry ->
            val sfi = entry.substring(0, 2).toInt(16) shr 3
            (entry.substring(2, 4).toInt(16)..entry.substring(4, 6).toInt(16)).map { rec ->
                send("00B2%02X%02X00".format(rec, (sfi shl 3) or 4))
            }
        }
        assertEquals(listOf(ApduProtocol.SFI1_RESPONSE_HEX, "700CDF6609${number}9000"), records)
        assertTrue(processor.sBonusRead)
    }

    @Test
    fun processingOptionsWithoutTheBonusApplicationSelectedStayAsBefore() {
        assertEquals("9000", send("80A80000028300"))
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
