package fi.jaakkonen.etuilija.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/** Semantic haptic feedback using platform constants (CONFIRM / REJECT exist from API 30). */
class Haptics(private val view: View) {
    fun confirm() = perform(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY)
    fun reject() = perform(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)
    fun tick() = perform(HapticFeedbackConstants.CLOCK_TICK)
    fun pickUp() = perform(HapticFeedbackConstants.LONG_PRESS)
    fun click() = perform(HapticFeedbackConstants.VIRTUAL_KEY)

    private fun perform(constant: Int) {
        view.performHapticFeedback(constant)
    }
}

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    return remember(view) { Haptics(view) }
}
