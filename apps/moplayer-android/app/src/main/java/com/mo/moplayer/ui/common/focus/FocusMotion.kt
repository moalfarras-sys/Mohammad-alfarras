package com.mo.moplayer.ui.common.focus

import android.os.SystemClock
import android.view.KeyEvent

/**
 * Remembers the last D-pad direction so a newly focused card can swing in from the side the
 * viewer moved toward, which gives focus a sense of depth instead of a flat jump.
 */
object FocusMotion {
    @Volatile private var lastKey = 0
    @Volatile private var lastAt = 0L

    fun record(event: KeyEvent) {
        if (event.action != KeyEvent.ACTION_DOWN) return
        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                lastKey = event.keyCode
                lastAt = SystemClock.uptimeMillis()
            }
        }
    }

    /** Starting (rotationY, rotationX) for a card gaining focus; zero without a recent D-pad move. */
    fun entryTilt(degrees: Float): Pair<Float, Float> {
        if (SystemClock.uptimeMillis() - lastAt > 600) return 0f to 0f
        return when (lastKey) {
            KeyEvent.KEYCODE_DPAD_RIGHT -> -degrees to 0f
            KeyEvent.KEYCODE_DPAD_LEFT -> degrees to 0f
            KeyEvent.KEYCODE_DPAD_DOWN -> 0f to degrees * 0.6f
            KeyEvent.KEYCODE_DPAD_UP -> 0f to -degrees * 0.6f
            else -> 0f to 0f
        }
    }
}
