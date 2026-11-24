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

sealed interface OcrResult {
    data class Text(val text: String) : OcrResult
    /** The model is not on the device yet; a download has been requested. */
    data object Downloading : OcrResult
    /** No OCR on this device (no Play services) or recognition failed. */
    data object Unavailable : OcrResult
}

fun interface BitmapTextReader {
    suspend fun read(bitmap: Bitmap): OcrResult

    /** Starts any slow setup (e.g. a model download) ahead of [read]. */
    fun prepare() {}
}

/**
 * OCR through ML Kit's Play-services ("unbundled") text recognizer. Recognition runs on the
 * device; the model is downloaded once by Play services. On devices without Play services every
 * call reports [OcrResult.Unavailable] and nothing from ML Kit is initialised.
 */
class MlKitTextReader(context: Context) : BitmapTextReader {
    private val appContext = context.applicationContext

    private val hasPlayServices: Boolean by lazy {
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(appContext) == ConnectionResult.SUCCESS
    }

    private val recognizer: TextRecognizer by lazy {
        // MlKitInitProvider is removed from the manifest, so initialise on first use instead.
        MlKitContext.initializeIfNeeded(appContext)
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    override fun prepare() {
        if (!hasPlayServices) return
        runCatching {
            val request = ModuleInstallRequest.newBuilder().addApi(recognizer).build()
            // A no-op when the model is already installed.
            ModuleInstall.getClient(appContext).installModules(request)
        }
    }

    override suspend fun read(bitmap: Bitmap): OcrResult {
        if (!hasPlayServices) return OcrResult.Unavailable
        return try {
            val text = recognizer.process(InputImage.fromBitmap(bitmap, 0)).await()
            OcrResult.Text(text.textBlocks.flatMap { it.lines }.joinToString("\n") { it.text })
        } catch (e: MlKitException) {
            if (e.errorCode == MlKitException.UNAVAILABLE) {
                prepare()
                OcrResult.Downloading
            } else {
                OcrResult.Unavailable
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            OcrResult.Unavailable
        }
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
    addOnCanceledListener { cont.cancel() }
}
