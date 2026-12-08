package fi.jaakkonen.etuilija.nfc.apdu

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandApduTest {

    private fun parse(hex: String) = CommandApdu.parse(hex.hexToBytes())!!

    @Test
    fun recognisesTheCommandsTerminalsSend() {
        assertTrue(parse("00A4040007A000000379000000").isSelectByName())
        assertTrue(parse("00B2010C00").isReadRecord())
        assertFalse(parse("00A4040C07A000000379000000").isSelectByName())
    }

    @Test
    fun selectCarriesTheNameWithOrWithoutLe() {
        assertEquals("A0000003790000", parse("00A4040007A000000379000000").data.toHex())
        assertEquals(PaymentDirectory.PSE, parse("00A404000E315041592E5359532E4444463031").data.toHex())
    }

    @Test
    fun truncatedBodyIsNoData() {
        assertEquals("", parse("00A40400").data.toHex())
        assertEquals("", parse("00A4040007A000").data.toHex())
        assertEquals("", parse("00A4040000").data.toHex())
        assertNull(CommandApdu.parse("00A404".hexToBytes()))
    }

    @Test
    fun readRecordAddressesAFileAndRecord() {
        val command = parse("00B2021400")
        assertEquals(2, command.sfi)
        assertEquals(2, command.record)
        assertEquals("00B2021400", CommandApdu.readRecord(sfi = 2, record = 2).toBytes().toHex())
    }

    @Test
    fun buildsTheCommandsCardReadersSend() {
        assertEquals("00A4040007A000000379000000", CommandApdu.selectByName("A0000003790000").toBytes().toHex())
    }


    @Test
    fun tlvFindsNestedValuesAndNeverThrowsOnGarbage() {
        val fci = "6F1F8407A0000003790000A5145005424F4E55539F38039F1A02BF0C04DF650102".hexToBytes()
        assertEquals("9F1A02", Tlv.find(fci, "9F38")?.toHex())
        assertEquals("02", Tlv.find(fci, "df65")?.toHex())
        assertNull(Tlv.find("70FF".hexToBytes(), "DF66"))
        assertArrayEquals("8401AA".hexToBytes(), Tlv.encode("84", byteArrayOf(0xAA.toByte())))
    }


    @Test
    fun statusWordsAreRecognised() {
        assertTrue(StatusWord.isSuccess("01029000".hexToBytes()))
        assertFalse(StatusWord.isSuccess("6A82".hexToBytes()))
        assertFalse(StatusWord.isSuccess(ByteArray(0)))
        assertEquals("0102", "01029000".hexToBytes().responseData().toHex())
    }

    @Test(expected = IllegalArgumentException::class)
    fun hexRejectsOddLength() {
        "ABC".hexToBytes()
    }

    @Test(expected = IllegalArgumentException::class)
    fun hexRejectsNonHex() {
        "ZZ".hexToBytes()
    }
}
