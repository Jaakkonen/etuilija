package fi.jaakkonen.etuilija.scan

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import fi.jaakkonen.etuilija.qr.QrUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

sealed interface ScanResult {
    data class Decoded(val text: String) : ScanResult
    data object NoBarcode : ScanResult
    data object ImageError : ScanResult
}

fun interface BarcodeImageReader {
    suspend fun read(uri: Uri): ScanResult
}

/** Decodes a (downsampled) image from a content Uri off the main thread and scans it for barcodes. */
class ContentResolverBarcodeReader(
    private val resolver: ContentResolver,
    private val maxDimension: Int = 2048,
) : BarcodeImageReader {

    override suspend fun read(uri: Uri): ScanResult = withContext(Dispatchers.Default) {
        try {
            val bitmap = decodeSampled(uri) ?: return@withContext ScanResult.ImageError
            try {
                QrUtils.decodeBarcodeFromBitmap(bitmap)?.let { ScanResult.Decoded(it) } ?: ScanResult.NoBarcode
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
                    QrUtils.sampleSizeFor(info.size.width, info.size.height, maxDimension)
                )
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = QrUtils.sampleSizeFor(bounds.outWidth, bounds.outHeight, maxDimension)
        }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }
}
