package com.motionplay.alpha

/** Counts events over elapsed time. Each producer owns one instance. */
internal class EventRate {
    private var start = -1L
    private var count = 0
    var fps = 0
        private set

    fun update(now: Long, event: Boolean): Int {
        if (start < 0 || now - start >= 2_000) {
            start = now
            count = 0
            fps = 0
            return fps
        }
        if (event) count++
        val elapsed = now - start
        if (elapsed >= 1_000) {
            fps = ((count * 1_000L + elapsed / 2) / elapsed).toInt()
            start = now
            count = 0
        }
        return fps
    }
}
