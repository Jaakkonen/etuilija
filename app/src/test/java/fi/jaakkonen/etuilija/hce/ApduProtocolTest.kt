package fi.jaakkonen.etuilija.hce

import org.junit.Assert.*
import org.junit.Test

class ApduProtocolTest {

    @Test
    fun testSelectAidDetection() {
        val sBonusSelect = ApduProtocol.hexToBytes("00A4040007A000000379000000")
        assertTrue(ApduProtocol.isSelectAidCommand(sBonusSelect))

        val aid = ApduProtocol.extractAidHex(sBonusSelect)
        assertEquals(ApduProtocol.AID_S_BONUS, aid)
    }

    @Test
    fun testPlussaAidDetection() {
        val plussaSelect = ApduProtocol.hexToBytes("00A4040007A000000709010000")
        assertTrue(ApduProtocol.isSelectAidCommand(plussaSelect))

        val aid = ApduProtocol.extractAidHex(plussaSelect)
        assertEquals(ApduProtocol.AID_K_PLUSSA_FULL, aid)
    }

    @Test
    fun testPpseDetection() {
        val ppseSelect = ApduProtocol.hexToBytes("00A404000E325041592E5359532E444446303100")
        assertTrue(ApduProtocol.isSelectAidCommand(ppseSelect))

        val aid = ApduProtocol.extractAidHex(ppseSelect)
        assertEquals(ApduProtocol.AID_PPSE, aid)
    }

    @Test
    fun testReadRecordDetection() {
        val readSfi1 = ApduProtocol.hexToBytes("00B2010C00")
        assertTrue(ApduProtocol.isReadRecordCommand(readSfi1))

        val readSfi2 = ApduProtocol.hexToBytes("00B2011400")
        assertTrue(ApduProtocol.isReadRecordCommand(readSfi2))
    }

    @Test
    fun testBuildSfi2CardRecord() {
        val card = "6004071234567890"
        val record = ApduProtocol.buildSBonusCardRecord(card)

        // Must start with 70 0C DF 66 09
        val hex = record.toHex()
        assertTrue(hex.startsWith("700CDF6609"))
        // Must end with 9000
        assertTrue(hex.endsWith("9000"))
        // BCD encoding check
        assertTrue(hex.contains("6004071234567890"))
    }

    @Test
    fun testBuildRawPlussaResponse() {
        val card = "6006123456789012"
        val record = ApduProtocol.buildRawPlussaResponse(card)

        val hex = record.toHex()
        assertTrue(hex.startsWith("7017DF7414"))
        assertTrue(hex.endsWith("9000"))
    }

    @Test
    fun plussaResponseMatchesDeclaredTlvLengths() {
        val record = ApduProtocol.buildRawPlussaResponse("6006123456789012")
        // 70 <len> DF74 <len> <value> 90 00
        assertEquals(0x70, record[0].toInt() and 0xFF)
        val outerLength = record[1].toInt() and 0xFF
        val innerLength = record[4].toInt() and 0xFF
        assertEquals(record.size - 2 - 2, outerLength)
        assertEquals(outerLength - 3, innerLength)
        assertEquals("6006123456789012", record.copyOfRange(6, 14).toHex())
    }

    @Test
    fun plussaResponseHandlesOddAndOverlongInput() {
        val expectedSize = ApduProtocol.buildRawPlussaResponse("6006123456789012").size
        assertEquals(expectedSize, ApduProtocol.buildRawPlussaResponse("60061234567890123").size)
        assertEquals(expectedSize, ApduProtocol.buildRawPlussaResponse("600").size)
        assertEquals(expectedSize, ApduProtocol.buildRawPlussaResponse("").size)
    }

    @Test
    fun sBonusRecordPadsWithF() {
        val hex = ApduProtocol.buildSBonusCardRecord("6004071234").toHex()
        assertEquals("700CDF6609" + "6004071234FFFFFFFF" + "9000", hex)
    }

    @Test
    fun extractAidRejectsTruncatedCommands() {
        assertEquals("", ApduProtocol.extractAidHex(ApduProtocol.hexToBytes("00A40400")))
        assertEquals("", ApduProtocol.extractAidHex(ApduProtocol.hexToBytes("00A4040007A000")))
        assertEquals("", ApduProtocol.extractAidHex(ApduProtocol.hexToBytes("00A4040000")))
    }

    @Test(expected = IllegalArgumentException::class)
    fun hexToBytesRejectsOddLength() {
        ApduProtocol.hexToBytes("ABC")
    }

    @Test(expected = IllegalArgumentException::class)
    fun hexToBytesRejectsNonHex() {
        ApduProtocol.hexToBytes("ZZ")
    }

    @Test
    fun plussaPseResponseHasConsistentTlvLengthsForShortNumbers() {
        // 11 digits -> 6 BCD bytes, left-padded with a zero nibble.
        val hex = ApduProtocol.buildPlussaPseResponse("60061234567").toHex()
        assertEquals(
            "6F35840E315041592E5359532E4444463031A5238801015F2D0266699F110101" +
                "BF0C14DF02020246DF4703800101DF4A06060061234567" + "9000",
            hex,
        )
    }
}
