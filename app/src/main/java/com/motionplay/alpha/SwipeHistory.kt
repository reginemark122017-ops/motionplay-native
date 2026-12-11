package com.motionplay.alpha

/** Keeps at most two consecutive accepted samples on either side of the body. */
internal class SwipeHistory {
    private data class Frame(val stamp: Long, val cursors: Map<Int, Cursor>)

    private var previous: Frame? = null
    private var earlier: Frame? = null

    fun clear() {
        previous = null
        earlier = null
    }

    fun origin(side: Int, stamp: Long, extended: Boolean): Cursor? {
        val recent = previous ?: return null
        if (stamp - recent.stamp !in 1..90) return null
        val last = recent.cursors[side] ?: return null
        val older = earlier ?: return last
        return if (extended && stamp - older.stamp <= 120 && recent.stamp - older.stamp in 1..90) {
            older.cursors[side] ?: last
        } else last
    }

    fun record(stamp: Long, cursors: Map<Int, Cursor>) {
        earlier = previous
        previous = Frame(stamp, cursors)
    }
}
