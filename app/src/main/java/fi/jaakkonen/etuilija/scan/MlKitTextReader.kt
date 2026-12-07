package fi.jaakkonen.etuilija.scan

import android.content.Context
import android.graphics.Bitmap
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.MlKitException
import com.google.mlkit.common.sdkinternal.MlKitContext
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * OCR through ML Kit's Play-services ("unbundled") text recognizer. Recognition runs on the
 * device; the model is downloaded once by Play services. On devices without Play services every
 * call reports [ScanResult.NoBarcode] and nothing from ML Kit is initialised.
 */
class MlKitTextReader(context: Context) {
    private val appContext = context.applicationContext

    private val hasPlayServices: Boolean by lazy {
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(appContext) == ConnectionResult.SUCCESS
    }

    private val recognizer: TextRecognizer by lazy {
        // MlKitInitProvider is removed from the manifest, so initialise on first use instead.
        MlKitContext.initializeIfNeeded(appContext)
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    /** Starts the model download ahead of [read]; a no-op when it is installed. */
    fun prepare() {
        if (!hasPlayServices) return
        runCatching {
            val request = ModuleInstallRequest.newBuilder().addApi(recognizer).build()
            ModuleInstall.getClient(appContext).installModules(request)
        }
    }

    /** The text in [bitmap], or why there is none. */
    suspend fun read(bitmap: Bitmap): ScanResult {
        if (!hasPlayServices) return ScanResult.NoBarcode
        return try {
            val text = recognizer.process(InputImage.fromBitmap(bitmap, 0)).await()
            ScanResult.TextRecognized(text.textBlocks.flatMap { it.lines }.joinToString("\n") { it.text })
        } catch (e: MlKitException) {
            if (e.errorCode == MlKitException.UNAVAILABLE) {
                prepare()
                ScanResult.OcrDownloading
            } else {
                ScanResult.NoBarcode
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ScanResult.NoBarcode
        }
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
    addOnCanceledListener { cont.cancel() }
}
