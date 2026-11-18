package fi.jaakkonen.etuilija.qr

import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.ReaderException
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.WriterException
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

object QrUtils {

    private val DECODE_HINTS = mapOf(
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.POSSIBLE_FORMATS to listOf(
            BarcodeFormat.QR_CODE, BarcodeFormat.CODE_128, BarcodeFormat.CODE_39,
            BarcodeFormat.EAN_13, BarcodeFormat.EAN_8, BarcodeFormat.ITF,
            BarcodeFormat.UPC_A, BarcodeFormat.DATA_MATRIX, BarcodeFormat.PDF_417,
            BarcodeFormat.AZTEC, BarcodeFormat.CODABAR,
        ),
    )

    /** Fallback for clean, axis-aligned codes (screenshots) where finder-pattern heuristics can fail. */
    private val PURE_HINTS = DECODE_HINTS + (DecodeHintType.PURE_BARCODE to true)

    /**
     * Encodes [content] into a QR module matrix including a quiet zone of [margin] modules.
     * With the default `size = 0` each module is exactly one matrix cell, which lets the UI
     * scale it crisply to any size. Pure JVM; returns null for blank or unencodable input.
     */
    fun encodeToBitMatrix(content: String, size: Int = 0, margin: Int = 4): BitMatrix? {
        if (content.isBlank() || size < 0) return null
        return try {
            QRCodeWriter().encode(
                content, BarcodeFormat.QR_CODE, size, size,
                mapOf(
                    EncodeHintType.MARGIN to margin,
                    EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                ),
            )
        } catch (e: WriterException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    /**
     * Decodes a QR code or 1D/2D barcode from ARGB pixels. Tries a hybrid binarizer, a global
     * histogram binarizer, the inverted image (light-on-dark codes) and finally a pure-barcode pass.
     */
    fun decodeFromPixels(pixels: IntArray, width: Int, height: Int): String? {
        if (width <= 0 || height <= 0 || pixels.size < width * height) return null
        val source: LuminanceSource = try {
            RGBLuminanceSource(width, height, pixels)
        } catch (e: IllegalArgumentException) {
            return null
        }
        val attempts = listOf(source, source.invert()).flatMap { candidate ->
            listOf(DECODE_HINTS to HybridBinarizer(candidate), DECODE_HINTS to GlobalHistogramBinarizer(candidate))
        } + listOf(PURE_HINTS to HybridBinarizer(source), PURE_HINTS to HybridBinarizer(source.invert()))
        val reader = MultiFormatReader()
        for ((hints, binarizer) in attempts) {
            try {
                return reader.decode(BinaryBitmap(binarizer), hints).text
            } catch (e: ReaderException) {
                // try next strategy
            } finally {
                reader.reset()
            }
        }
        return null
    }

    /** Decodes any QR or barcode from a Bitmap image (e.g. from gallery or camera). */
    fun decodeBarcodeFromBitmap(bitmap: Bitmap): String? {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        return decodeFromPixels(pixels, width, height)
    }

    /**
     * Largest power-of-two sample size that keeps the longest image edge at or above
     * [maxDimension] / 2, i.e. the decoded image is at most ~[maxDimension] px on its long edge.
     */
    fun sampleSizeFor(width: Int, height: Int, maxDimension: Int): Int {
        require(maxDimension > 0) { "maxDimension must be positive" }
        var sample = 1
        val longest = maxOf(width, height)
        while (longest / (sample * 2) >= maxDimension) sample *= 2
        return sample
    }
}
