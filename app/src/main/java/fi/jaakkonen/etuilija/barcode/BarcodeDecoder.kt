package fi.jaakkonen.etuilija.barcode

import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer

/** Finds a QR code or 1D/2D barcode in an image, e.g. a photo of a card or a chain app screenshot. */
object BarcodeDecoder {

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
     * Decodes ARGB pixels. Tries a hybrid binarizer, a global histogram binarizer, the inverted
     * image (light-on-dark codes) and finally a pure-barcode pass. Pure JVM.
     */
    fun decode(pixels: IntArray, width: Int, height: Int): String? {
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

    fun decode(bitmap: Bitmap): String? {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        return decode(pixels, width, height)
    }
}
