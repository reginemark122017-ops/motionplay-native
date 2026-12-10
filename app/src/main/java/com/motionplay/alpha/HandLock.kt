package com.motionplay.alpha

import kotlin.math.abs
import kotlin.math.hypot

internal data class Shoulders(val x: Float, val y: Float, val span: Float) {
    companion object {
        fun from(left: Hand, right: Hand, aspect: Float): Shoulders? {
            val span = hypot(left.x - right.x, (left.y - right.y) / aspect)
            if (!span.isFinite() || span < .04f) return null
            return Shoulders((left.x + right.x) / 2, (left.y + right.y) / 2, span)
        }
    }
}

internal data class HandLock(val side: Int, val shoulders: Shoulders) {
    fun accepts(candidate: Shoulders?): Boolean {
        if (candidate == null) return false
        val scale = candidate.span / shoulders.span
        return scale in .65f..1.45f &&
            abs(candidate.x - shoulders.x) <= shoulders.span * .65f &&
            abs(candidate.y - shoulders.y) <= .20f
    }
}
