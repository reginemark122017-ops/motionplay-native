package com.motionplay.alpha

import kotlin.math.hypot

/** Cosmetic easing and bounded prediction. Game collisions use raw accepted samples. */
internal class CursorMotion {
    private data class Motion(val point: Cursor, val vx: Float, val vy: Float)
    private var stamp = 0L
    private var motions = emptyMap<Int, Motion>()

    fun clear() {
        stamp = 0
        motions = emptyMap()
    }

    fun update(points: Map<Int, Cursor>, sampleAt: Long, now: Long): Map<Int, Cursor> {
        if (points.isEmpty()) {
            clear()
            return emptyMap()
        }
        if (sampleAt != stamp || points.keys != motions.keys) {
            val dt = sampleAt - stamp
            motions = points.mapValues { (side, next) ->
                val last = motions[side]
                if (last == null || dt !in 12..120) Motion(next, 0f, 0f)
                else {
                    val dx = next.x - last.point.x
                    val dy = next.y - last.point.y
                    val distance = hypot(dx, dy)
                    val alpha = if (distance < .035f) .62f else 1f
                    val prediction = if (distance in .018f.. .12f) 1f else 0f
                    Motion(Cursor(last.point.x + dx * alpha, last.point.y + dy * alpha),
                        dx / dt * prediction, dy / dt * prediction)
                }
            }
            stamp = sampleAt
        }
        val lead = (now - stamp).coerceIn(0L, 12L)
        return motions.mapValues { (_, motion) ->
            Cursor(
                (motion.point.x + (motion.vx * lead).coerceIn(-.012f, .012f)).coerceIn(0f, 1f),
                (motion.point.y + (motion.vy * lead).coerceIn(-.012f, .012f)).coerceIn(0f, 1f)
            )
        }
    }
}
