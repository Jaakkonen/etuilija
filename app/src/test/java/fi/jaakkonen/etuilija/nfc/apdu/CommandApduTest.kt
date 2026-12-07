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
        assertTrue(parse("00A40000023F00").isSelectFile())
        assertTrue(parse("00B2010C00").isReadRecord())
        assertTrue(parse("80A80000028300").isGetProcessingOptions())
        assertTrue(parse("0084000008").isGetChallenge())
        assertFalse(parse("00A4040C07A000000379000000").isSelectByName())
    }

    @Test
    fun selectCarriesTheNameWithOrWithoutLe() {
        assertEquals("A0000003790000", parse("00A4040007A000000379000000").data.toHex())
        assertEquals("A00000070901", parse("00A4040006A0000007090100").data.toHex())
        assertEquals(PaymentDirectory.PSE, parse("00A404000E315041592E5359532E4444463031").data.toHex())
        assertEquals(PaymentDirectory.PPSE, parse("00A404000E325041592E5359532E444446303100").data.toHex())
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
        assertEquals("80A80000048302024600", CommandApdu.getProcessingOptions("0246".hexToBytes()).toBytes().toHex())
        assertEquals("80A8000002830000", CommandApdu.getProcessingOptions(ByteArray(0)).toBytes().toHex())
        assertEquals("00C0000010", CommandApdu.getResponse(0x10).toBytes().toHex())
        assertEquals("00B2010C1A", CommandApdu.readRecord(1, 1).withLe(0x1A).toBytes().toHex())
    }

    @Test
    fun channelFollowsUpWrongLengthAndMoreData() {
        val sent = mutableListOf<String>()
        val card = CardChannel { apdu ->
            when (apdu.toHex().also { sent += it }) {
                "00B2010C00" -> "6C05"
                "00B2010C05" -> "01020304059000"
                "00B2020C00" -> "6103"
                "00C0000003" -> "0102039000"
                else -> "6A83"
            }.hexToBytes()
        }
        assertEquals("01020304059000", card.exchange(CommandApdu.readRecord(1, 1))?.toHex())
        assertEquals("0102039000", card.exchange(CommandApdu.readRecord(1, 2))?.toHex())
        assertNull(card.exchange(CommandApdu.readRecord(1, 3)))
        assertEquals(listOf("00B2010C00", "00B2010C05", "00B2020C00", "00C0000003", "00B2030C00"), sent)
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
    fun dolIsFilledByTagAndZeroPadded() {
        val dol = "9F1A025F2A029F3704".hexToBytes()
        val values = mapOf("9F1A" to "0246".hexToBytes(), "5F2A" to "0978".hexToBytes())
        assertEquals("0246" + "0978" + "00000000", Tlv.fillDol(dol, values).toHex())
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
