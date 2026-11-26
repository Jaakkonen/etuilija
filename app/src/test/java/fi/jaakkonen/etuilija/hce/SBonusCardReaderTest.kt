package fi.jaakkonen.etuilija.hce

import fi.jaakkonen.etuilija.model.CardProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reads a simulated physical card and checks that the emulation then answers a terminal with
 * exactly the bytes the card gave, whatever they are.
 */
class SBonusCardReaderTest {

    /** A card whose replies deliberately differ from Etuilija's reconstructed ones. */
    private class FakeCard(
        private val fci: String = "6F188407A0000003790000A50D5005424F4E55539F38039F1A029000",
        private val gpo: String? = "800600801001020090 00".replace(" ", ""),
        private val records: Map<Pair<Int, Int>, String> = mapOf(
            (2 to 1) to "700EDF6609600407123456789012DF7201059000",
            (2 to 2) to "7005DF73020102" + "9000",
        ),
    ) {
        val commands = mutableListOf<String>()

        fun transceive(apdu: ByteArray): ByteArray {
            val hex = apdu.toHex()
            commands += hex
            return when {
                hex.startsWith("00A4040007A0000003790000") -> fci
                hex.startsWith("00A40400") -> "6A82"
                hex.startsWith("80A8") -> gpo ?: "6D00"
                hex.startsWith("00B2") -> {
                    val record = apdu[2].toInt() and 0xFF
                    val sfi = (apdu[3].toInt() and 0xFF) ushr 3
                    records[sfi to record] ?: "6A83"
                }
                else -> "6D00"
            }.hexToBytes()
        }
    }

    @Test
    fun readsSelectProcessingOptionsAndEveryRecordOfTheBonusApplication() {
        val card = FakeCard()
        val capture = SBonusCardReader.read(card::transceive)!!
        assertEquals(setOf("SELECT", "GPO", "R2.1", "R2.2"), capture.keys)
        assertEquals("600407123456789012", SBonusCardReader.cardNumber(capture))
        // The PDOL asked for the terminal country code: Finland is sent.
        assertTrue(card.commands.contains("80A80000048302024600"))
        // Only the bonus application is selected, never a payment application.
        assertEquals(listOf("00A4040007A000000379000000"), card.commands.filter { it.startsWith("00A4") })
    }

    @Test
    fun emulationReplaysTheCardByteForByte() {
        val card = FakeCard()
        val capture = SBonusCardReader.read(card::transceive)!!
        val processor = ApduCommandProcessor({ capture }) { if (it == CardProvider.S_BONUS) "600407123456789012" else "" }
        fun terminal(hex: String) = processor.process(hex.hexToBytes()).toHex()

        for (command in listOf("00A4040007A0000003790000", "80A8000004830202460 0".replace(" ", ""),
            "00B2011400", "00B2021400", "00B2031400", "00B2010C00")) {
            assertEquals(command, card.transceive(command.hexToBytes()).toHex(), terminal(command))
        }
        assertTrue(processor.sBonusRead)
    }

    @Test
    fun cardThatRefusesProcessingOptionsIsEmulatedRefusingThemToo() {
        val capture = SBonusCardReader.read(FakeCard(gpo = null)::transceive)!!
        assertNull(capture["GPO"])
        val processor = ApduCommandProcessor({ capture }) { "600407123456789012" }
        processor.process("00A4040007A0000003790000".hexToBytes())
        assertEquals("6A81", processor.process("80A80000028300".hexToBytes()).toHex())
    }

    @Test
    fun captureDoesNotChangeTheDirectoryOrPlussa() {
        val capture = SBonusCardReader.read(FakeCard()::transceive)!!
        val cards = mapOf(CardProvider.S_BONUS to "600407123456789012", CardProvider.K_PLUSSA to "7032401234567890")
        val processor = ApduCommandProcessor({ capture }) { cards[it].orEmpty() }
        fun terminal(hex: String) = processor.process(hex.hexToBytes()).toHex()
        assertEquals(ApduProtocol.PPSE_RESPONSE_HEX, terminal("00A404000E325041592E5359532E4444463031"))
        assertEquals(ApduProtocol.buildPlussaPseResponse("7032401234567890").toHex(),
            terminal("00A404000E315041592E5359532E4444463031"))
        assertEquals(ApduProtocol.S_BONUS_DIRECTORY_RECORD_HEX, terminal("00B2010C00"))
    }

    @Test
    fun otherCardsAndEmptyCardsAreRejected() {
        assertNull(SBonusCardReader.read { "6A82".hexToBytes() })
        assertNull(SBonusCardReader.read(FakeCard(records = emptyMap())::transceive))
    }

    @Test
    fun wrongLengthAndMoreDataStatusWordsAreFollowedUp() {
        var first = true
        val capture = SBonusCardReader.read { apdu ->
            val hex = apdu.toHex()
            when {
                hex.startsWith("00A4") && first -> { first = false; "6C1A" }
                hex == "00A4040007A00000037900001A" -> "6F188407A0000003790000A50D5005424F4E55539F38039F1A029000"
                hex.startsWith("00B20114") -> "6110"
                hex == "00C0000010" -> "700EDF6609600407123456789012DF7201059000"
                else -> "6A83"
            }.hexToBytes()
        }!!
        assertEquals("600407123456789012", SBonusCardReader.cardNumber(capture))
    }

    @Test
    fun captureSurvivesStorageAndGarbageIsIgnored() {
        val capture = SBonusCardReader.read(FakeCard()::transceive)!!
        assertEquals(capture, SBonusCardReader.decode(SBonusCardReader.encode(capture)))
        assertEquals(emptyMap<String, String>(), SBonusCardReader.decode(null))
        assertEquals(emptyMap<String, String>(), SBonusCardReader.decode("R1.1=zz;nonsense;=;X=9"))
        assertNull(SBonusCardReader.cardNumber(mapOf("R1.1" to "7003DF66" + "9000")))
        assertNull(Tlv.find("70FF".hexToBytes(), "DF66"))
    }
}
