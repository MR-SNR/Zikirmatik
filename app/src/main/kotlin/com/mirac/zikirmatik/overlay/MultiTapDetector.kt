package com.mirac.zikirmatik.overlay

/**
 * Detects rapid 2-tap (or 3-tap burst) gestures within [windowMs] while enforcing
 * a [cooldownMs] debounce so a 3rd rapid tap does not launch duplicate intents.
 */
class MultiTapDetector(
    private val windowMs: Long = 420L,
    private val cooldownMs: Long = 600L
) {
    private var lastTapMs: Long = -1L
    private var lastTriggerMs: Long = -1L

    fun onTap(nowMs: Long): Boolean {
        if (lastTriggerMs >= 0L && (nowMs - lastTriggerMs) in 0L until cooldownMs) {
            return false
        }
        return if (lastTapMs >= 0L && (nowMs - lastTapMs) in 0L..windowMs) {
            lastTapMs = -1L
            lastTriggerMs = nowMs
            true
        } else {
            lastTapMs = nowMs
            false
        }
    }
}
