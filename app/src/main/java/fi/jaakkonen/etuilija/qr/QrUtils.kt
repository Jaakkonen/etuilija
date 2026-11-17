package fi.jaakkonen.etuilija.qr

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter

object QrUtils {

    /**
     * Pure logic: encodes string into a 2D boolean matrix representing QR code modules.
     * Can be tested without Android platform dependencies / Robolectric.
     */
    fun encodeToBitMatrix(content: String, size: Int = 512): BitMatrix? {
        if (content.isBlank()) return null
        return try {
            val writer = QRCodeWriter()
            writer.encode(content, BarcodeFormat.QR_CODE, size, size)
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Generates a high-contrast QR Code Bitmap for scanning at registers.
     */
    fun generateQrBitmap(content: String, size: Int = 512): Bitmap? {
        val bitMatrix = encodeToBitMatrix(content, size) ?: return null
        return try {
            val width = bitMatrix.width
            val height = bitMatrix.height
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
            for (x in 0 until width) {
                for (y in 0 until height) {
                    bitmap.setPixel(x, y, if (bitMatrix[x, y]) Color.BLACK else Color.WHITE)
                }
            }
            bitmap
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Decodes any QR or barcode from raw RGB pixel array.
     */
    fun decodeFromPixels(pixels: IntArray, width: Int, height: Int): String? {
        return try {
            val source = RGBLuminanceSource(width, height, pixels)
            val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
            val reader = MultiFormatReader()
            val result = reader.decode(binaryBitmap)
            result.text
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Decodes any QR or barcode from a Bitmap image (e.g. from gallery or camera).
     */
    fun decodeBarcodeFromBitmap(bitmap: Bitmap): String? {
        return try {
            val width = bitmap.width
            val height = bitmap.height
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            decodeFromPixels(pixels, width, height)
        } catch (e: Exception) {
            null
        }
    }
}
