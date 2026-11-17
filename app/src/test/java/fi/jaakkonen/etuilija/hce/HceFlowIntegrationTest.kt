package fi.jaakkonen.etuilija.hce

import org.junit.Assert.*
import org.junit.Test

class HceFlowIntegrationTest {

    @Test
    fun testCompleteSBonusTerminalFlow() {
        // Step 1: Terminal probes PPSE (2PAY.SYS.DDF01)
        val ppseCommand = ApduProtocol.hexToBytes("00A404000E325041592E5359532E444446303100")
        assertTrue(ApduProtocol.isSelectAidCommand(ppseCommand))
        val ppseAid = ApduProtocol.extractAidHex(ppseCommand)
        assertEquals(ApduProtocol.AID_PPSE, ppseAid)

        // Step 2: Terminal selects S-Bonus Application (A0000003790000)
        val sBonusSelectCommand = ApduProtocol.hexToBytes("00A4040007A000000379000000")
        assertTrue(ApduProtocol.isSelectAidCommand(sBonusSelectCommand))
        val sBonusAid = ApduProtocol.extractAidHex(sBonusSelectCommand)
        assertEquals(ApduProtocol.AID_S_BONUS, sBonusAid)

        // Step 3: Terminal issues READ RECORD for SFI 1 (metadata)
        val sfi1Cmd = ApduProtocol.hexToBytes("00B2010C00")
        assertTrue(ApduProtocol.isReadRecordCommand(sfi1Cmd))
        val sfi1Response = ApduProtocol.hexToBytes(ApduProtocol.SFI1_RESPONSE_HEX)
        assertTrue(sfi1Response.size > 2)

        // Step 4: Terminal issues READ RECORD for SFI 2 (Card Number)
        val sfi2Cmd = ApduProtocol.hexToBytes("00B2011400")
        assertTrue(ApduProtocol.isReadRecordCommand(sfi2Cmd))
        val sfi2Response = ApduProtocol.buildSfi2CardRecord("600407123456789012")
        val sfi2Hex = ByteArrayExt.run { sfi2Response.toHex() }
        assertTrue(sfi2Hex.startsWith("700CDF6609"))
        assertTrue(sfi2Hex.endsWith("9000"))
    }

    @Test
    fun testCompleteKPlussaTerminalFlow() {
        // Step 1: Terminal selects K-Plussa Application (A00000070901)
        val plussaSelectCommand = ApduProtocol.hexToBytes("00A4040007A000000709010000")
        assertTrue(ApduProtocol.isSelectAidCommand(plussaSelectCommand))
        val plussaAid = ApduProtocol.extractAidHex(plussaSelectCommand)
        assertTrue(plussaAid.startsWith(ApduProtocol.AID_K_PLUSSA_SHORT))

        // Step 2: Terminal queries loyalty payload
        val plussaResponse = ApduProtocol.buildRawPlussaResponse("6006123456789012")
        val plussaHex = ByteArrayExt.run { plussaResponse.toHex() }
        assertTrue(plussaHex.startsWith("7017DF7414"))
        assertTrue(plussaHex.endsWith("9000"))
    }
}
