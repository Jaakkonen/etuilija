package fi.jaakkonen.etuilija.hce

import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.nfc.apdu.PaymentDirectory
import fi.jaakkonen.etuilija.nfc.apdu.hexToBytes
import fi.jaakkonen.etuilija.nfc.apdu.toHex
import net.jqwik.api.ForAll
import net.jqwik.api.Property
import net.jqwik.api.constraints.NumericChars
import net.jqwik.api.constraints.StringLength
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.math.BigInteger

/**
 * Plays the K-Group terminal against the HCE command emulator and checks the result against
 * the algorithm of the official Plussa-mobiilikortti app (1.4.4), which is known to work at the till.
 */
class PlussaTerminalFlowTest {

    /** The only command a K-Group terminal sends for Plussa, with and without the Le byte. */
    private val selectPse = listOf(
        "00A404000E315041592E5359532E444446303100",
        "00A404000E315041592E5359532E4444463031",
    )

    private fun tap(cardNumber: String, command: String = selectPse[0]): ByteArray =
        LoyaltyCardEmulator(cardNumber = { if (it == CardProvider.K_PLUSSA) cardNumber else "" })
            .process(command.hexToBytes())

    /**
     * What the official app answers: its PseWithLoyaltyCard builder, kept structurally identical
     * (fixed fragments, nested from the inside out, number decoded with BigInteger).
     */
    private fun officialResponse(cardNumber: String): ByteArray {
        fun len(b: ByteArray) = byteArrayOf(b.size.toByte())
        val number = BigInteger(cardNumber, 16).toByteArray()
        val loyalty = "DF02020246".hexToBytes() + "DF4703800101".hexToBytes() +
            ("DF4A".hexToBytes() + len(number) + number)
        val proprietary = "880101".hexToBytes() + "5F2D026669".hexToBytes() + "9F110101".hexToBytes() +
            ("BF0C".hexToBytes() + len(loyalty) + loyalty)
        val fci = "840E315041592E5359532E4444463031".hexToBytes() +
            ("A5".hexToBytes() + len(proprietary) + proprietary)
        return "6F".hexToBytes() + len(fci) + fci + "9000".hexToBytes()
    }

    /** Minimal BER-TLV walk, as a terminal would do it: returns the value of [path]'s last tag. */
    private fun find(data: ByteArray, vararg path: String): ByteArray {
        var scope = data
        for (wanted in path) {
            var i = 0
            var found: ByteArray? = null
            while (i < scope.size && found == null) {
                val tagLen = if ((scope[i].toInt() and 0x1F) == 0x1F) 2 else 1
                val tag = scope.copyOfRange(i, i + tagLen).toHex()
                val len = scope[i + tagLen].toInt() and 0xFF
                val start = i + tagLen + 1
                assertTrue("TLV $tag overruns its container", start + len <= scope.size)
                if (tag == wanted) found = scope.copyOfRange(start, start + len)
                i = start + len
            }
            scope = found ?: throw AssertionError("Tag $wanted not found")
        }
        return scope
    }

    @Test
    fun terminalReadsTheMobileCardNumberFromThePseDirectory() {
        for (command in selectPse) {
            val response = tap("7032401234567890", command)
            assertEquals("9000", response.takeLast(2).toByteArray().toHex())
            val body = response.copyOf(response.size - 2)
            // The whole body is exactly one 6F template.
            assertEquals(body.size - 2, body[1].toInt())
            assertEquals("1PAY.SYS.DDF01", String(find(body, "6F", "84"), Charsets.US_ASCII))
            assertEquals("7032401234567890", find(body, "6F", "A5", "BF0C", "DF4A").toHex())
        }
    }

    @Test
    fun answerIsByteForByteTheOfficialAppsAnswer() {
        for (number in listOf("7032401234567890", "7032409001234567", "6006123456789012")) {
            assertEquals(officialResponse(number).toHex(), tap(number).toHex())
        }
    }

    @Property(tries = 1000)
    fun anyMobileCardNumberMatchesTheOfficialApp(
        @ForAll @NumericChars @StringLength(10) tail: String,
    ) {
        val number = "703240$tail"
        assertEquals(officialResponse(number).toHex(), tap(number).toHex())
    }

    @Property(tries = 1000)
    fun anyPhysicalCardNumberMatchesTheOfficialApp(
        @ForAll @NumericChars @StringLength(14) tail: String,
    ) {
        val number = "60$tail"
        assertEquals(officialResponse(number).toHex(), tap(number).toHex())
    }

    @Test
    fun numberTypedWithSpacesIsSentWithoutThem() {
        assertEquals(officialResponse("7032401234567890").toHex(), tap("703240 1234567 89 0").toHex())
    }

    @Test
    fun tapWithoutAPlussaCardIsDeclinedLikeTheOfficialApp() {
        assertEquals("6A82", tap("").toHex())
    }

    @Test
    fun aSecondTapInTheSameSessionStillAnswers() {
        val emulator = LoyaltyCardEmulator(cardNumber = { "7032401234567890" })
        val first = emulator.process(selectPse[0].hexToBytes()).toHex()
        emulator.endSession()
        assertEquals(first, emulator.process(selectPse[0].hexToBytes()).toHex())
    }

    /** Android only routes a terminal's SELECT to the service if its AID is declared here. */
    @Test
    fun pseAidIsRegisteredForCardEmulationInTheOtherCategory() {
        val xml = File("src/main/res/xml/apduservice.xml").readText()
        assertTrue(xml.contains("""android:name="${PaymentDirectory.PSE}""""))
        assertTrue(xml.contains("""android:category="other""""))
        assertTrue(xml.contains("""android:requireDeviceUnlock="false""""))
    }
}
