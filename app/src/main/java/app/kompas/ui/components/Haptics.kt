package app.kompas.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

internal fun View.kompasTick() {
    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
}

internal fun View.kompasConfirm() {
    val feedback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        HapticFeedbackConstants.CONFIRM
    } else {
        HapticFeedbackConstants.CONTEXT_CLICK
    }
    performHapticFeedback(feedback)
}
