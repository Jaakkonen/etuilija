package fi.jaakkonen.etuilija.hce

import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.nfc.apdu.PaymentDirectory
import fi.jaakkonen.etuilija.nfc.apdu.hexToBytes
import fi.jaakkonen.etuilija.nfc.apdu.toHex
import fi.jaakkonen.etuilija.nfc.plussa.PlussaApplication
import fi.jaakkonen.etuilija.nfc.sbonus.SBonusApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Plays an S-Group terminal against the HCE command emulator. The commands and the expected
 * replies are the ones recorded at an S-market terminal reading S-mobiili (NFC snoop log,
 * 2026-11-27), with a test card number in place of the real one.
 */
class SBonusTerminalFlowTest {

    private val number = "60040712345678901"
    private val cards = mutableMapOf(CardProvider.S_BONUS to number)
    private val emulator = LoyaltyCardEmulator(cardNumber = { cards[it].orEmpty() })

    private fun send(hex: String): String = emulator.process(hex.hexToBytes()).toHex()

    private val selectBonus = "00A4040007A000000379000000"
    private val fci = "6F1F8407A0000003790000A5145005424F4E55539F38039F1A02BF0C04DF6501029000"

    @Test
    fun answersTheTerminalLikeSMobiili() {
        // The terminal first probes applications Etuilija does not have.
        assertEquals("6A82", send("00A4040010A000000077010800070000FE0000010000"))

        // It selects the bonus application by name, not through a payment directory.
        assertEquals(fci, send(selectBonus))
        assertEquals(CardProvider.S_BONUS, emulator.selectedApplication)
        assertNull(emulator.terminalRead)

        // SFI 1: the card number, then "record not found" ends the file.
        assertEquals("700CDF660960040712345678901F9000", send("00B2010C00"))
        assertEquals(CardProvider.S_BONUS, emulator.terminalRead)
        assertEquals("6A83", send("00B2020C00"))

        // It selects again and reads SFI 3 the same way.
        assertEquals(fci, send(selectBonus))
        assertEquals("7017DF741401010000000000000000000000000000000000009000", send("00B2011C00"))
        assertEquals("6A83", send("00B2021C00"))

        // Field off: the session is over and nothing leaks into the next tap.
        emulator.endSession()
        assertNull(emulator.terminalRead)
    }

    /** A real card keeps its validity in SFI 2; files that do not exist say so. */
    @Test
    fun otherFilesMatchARealCard() {
        send(selectBonus)
        assertEquals("700ADF700100DF71039912319000", send("00B2011400"))
        assertEquals("6A83", send("00B2021400"))
        assertEquals("6A83", send("00B2012400"))
    }

    @Test
    fun eighteenDigitNumberFillsTheRecord() {
        cards[CardProvider.S_BONUS] = "600407123456789012"
        send(selectBonus)
        assertEquals("700CDF66096004071234567890129000", send("00B2010C00"))
    }

    @Test
    fun withoutAnSEtukorttiThereAreNoRecords() {
        cards.clear()
        send(selectBonus)
        assertEquals("6A83", send("00B2010C00"))
        assertNull(emulator.terminalRead)
    }

    @Test
    fun fciTemplateLengthsAreConsistent() {
        val body = SBonusApplication.FCI.dropLast(4).hexToBytes()
        assertEquals(body.size - 2, body[1].toInt())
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
        send(selectBonus)
        assertEquals("700CDF660960040712345678901F9000", send("00B2010C00"))
    }

    /** With both cards, the K-Plussa reply to 1PAY must still lead an S terminal to the bonus card. */
    @Test
    fun withAPlussaCardTooTheDirectoryFileStillListsTheBonusApplication() {
        cards[CardProvider.K_PLUSSA] = "7032401234567890"
        val pse = send("00A404000E315041592E5359532E4444463031")
        assertEquals(PlussaApplication.pseResponse("7032401234567890").toHex(), pse)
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

    /** The FCI carries a PDOL, so GET PROCESSING OPTIONS must point at records that exist. */
    @Test
    fun processingOptionsPointAtRecordsThatExist() {
        send(selectBonus)
        val gpo = send("80A80000048302024600")
        assertEquals("800A000008010100100101009000", gpo)
        // Follow the AFL exactly as a terminal would: (SFI << 3 | 4) as P2, first..last record.
        val afl = gpo.substring(8, gpo.length - 4).chunked(8)
        val records = afl.flatMap { entry ->
            val sfi = entry.substring(0, 2).toInt(16) shr 3
            (entry.substring(2, 4).toInt(16)..entry.substring(4, 6).toInt(16)).map { rec ->
                send("00B2%02X%02X00".format(rec, (sfi shl 3) or 4))
            }
        }
        assertEquals(listOf("700CDF660960040712345678901F9000", SBonusApplication.VALIDITY_RECORD), records)
    }

    @Test
    fun processingOptionsWithoutTheBonusApplicationSelectedStayAsBefore() {
        assertEquals("9000", send("80A80000028300"))
    }

    /**
     * Etuilija must never register the payment directory (2PAY.SYS.DDF01): that would take payment
     * taps away from the payment app. The terminal finds the bonus application by its own name.
     */
    @Test
    fun onlyTheBonusApplicationIsRegisteredNotThePaymentDirectory() {
        val services = File("src/main/res/xml").listFiles()!!.filter { it.name.startsWith("apduservice") }
        assertEquals(listOf("apduservice.xml"), services.map { it.name })
        val xml = services.single().readText()
        assertFalse(xml.contains(PaymentDirectory.PPSE))
        assertFalse(xml.contains("payment\""))
        assertTrue(xml.contains("""android:name="${SBonusApplication.AID}""""))
    }
}
