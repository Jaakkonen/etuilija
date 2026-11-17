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
        val record = ApduProtocol.buildSfi2CardRecord(card)

        // Must start with 70 0C DF 66 09
        val hex = ByteArrayExt.run { record.toHex() }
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

        val hex = ByteArrayExt.run { record.toHex() }
        assertTrue(hex.startsWith("7017DF7414"))
        assertTrue(hex.endsWith("9000"))
    }
}
