package com.motionplay.alpha

internal class ReadyCountdown {
    var remaining = 3_000L
        private set
    var waiting = true
        private set
    private var missing = 0L

    fun reset() {
        remaining = 3_000
        waiting = true
        missing = 0
    }

    fun update(delta: Long, ready: Boolean) {
        if (ready) {
            if (!waiting && missing == 0L) remaining = (remaining - delta).coerceAtLeast(0)
            waiting = false
            missing = 0
        } else if (!waiting) {
            missing += delta
            if (missing >= 450) reset()
        }
    }
}
