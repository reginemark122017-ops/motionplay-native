package com.motionplay.alpha

/** Keeps the last confirmed patch per hand so a single blurred frame need not end the track. */
internal class LiveHandFlow {
    private data class Track(val hand: Hand, val frame: Gray, val stamp: Long)

    private val tracks = mutableMapOf<Int, Track>()

    fun clear() = tracks.clear()

    fun follow(side: Int, frame: Gray, stamp: Long): Hand? {
        val track = tracks[side] ?: return null
        if (stamp - track.stamp !in 1..95) {
            tracks.remove(side)
            return null
        }
        return Flow.move(track.frame, frame, track.hand)?.copy(linkedFrom = track.stamp)
    }

    fun remember(hands: List<Hand>, allowed: List<Hand>, frame: Gray, stamp: Long) {
        tracks.keys.retainAll(allowed.map { it.side }.toSet())
        for (hand in hands) tracks[hand.side] = Track(hand, frame, stamp)
    }
}
