package fi.jaakkonen.etuilija.barcode

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

object QrEncoder {
    /**
     * Encodes [content] into a QR module matrix including a quiet zone of [margin] modules.
     * With the default `size = 0` each module is exactly one matrix cell, which lets the UI
     * scale it crisply to any size. Pure JVM; returns null for blank or unencodable input.
     */
    fun encode(content: String, size: Int = 0, margin: Int = 4): BitMatrix? {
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
}
