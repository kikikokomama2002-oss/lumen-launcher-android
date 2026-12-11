package com.lumen.launcher.util

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

enum class LumenHaptic {
    TAP,
    PICKUP,
    TICK,
    CONFIRM
}

object HapticController {
    @Volatile
    var isEnabled: Boolean = true

    fun perform(view: View?, type: LumenHaptic) {
        if (!isEnabled || view == null) return
        val constant = when (type) {
            LumenHaptic.TAP -> HapticFeedbackConstants.VIRTUAL_KEY
            LumenHaptic.PICKUP -> HapticFeedbackConstants.LONG_PRESS
            LumenHaptic.TICK -> HapticFeedbackConstants.CLOCK_TICK
            LumenHaptic.CONFIRM -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                HapticFeedbackConstants.CONTEXT_CLICK
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            }
        }
        view.performHapticFeedback(constant)
    }
}
