package fi.jaakkonen.etuilija.nfc.apdu

import net.jqwik.api.ForAll
import net.jqwik.api.Property
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals

class HexPropertyTest {
    @Property
    fun hexRoundTrip(@ForAll bytes: ByteArray) {
        val hex = bytes.toHex()
        assertEquals(bytes.size * 2, hex.length)
        assertArrayEquals(bytes, hex.hexToBytes())
        assertArrayEquals(bytes, hex.lowercase().hexToBytes())
    }
}
