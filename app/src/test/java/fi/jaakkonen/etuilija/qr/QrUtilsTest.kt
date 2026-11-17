package fi.jaakkonen.etuilija.qr

import org.junit.Assert.*
import org.junit.Test

class QrUtilsTest {

    @Test
    fun testGenerateAndDecodeQrMatrix() {
        val testPayload = "771234567890123456"
        val bitMatrix = QrUtils.encodeToBitMatrix(testPayload, 300)
        assertNotNull("Generated QR BitMatrix should not be null", bitMatrix)

        val width = bitMatrix!!.width
        val height = bitMatrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                // Black = 0xFF000000, White = 0xFFFFFFFF
                pixels[y * width + x] = if (bitMatrix.get(x, y)) -0x1000000 else -0x1
            }
        }

        val decoded = QrUtils.decodeFromPixels(pixels, width, height)
        assertEquals(testPayload, decoded)
    }

    @Test
    fun testBlankPayloadReturnsNull() {
        val matrix = QrUtils.encodeToBitMatrix("", 300)
        assertNull(matrix)
    }
}
