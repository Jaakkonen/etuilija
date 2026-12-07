package fi.jaakkonen.etuilija.scan

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import fi.jaakkonen.etuilija.barcode.BarcodeDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

sealed interface ScanResult {
    /** Content of a barcode or QR code. */
    data class Decoded(val text: String) : ScanResult
    /** No barcode, but OCR found this text in the image. */
    data class TextRecognized(val text: String) : ScanResult
    /** No barcode, and the OCR model is still being downloaded by Play services. */
    data object OcrDownloading : ScanResult
    data object NoBarcode : ScanResult
    data object ImageError : ScanResult
}

/** Reads a card number source from an image: a barcode, or failing that the text in it. */
fun interface ImageScanner {
    suspend fun read(uri: Uri): ScanResult

    /** Called when the user starts picking an image, so slow setup can begin early. */
    fun prepare() {}
}

/**
 * Decodes a (downsampled) image from a content Uri off the main thread and scans it for barcodes,
 * falling back to [textReader] (OCR) for images that show the number only as text.
 */
class ContentResolverImageScanner(
    private val resolver: ContentResolver,
    private val textReader: BitmapTextReader? = null,
    private val maxDimension: Int = 2048,
) : ImageScanner {

    override fun prepare() {
        textReader?.prepare()
    }

    override suspend fun read(uri: Uri): ScanResult = withContext(Dispatchers.Default) {
        try {
            val bitmap = decodeSampled(uri) ?: return@withContext ScanResult.ImageError
            try {
                BarcodeDecoder.decode(bitmap)?.let { ScanResult.Decoded(it) }
                    ?: when (val ocr = textReader?.read(bitmap)) {
                        is OcrResult.Text -> ScanResult.TextRecognized(ocr.text)
                        OcrResult.Downloading -> ScanResult.OcrDownloading
                        OcrResult.Unavailable, null -> ScanResult.NoBarcode
                    }
            } finally {
                bitmap.recycle()
            }
        } catch (e: IOException) {
            ScanResult.ImageError
        } catch (e: SecurityException) {
            ScanResult.ImageError
        } catch (e: IllegalArgumentException) {
            ScanResult.ImageError
        } catch (e: OutOfMemoryError) {
            ScanResult.ImageError
        }
    }

    private fun decodeSampled(uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(resolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSampleSize(
                    sampleSizeFor(info.size.width, info.size.height, maxDimension)
                )
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, maxDimension)
        }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }

    companion object {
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
}
