package fi.jaakkonen.etuilija.barcode

import fi.jaakkonen.etuilija.scan.ContentResolverImageScanner

import org.junit.Assert.*
import org.junit.Test

class BarcodeTest {

    @Test
    fun testGenerateAndDecodeQrMatrix() {
        val testPayload = "771234567890123456"
        val bitMatrix = QrEncoder.encode(testPayload, 300)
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

        val decoded = BarcodeDecoder.decode(pixels, width, height)
        assertEquals(testPayload, decoded)
    }

    @Test
    fun testBlankPayloadReturnsNull() {
        val matrix = QrEncoder.encode("", 300)
        assertNull(matrix)
    }

    private fun render(matrix: com.google.zxing.common.BitMatrix, scale: Int, invert: Boolean = false): Triple<IntArray, Int, Int> {
        val w = matrix.width * scale
        val h = matrix.height * scale
        val dark = if (invert) -0x1 else -0x1000000
        val light = if (invert) -0x1000000 else -0x1
        val pixels = IntArray(w * h) { i -> if (matrix[(i % w) / scale, (i / w) / scale]) dark else light }
        return Triple(pixels, w, h)
    }

    @Test
    fun nativeSizeMatrixHasOneCellPerModuleWithQuietZone() {
        val matrix = QrEncoder.encode("771234567890123456")!!
        // Version 1 QR (21 modules) + 2 * 4 quiet zone
        assertEquals(29, matrix.width)
        assertEquals(matrix.width, matrix.height)
        for (i in 0 until matrix.width) {
            assertFalse(matrix[i, 0])
            assertFalse(matrix[0, i])
        }
    }

    @Test
    fun decodesInvertedQrCodes() {
        val matrix = QrEncoder.encode("771234567890123456")!!
        val (pixels, w, h) = render(matrix, scale = 6, invert = true)
        assertEquals("771234567890123456", BarcodeDecoder.decode(pixels, w, h))
    }

    @Test
    fun invalidPixelInputReturnsNull() {
        assertNull(BarcodeDecoder.decode(IntArray(0), 0, 0))
        assertNull(BarcodeDecoder.decode(IntArray(10), 10, 10))
        assertNull(BarcodeDecoder.decode(IntArray(100) { -0x1 }, 10, 10))
    }

    @Test
    fun negativeSizeReturnsNull() {
        assertNull(QrEncoder.encode("123", -1))
    }

    @Test
    fun sampleSizeKeepsImagesWithinBounds() {
        assertEquals(1, ContentResolverImageScanner.sampleSizeFor(1000, 800, 2048))
        assertEquals(1, ContentResolverImageScanner.sampleSizeFor(4095, 100, 2048))
        assertEquals(2, ContentResolverImageScanner.sampleSizeFor(4096, 3072, 2048))
        assertEquals(4, ContentResolverImageScanner.sampleSizeFor(3000, 12000, 2048))
    }

    @net.jqwik.api.Property(tries = 500)
    fun qrRoundTripForArbitraryCardNumbers(
        @net.jqwik.api.ForAll @net.jqwik.api.constraints.NumericChars
        @net.jqwik.api.constraints.StringLength(min = 1, max = 40) payload: String,
    ) {
        val matrix = QrEncoder.encode(payload)!!
        val (pixels, w, h) = render(matrix, scale = 4)
        assertEquals(payload, BarcodeDecoder.decode(pixels, w, h))
    }

    @net.jqwik.api.Property(tries = 300)
    fun sampleSizeIsPowerOfTwoAndBounded(
        @net.jqwik.api.ForAll @net.jqwik.api.constraints.IntRange(min = 1, max = 20000) w: Int,
        @net.jqwik.api.ForAll @net.jqwik.api.constraints.IntRange(min = 1, max = 20000) h: Int,
        @net.jqwik.api.ForAll @net.jqwik.api.constraints.IntRange(min = 64, max = 4096) max: Int,
    ) {
        val sample = ContentResolverImageScanner.sampleSizeFor(w, h, max)
        assertEquals(0, sample and (sample - 1))
        assertTrue(maxOf(w, h) / sample < max * 2)
    }
}
