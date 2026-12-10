package com.motionplay.alpha

/** Estimates gaps in delivered frames from sensor timestamps and a recent short frame period. */
internal class CameraCadence {
    private var previous = 0L
    private var period = 0L
    private var frames = 0
    private var gaps = 0

    fun observe(timestampNs: Long): Int {
        val elapsed = timestampNs - previous
        previous = timestampNs
        if (elapsed !in 10_000_000..250_000_000) {
            period = 0
            frames = 0
            return gaps
        }
        if (period == 0L) period = elapsed
        if (frames >= 4 && elapsed * 2 > period * 3) {
            gaps += ((elapsed + period / 2) / period - 1).toInt()
        }
        if (elapsed < period || frames % 60 == 0) period = elapsed
        frames++
        return gaps
    }
}
