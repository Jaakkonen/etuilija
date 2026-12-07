package fi.jaakkonen.etuilija.hce

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import android.widget.Toast
import androidx.annotation.StringRes
import fi.jaakkonen.etuilija.R
import fi.jaakkonen.etuilija.card.CardProvider

/**
 * Tells the user which card a checkout terminal just read: a short buzz, plus a message in the app
 * when it is on screen or a system toast when it is not.
 */
class TerminalReadFeedback(private val context: Context) {

    private val handler = Handler(Looper.getMainLooper())
    private var lastProvider: CardProvider? = null
    private var lastAt = 0L

    /** Safe to call while answering an APDU: the work is posted so the reply is not held up. */
    fun onTerminalRead(provider: CardProvider) {
        // A terminal may restart the conversation several times during one tap.
        val now = SystemClock.elapsedRealtime()
        if (provider == lastProvider && now - lastAt < REPEAT_WINDOW_MS) return
        lastProvider = provider
        lastAt = now
        handler.post {
            try {
                vibrate()
                if (!TerminalReadEvents.publish(provider)) {
                    provider.terminalReadMessage?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Card read feedback failed", e)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrate() {
        val vibrator = if (Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator?.hasVibrator() != true) return
        when {
            // "Hardware feedback" is what the system's own NFC buzz uses, and it is one of the few
            // usages Android lets an app without a visible screen play.
            Build.VERSION.SDK_INT >= 33 -> vibrator.vibrate(
                VibrationEffect.createWaveform(PATTERN, -1),
                VibrationAttributes.createForUsage(VibrationAttributes.USAGE_HARDWARE_FEEDBACK),
            )
            Build.VERSION.SDK_INT >= 26 -> vibrator.vibrate(
                VibrationEffect.createWaveform(PATTERN, -1),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT).build(),
            )
            else -> vibrator.vibrate(PATTERN, -1)
        }
    }

    private companion object {
        const val TAG = "EtuilijaTerminalRead"
        const val REPEAT_WINDOW_MS = 4_000L

        /** Two short pulses: wait, buzz, pause, buzz (milliseconds). */
        val PATTERN = longArrayOf(0, 35, 70, 35)
    }
}

/** What to tell the user when a terminal has read this card; null for cards not read over NFC. */
@get:StringRes
val CardProvider.terminalReadMessage: Int?
    get() = when (this) {
        CardProvider.S_BONUS -> R.string.msg_s_bonus_read
        CardProvider.K_PLUSSA -> R.string.msg_k_plussa_read
        CardProvider.LIDL_PLUS -> null
    }
